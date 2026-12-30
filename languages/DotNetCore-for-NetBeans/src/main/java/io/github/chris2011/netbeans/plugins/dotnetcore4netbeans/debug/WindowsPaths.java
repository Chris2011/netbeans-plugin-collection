package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.debug;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Corrects the messages of NetBeans to the debugger: it writes {@code /C:/App/Program.cs}, but netcoredbg only stops at
 * breakpoints in {@code C:\App\Program.cs}. NetBeans flushes after each message.
 */
final class WindowsPaths extends OutputStream {

    private static final Pattern PATH = Pattern.compile("(\"path\"\\s*:\\s*\")/([A-Za-z]:/[^\"]*)");
    private static final String END_OF_HEADER = "\r\n\r\n";

    private final OutputStream target;
    private final ByteArrayOutputStream message = new ByteArrayOutputStream();

    WindowsPaths(OutputStream target) {
        this.target = target;
    }

    @Override
    public synchronized void write(int value) {
        message.write(value);
    }

    @Override
    public synchronized void write(byte[] bytes, int offset, int length) {
        message.write(bytes, offset, length);
    }

    @Override
    public synchronized void flush() throws IOException {
        String text = message.toString(StandardCharsets.UTF_8);
        message.reset();
        int header = text.indexOf(END_OF_HEADER);
        if (header >= 0) {
            byte[] body = PATH.matcher(text.substring(header + END_OF_HEADER.length()))
                    .replaceAll(m -> Matcher.quoteReplacement(m.group(1) + m.group(2).replace("/", "\\\\")))
                    .getBytes(StandardCharsets.UTF_8);
            target.write(("Content-Length: " + body.length + END_OF_HEADER).getBytes(StandardCharsets.US_ASCII));
            target.write(body);
        }
        target.flush();
    }

    @Override
    public void close() throws IOException {
        target.close();
    }
}
