package io.github.chris2011.netbeans.plugins.vscodelook.quick;

import com.sun.jna.Function;
import io.github.chris2011.netbeans.plugins.vscodelook.structure.Grammars;
import java.awt.EventQueue;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * One window for all files: the first program holds a lock as long as it runs and listens at a socket in the folder of the
 * Quick Editor, which only this user can open. Every other one hands over its file and ends.
 */
final class QuickInstance {

    private static final Logger LOG = Logger.getLogger(QuickInstance.class.getName());

    private static FileLock lock;
    private static ServerSocketChannel server;
    /** Files taken from other programs that the window does not show yet; -1: it is closed and takes no more. */
    private static int coming;

    private QuickInstance() {
    }

    /** Hands the file to the window that is open; false: there is none. */
    static boolean give(Path file) {
        if (!Files.exists(socket())) {
            return false;
        }
        try (SocketChannel c = SocketChannel.open(UnixDomainSocketAddress.of(socket()))) {
            mayComeToFront();
            new DataOutputStream(Channels.newOutputStream(c)).writeUTF(file.toString());
            return new DataInputStream(Channels.newInputStream(c)).read() == 1;
        } catch (IOException ex) { // left behind by a program that was ended, or just closed
            LOG.log(Level.FINE, null, ex);
            return false;
        }
    }

    /**
     * True: this is the only program, until it ends. False: another one was starting at the same time and has the file now,
     * for example when several files were opened at once.
     */
    static boolean begin(Path file) throws IOException {
        FileChannel c = FileChannel.open(dir().resolve("running"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        for (long end = System.nanoTime() + 20_000_000_000L; System.nanoTime() < end;) {
            lock = c.tryLock();
            if (lock != null) {
                return true;
            }
            if (give(file)) {
                c.close();
                return false;
            }
            try {
                Thread.sleep(30);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new IOException("Another Quick Editor is running and does not answer.");
    }

    /** Files of other programs go to {@code open} on the event thread, after what is waiting there now. */
    static void listen(Consumer<Path> open) throws IOException {
        Files.deleteIfExists(socket());
        server = ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(UnixDomainSocketAddress.of(socket()));
        Thread t = new Thread(() -> {
            while (server.isOpen()) {
                try (SocketChannel c = server.accept()) {
                    Path file = Path.of(new DataInputStream(Channels.newInputStream(c)).readUTF());
                    if (take()) {
                        EventQueue.invokeLater(() -> {
                            synchronized (QuickInstance.class) {
                                coming--;
                            }
                            open.accept(file);
                        });
                        new DataOutputStream(Channels.newOutputStream(c)).write(1);
                    }
                } catch (IOException | RuntimeException ex) {
                    LOG.log(Level.FINE, null, ex); // the other program gave up, or this one ends
                }
            }
        }, "files of other programs");
        t.setDaemon(true);
        t.start();
    }

    private static synchronized boolean take() {
        if (coming < 0) {
            return false;
        }
        coming++;
        return true;
    }

    /** Before the program ends; false: it must stay, a file is on its way. */
    static synchronized boolean end() {
        if (coming > 0) {
            return false;
        }
        coming = -1;
        try {
            if (server != null) {
                server.close();
                Files.deleteIfExists(socket());
            }
        } catch (IOException ex) {
            LOG.log(Level.FINE, null, ex); // the next program finds nobody there
        }
        return true;
    }

    /** Windows lets only the program the user works with put a window in front: here the one the Explorer just started. */
    private static void mayComeToFront() {
        try {
            Function.getFunction("user32", "AllowSetForegroundWindow").invokeInt(new Object[] {-1}); // -1: any program
        } catch (LinkageError | RuntimeException ex) {
            LOG.log(Level.FINE, null, ex); // the window only blinks in the task bar
        }
    }

    private static Path dir() {
        return Path.of(System.getProperty(Grammars.QUICK_DIR, ""));
    }

    /** The system allows about 100 bytes for the path of a socket. */
    private static Path socket() {
        Path p = dir().resolve("open.sock");
        return p.toString().getBytes(StandardCharsets.UTF_8).length < 100 ? p
                : Path.of(System.getProperty("java.io.tmpdir"), "nbquick-" + Integer.toHexString(p.hashCode()) + ".sock");
    }
}
