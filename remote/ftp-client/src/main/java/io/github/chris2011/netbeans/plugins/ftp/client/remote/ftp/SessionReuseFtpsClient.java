package io.github.chris2011.netbeans.plugins.ftp.client.remote.ftp;

import java.io.IOException;
import java.net.Socket;
import java.security.GeneralSecurityException;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import org.apache.commons.net.ftp.FTPSClient;

/**
 * Explicit FTPS client whose protected data connections resume the TLS session of the control
 * connection. Many servers require that ("425 Cannot secure data connection - TLS session
 * resumption required", e.g. vsftpd require_ssl_reuse, FileZilla Server).
 * <p>
 * The data socket is opened in plain and TLS is layered on top with the host and port of the
 * control connection, so the JDK finds the control session in its session cache.
 */
final class SessionReuseFtpsClient extends FTPSClient {

    private final SSLContext context;
    private boolean dataProtected;

    static SessionReuseFtpsClient create() throws IOException {
        try {
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, null, null); // JDK trust store: server certificates are validated
            return new SessionReuseFtpsClient(context);
        } catch (GeneralSecurityException e) {
            throw new IOException("TLS not available: " + e.getMessage(), e);
        }
    }

    /** For tests: a context that trusts a test certificate. */
    static SessionReuseFtpsClient create(SSLContext context) {
        return new SessionReuseFtpsClient(context);
    }

    private SessionReuseFtpsClient(SSLContext context) {
        super(false, context);
        this.context = context;
        // the certificate must belong to the host we connect to (no man in the middle)
        setEndpointCheckingEnabled(true);
    }

    @Override
    public void execPROT(String prot) throws IOException {
        super.execPROT(prot);
        dataProtected = "P".equals(prot);
        if (dataProtected) {
            // plain data sockets; TLS is added in _openDataConnection_ with session reuse
            setSocketFactory(null);
        }
    }

    @Override
    protected Socket _openDataConnection_(String command, String arg) throws IOException {
        Socket socket = super._openDataConnection_(command, arg);
        if (socket == null || !dataProtected || socket instanceof SSLSocket) {
            return socket;
        }
        String host = _hostname_ != null ? _hostname_ : getRemoteAddress().getHostAddress();
        // Engine keyed by the CONTROL host and port: that is where the JDK finds the session
        SSLEngine engine = context.createSSLEngine(host, getRemotePort());
        engine.setUseClientMode(true);
        engine.setEnableSessionCreation(true);
        SSLParameters params = engine.getSSLParameters();
        params.setEndpointIdentificationAlgorithm("HTTPS");
        if (_socket_ instanceof SSLSocket control) {
            // The JDK only resumes a session whose protocol is offered: a TLS 1.2 control session
            // is not resumed when the data connection offers TLS 1.3
            params.setProtocols(new String[]{control.getSession().getProtocol()});
        }
        engine.setSSLParameters(params);
        try {
            return new TlsEngineSocket(socket, engine);
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }
}
