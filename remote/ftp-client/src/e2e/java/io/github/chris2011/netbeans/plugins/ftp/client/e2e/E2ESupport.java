package io.github.chris2011.netbeans.plugins.ftp.client.e2e;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.apache.ftpserver.DataConnectionConfigurationFactory;
import org.apache.ftpserver.FtpServerFactory;
import org.apache.ftpserver.ftplet.Authority;
import org.apache.ftpserver.listener.Listener;
import org.apache.ftpserver.listener.ListenerFactory;
import org.apache.ftpserver.usermanager.PropertiesUserManagerFactory;
import org.apache.ftpserver.usermanager.impl.BaseUser;
import org.apache.ftpserver.usermanager.impl.ConcurrentLoginPermission;
import org.apache.ftpserver.usermanager.impl.TransferRatePermission;
import org.apache.ftpserver.usermanager.impl.WritePermission;
import org.netbeans.jemmy.JemmyProperties;
import org.netbeans.jemmy.TestOut;
import org.netbeans.jemmy.operators.AbstractButtonOperator;

/**
 * Shared helpers of the end-to-end scenarios: result bookkeeping, Swing lookups through the EDT,
 * Jemmy setup and the embedded anonymous FTP server.
 *
 * <p>Jemmy runs in QUEUE mode: all clicks are synthetic events posted to the event queue, the real
 * mouse and keyboard are never used. By default the windows are visible and every action is followed
 * by a short pause so the run can be watched. System properties (Gradle: {@code -P...}):
 * <ul>
 * <li>{@code e2eHidden} - move all windows off screen, no pauses (background / CI)</li>
 * <li>{@code e2ePause} - pause after each action in ms (default 700)</li>
 * </ul>
 */
public final class E2ESupport {

    public static final boolean HIDDEN = System.getProperty("e2eHidden") != null;
    public static final long PAUSE = HIDDEN ? 0 : Long.getLong("e2ePause", 700);

    private static final List<String> FAILURES = new ArrayList<>();
    private static volatile Frame stepFrame;

    private E2ESupport() {
    }

    // ------------------------------------------------------------------ setup and results

    /**
     * Fresh work folder below the working directory, used as user.home as well: the scenarios never
     * touch the real ~/.netbeans/ftp-client configuration.
     */
    public static Path prepare(String name) throws IOException {
        Path work = Path.of(name).toAbsolutePath();
        deleteTree(work);
        Files.createDirectories(work.resolve("home"));
        System.setProperty("user.home", work.resolve("home").toString());
        JemmyProperties.setCurrentDispatchingModel(JemmyProperties.QUEUE_MODEL_MASK);
        JemmyProperties.setCurrentOutput(TestOut.getNullOutput());
        if (HIDDEN) {
            Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
                if (e.getID() == WindowEvent.WINDOW_OPENED && e.getSource() instanceof Window w) {
                    w.setLocation(-20000, -20000);
                }
            }, AWTEvent.WINDOW_EVENT_MASK);
        }
        return work;
    }

    /** Frame whose title shows the running step (visible mode). */
    public static void showStepsIn(Frame frame) {
        stepFrame = frame;
    }

    public interface Check {
        Object run() throws Throwable;
    }

    /** Runs one check; failures are collected, open dialogs are reported and closed. */
    public static void check(String name, Check check) {
        Frame frame = stepFrame;
        if (frame != null) {
            SwingUtilities.invokeLater(() -> frame.setTitle("FTP Client E2E - " + name));
        }
        long start = System.currentTimeMillis();
        try {
            Object result = check.run();
            Dialog error = dialogWithTitle("error");
            if (error != null) {
                throw new AssertionError("error dialog: " + error.getTitle() + " " + allText(error));
            }
            System.out.println("PASS  " + name + " (" + (System.currentTimeMillis() - start) + " ms)"
                + (result == null ? "" : "  -> " + result));
        } catch (Throwable e) {
            FAILURES.add(name);
            System.out.println("FAIL  " + name + ": " + e);
            for (Window w : Window.getWindows()) {
                if (w.isShowing() && w instanceof Dialog d) {
                    System.out.println("      dialog '" + d.getTitle() + "': " + allTextQuietly(d));
                    SwingUtilities.invokeLater(d::dispose);
                }
            }
        }
        pause();
    }

    public static void fail(String what) {
        FAILURES.add(what);
    }

    /** Prints the summary and ends the JVM (exit code 1 on failures). */
    public static void finish(String suite) {
        if (!HIDDEN) {
            sleep(PAUSE * 3); // let the last state be seen
        }
        System.out.println(FAILURES.isEmpty() ? suite + " RESULT: ALL PASSED" : suite + " RESULT: FAILED " + FAILURES);
        System.exit(FAILURES.isEmpty() ? 0 : 1);
    }

    /** Ends the suite without running it, e.g. when an external program is not installed. */
    public static void skip(String suite, String reason) {
        System.out.println(suite + " RESULT: SKIPPED (" + reason + ")");
        System.exit(0);
    }

    public static void assertTrue(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("check failed: " + what);
        }
    }

    public static void pause() {
        sleep(PAUSE);
    }

    private static void sleep(long ms) {
        if (ms > 0) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // ------------------------------------------------------------------ Swing

    public static <T> T onEdt(Supplier<T> s) throws Exception {
        AtomicReference<T> r = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> r.set(s.get()));
        return r.get();
    }

    /** First showing component of the type (in all windows, incl. menus) matching the predicate. */
    public static <T extends Component> T find(Class<T> type, Predicate<T> p) throws Exception {
        return onEdt(() -> {
            List<T> found = new ArrayList<>();
            for (Window w : Window.getWindows()) {
                collect(w, type, p, found);
            }
            return found.isEmpty() ? null : found.get(0);
        });
    }

    public static <T extends Component> T find(Window w, Class<T> type, Predicate<T> p) throws Exception {
        return onEdt(() -> {
            List<T> found = new ArrayList<>();
            collect(w, type, p, found);
            return found.isEmpty() ? null : found.get(0);
        });
    }

    public static <T extends Component> void collect(Component c, Class<T> type, Predicate<T> p, List<T> out) {
        if (type.isInstance(c) && p.test(type.cast(c))) {
            out.add(type.cast(c));
        }
        if (c instanceof Container ct) {
            for (Component child : ct.getComponents()) {
                collect(child, type, p, out);
            }
        }
        if (c instanceof JMenu m) {
            collect(m.getPopupMenu(), type, p, out);
        }
    }

    /** Showing button with exactly one of the texts. */
    public static AbstractButton button(String... texts) throws Exception {
        AbstractButton b = find(AbstractButton.class, x -> x.isShowing() && List.of(texts).contains(x.getText()));
        if (b == null) {
            throw new IllegalStateException("no button " + List.of(texts));
        }
        return b;
    }

    public static AbstractButton button(Window w, String... texts) throws Exception {
        AbstractButton b = find(w, AbstractButton.class, x -> List.of(texts).contains(x.getText()));
        if (b == null) {
            throw new IllegalStateException("no button " + List.of(texts) + " in " + allText(w));
        }
        return b;
    }

    public static void push(AbstractButton b) {
        new AbstractButtonOperator(b).push();
        pause();
    }

    public static Dialog dialogWithTitle(String part) {
        for (Window w : Window.getWindows()) {
            if (w instanceof Dialog d && d.isShowing() && d.getTitle() != null && d.getTitle().contains(part)) {
                return d;
            }
        }
        return null;
    }

    public static Dialog waitForDialog(String titlePart, long ms) throws Exception {
        Dialog d = waitForValue("dialog '" + titlePart + "'", () -> dialogWithTitle(titlePart), ms);
        pause();
        return d;
    }

    /** Texts of all text components and labels of the window. */
    public static String allText(Window w) throws Exception {
        return onEdt(() -> {
            StringBuilder sb = new StringBuilder();
            List<JTextComponent> texts = new ArrayList<>();
            collect(w, JTextComponent.class, x -> true, texts);
            texts.forEach(t -> sb.append(t.getText()).append(' '));
            List<JLabel> labels = new ArrayList<>();
            collect(w, JLabel.class, x -> true, labels);
            labels.forEach(l -> sb.append(l.getText()).append(' '));
            return sb.toString().replaceAll("\\s+", " ").trim();
        });
    }

    private static String allTextQuietly(Window w) {
        try {
            return allText(w);
        } catch (Exception e) {
            return "?";
        }
    }

    public interface Condition {
        boolean ok() throws Exception;
    }

    public interface Value<T> {
        T get() throws Exception;
    }

    public static void waitFor(String what, Condition c, long timeoutMs) throws Exception {
        long end = System.currentTimeMillis() + timeoutMs;
        Exception last = null;
        while (System.currentTimeMillis() < end) {
            try {
                if (c.ok()) {
                    return;
                }
            } catch (Exception e) {
                last = e;
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("timeout: " + what + (last != null ? " (" + last + ")" : ""));
    }

    public static <T> T waitForValue(String what, Value<T> c, long timeoutMs) throws Exception {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            T v = c.get();
            if (v != null) {
                return v;
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("timeout: " + what);
    }

    // ------------------------------------------------------------------ servers and files

    /**
     * Anonymous, writable FTP server on 127.0.0.1.
     *
     * @param bytesPerSecond transfer limit, 0 for none
     * @return the port
     */
    public static int startAnonymousFtp(File root, Path work, int bytesPerSecond) throws Exception {
        FtpServerFactory sf = new FtpServerFactory();
        ListenerFactory lf = new ListenerFactory();
        lf.setServerAddress("127.0.0.1");
        lf.setPort(0);
        DataConnectionConfigurationFactory dc = new DataConnectionConfigurationFactory();
        dc.setPassiveAddress("127.0.0.1");
        lf.setDataConnectionConfiguration(dc.createDataConnectionConfiguration());
        sf.addListener("default", lf.createListener());
        PropertiesUserManagerFactory uf = new PropertiesUserManagerFactory();
        File users = work.resolve("ftp-users.properties").toFile();
        users.createNewFile();
        uf.setFile(users);
        sf.setUserManager(uf.createUserManager());
        BaseUser anon = new BaseUser();
        anon.setName("anonymous");
        anon.setHomeDirectory(root.getAbsolutePath());
        List<Authority> authorities = new ArrayList<>(List.of(new WritePermission(), new ConcurrentLoginPermission(20, 20)));
        if (bytesPerSecond > 0) {
            authorities.add(new TransferRatePermission(bytesPerSecond, bytesPerSecond));
        }
        anon.setAuthorities(authorities);
        sf.getUserManager().save(anon);
        sf.createServer().start();
        return ((Listener) sf.getListener("default")).getPort();
    }

    public static void deleteTree(Path p) throws IOException {
        if (Files.exists(p)) {
            try (Stream<Path> s = Files.walk(p)) {
                s.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete());
            }
        }
    }
}
