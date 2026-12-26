package io.github.chris2011.netbeans.plugins.ftp.client.remote.ftp;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;
import java.nio.ByteBuffer;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSession;

/**
 * TLS over an already connected plain socket, driven by an {@link SSLEngine}.
 * <p>
 * Used for FTPS data connections: unlike a layered SSLSocket (whose session lookup always uses
 * the data port) an engine is created with the control connection's host and port, so the JDK
 * resumes the control session as servers require.
 */
final class TlsEngineSocket extends Socket {

    private final Socket plain;
    private final SSLEngine engine;
    private final InputStream netIn;
    private final OutputStream netOut;

    private ByteBuffer netInBuf;   // received, not yet decrypted (read mode)
    private ByteBuffer appInBuf;   // decrypted, not yet consumed (read mode)
    private ByteBuffer netOutBuf;  // encrypted, to be sent

    private boolean inboundDone;
    private boolean closed;

    private final InputStream in = new InputStream() {
        @Override
        public int read() throws IOException {
            byte[] one = new byte[1];
            int n = read(one, 0, 1);
            return n < 0 ? -1 : one[0] & 0xff;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            return readApp(b, off, len);
        }

        @Override
        public void close() throws IOException {
            TlsEngineSocket.this.close();
        }
    };

    private final OutputStream out = new OutputStream() {
        @Override
        public void write(int b) throws IOException {
            write(new byte[]{(byte) b}, 0, 1);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            writeApp(b, off, len);
        }

        @Override
        public void flush() throws IOException {
            netOut.flush();
        }

        @Override
        public void close() throws IOException {
            TlsEngineSocket.this.close();
        }
    };

    TlsEngineSocket(Socket plain, SSLEngine engine) throws IOException {
        this.plain = plain;
        this.engine = engine;
        this.netIn = plain.getInputStream();
        this.netOut = plain.getOutputStream();
        SSLSession session = engine.getSession();
        netInBuf = ByteBuffer.allocate(session.getPacketBufferSize());
        netInBuf.flip();
        appInBuf = ByteBuffer.allocate(session.getApplicationBufferSize());
        appInBuf.flip();
        netOutBuf = ByteBuffer.allocate(session.getPacketBufferSize());
        handshake();
    }

    SSLSession getSession() {
        return engine.getSession();
    }

    private void handshake() throws IOException {
        engine.beginHandshake();
        while (true) {
            switch (engine.getHandshakeStatus()) {
                case NEED_WRAP -> wrap(ByteBuffer.allocate(0));
                case NEED_UNWRAP, NEED_UNWRAP_AGAIN -> {
                    if (!unwrapOnce()) {
                        throw new EOFException("TLS handshake: connection closed by the server");
                    }
                }
                case NEED_TASK -> {
                    Runnable task;
                    while ((task = engine.getDelegatedTask()) != null) {
                        task.run();
                    }
                }
                default -> {
                    return; // FINISHED / NOT_HANDSHAKING
                }
            }
        }
    }

    /** Encrypts {@code src} completely and sends it. */
    private void wrap(ByteBuffer src) throws IOException {
        do {
            netOutBuf.clear();
            SSLEngineResult r = engine.wrap(src, netOutBuf);
            if (r.getStatus() == SSLEngineResult.Status.BUFFER_OVERFLOW) {
                netOutBuf = ByteBuffer.allocate(netOutBuf.capacity() * 2);
                continue;
            }
            netOutBuf.flip();
            netOut.write(netOutBuf.array(), netOutBuf.arrayOffset() + netOutBuf.position(), netOutBuf.remaining());
            if (r.getStatus() == SSLEngineResult.Status.CLOSED) {
                break;
            }
            if (r.getHandshakeStatus() == SSLEngineResult.HandshakeStatus.NEED_TASK) {
                Runnable task;
                while ((task = engine.getDelegatedTask()) != null) {
                    task.run();
                }
            }
        } while (src.hasRemaining());
        netOut.flush();
    }

    /**
     * Decrypts one TLS record into {@link #appInBuf} (reading from the network when needed).
     *
     * @return false at end of stream
     */
    private boolean unwrapOnce() throws IOException {
        while (true) {
            appInBuf.compact();
            SSLEngineResult r;
            try {
                r = engine.unwrap(netInBuf, appInBuf);
            } finally {
                appInBuf.flip();
            }
            switch (r.getStatus()) {
                case OK -> {
                    if (r.getHandshakeStatus() == SSLEngineResult.HandshakeStatus.NEED_TASK) {
                        Runnable task;
                        while ((task = engine.getDelegatedTask()) != null) {
                            task.run();
                        }
                    }
                    return true;
                }
                case CLOSED -> {
                    inboundDone = true;
                    return false;
                }
                case BUFFER_OVERFLOW -> {
                    ByteBuffer bigger = ByteBuffer.allocate(appInBuf.capacity() * 2);
                    bigger.put(appInBuf);
                    bigger.flip();
                    appInBuf = bigger;
                }
                case BUFFER_UNDERFLOW -> {
                    if (!readNet()) {
                        inboundDone = true;
                        return false;
                    }
                }
                default -> throw new SSLException("Unexpected TLS status: " + r.getStatus());
            }
        }
    }

    /** Reads more encrypted bytes from the network into {@link #netInBuf}. */
    private boolean readNet() throws IOException {
        netInBuf.compact();
        if (!netInBuf.hasRemaining()) {
            ByteBuffer bigger = ByteBuffer.allocate(netInBuf.capacity() * 2);
            netInBuf.flip();
            bigger.put(netInBuf);
            netInBuf = bigger;
        }
        int n = netIn.read(netInBuf.array(), netInBuf.arrayOffset() + netInBuf.position(), netInBuf.remaining());
        if (n > 0) {
            netInBuf.position(netInBuf.position() + n);
        }
        netInBuf.flip();
        return n >= 0;
    }

    private synchronized int readApp(byte[] b, int off, int len) throws IOException {
        if (len == 0) {
            return 0;
        }
        while (!appInBuf.hasRemaining()) {
            if (inboundDone || closed) {
                return -1;
            }
            if (!unwrapOnce() && !appInBuf.hasRemaining()) {
                return -1;
            }
        }
        int n = Math.min(len, appInBuf.remaining());
        appInBuf.get(b, off, n);
        return n;
    }

    private synchronized void writeApp(byte[] b, int off, int len) throws IOException {
        if (closed) {
            throw new SocketException("Socket closed");
        }
        wrap(ByteBuffer.wrap(b, off, len));
    }

    @Override
    public synchronized void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        try {
            // close_notify: tells the server that an upload is complete (not truncated)
            engine.closeOutbound();
            if (!plain.isClosed() && !plain.isOutputShutdown()) {
                wrap(ByteBuffer.allocate(0));
            }
        } catch (IOException e) {
            // connection already gone
        } finally {
            plain.close();
        }
    }

    @Override
    public InputStream getInputStream() {
        return in;
    }

    @Override
    public OutputStream getOutputStream() {
        return out;
    }

    // ---- everything else is the plain socket

    @Override
    public InetAddress getInetAddress() {
        return plain.getInetAddress();
    }

    @Override
    public InetAddress getLocalAddress() {
        return plain.getLocalAddress();
    }

    @Override
    public int getPort() {
        return plain.getPort();
    }

    @Override
    public int getLocalPort() {
        return plain.getLocalPort();
    }

    @Override
    public SocketAddress getRemoteSocketAddress() {
        return plain.getRemoteSocketAddress();
    }

    @Override
    public SocketAddress getLocalSocketAddress() {
        return plain.getLocalSocketAddress();
    }

    @Override
    public void setSoTimeout(int timeout) throws SocketException {
        plain.setSoTimeout(timeout);
    }

    @Override
    public int getSoTimeout() throws SocketException {
        return plain.getSoTimeout();
    }

    @Override
    public void setReceiveBufferSize(int size) throws SocketException {
        plain.setReceiveBufferSize(size);
    }

    @Override
    public void setSendBufferSize(int size) throws SocketException {
        plain.setSendBufferSize(size);
    }

    @Override
    public void setKeepAlive(boolean on) throws SocketException {
        plain.setKeepAlive(on);
    }

    @Override
    public void setTcpNoDelay(boolean on) throws SocketException {
        plain.setTcpNoDelay(on);
    }

    @Override
    public void setSoLinger(boolean on, int linger) throws SocketException {
        plain.setSoLinger(on, linger);
    }

    @Override
    public boolean isConnected() {
        return plain.isConnected();
    }

    @Override
    public boolean isBound() {
        return plain.isBound();
    }

    @Override
    public boolean isClosed() {
        return closed || plain.isClosed();
    }

    @Override
    public void shutdownInput() throws IOException {
        plain.shutdownInput();
    }

    @Override
    public void shutdownOutput() throws IOException {
        plain.shutdownOutput();
    }

    @Override
    public boolean isInputShutdown() {
        return plain.isInputShutdown();
    }

    @Override
    public boolean isOutputShutdown() {
        return plain.isOutputShutdown();
    }

    @Override
    public String toString() {
        return "TLS " + plain;
    }
}
