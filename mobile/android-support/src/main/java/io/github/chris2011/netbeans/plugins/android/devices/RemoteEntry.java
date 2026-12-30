package io.github.chris2011.netbeans.plugins.android.devices;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A line of "ls -l" on a device. */
record RemoteEntry(char type, long size, String modified, String name) {

    // type and permissions, links, owner, group, size (or the numbers of a device file), date, name
    private static final Pattern LINE = Pattern.compile(
            "([bcdlps-])\\S{9,}\\s+\\d+\\s+\\S+\\s+\\S+\\s+(?:\\d+,\\s*)?(\\d+)\\s(\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d)\\s(.+)");

    static List<RemoteEntry> parse(String output) {
        List<RemoteEntry> entries = new ArrayList<>();
        for (String line : output.split("\r?\n")) {
            Matcher entry = LINE.matcher(line);
            if (entry.matches()) {
                char type = entry.group(1).charAt(0);
                String name = type == 'l' ? entry.group(4).split(" -> ", 2)[0] : entry.group(4);
                entries.add(new RemoteEntry(type, Long.parseLong(entry.group(2)), entry.group(3), name));
            }
        }
        return entries;
    }

    /** Links count too, nearly all of them on a device lead to folders. */
    boolean isFolder() {
        return type == 'd' || type == 'l';
    }
}
