package io.github.chris2011.netbeans.plugins.android.layout;

import java.util.ArrayList;
import java.util.List;

/**
 * Elements of a layout with their places in the text, and the changes that the design makes to it. It changes the text and not
 * a tree, so that everything else stays as the user wrote it. A file that is being typed gives the elements up to the mistake.
 */
final class LayoutXml {

    private static final String INDENT = "    ";

    /** @param start of the name; the value stands between valueStart and valueEnd */
    record Attribute(String name, String value, int start, int valueStart, int valueEnd) {
    }

    /** @param length of the text that goes */
    record Edit(int offset, int length, String text) {
    }

    static final class Element {

        final int number;
        final Element parent;
        final String name;
        final int start;
        final List<Attribute> attributes = new ArrayList<>();
        /** Behind the start tag. */
        int tagEnd;
        /** Start of the end tag; tagEnd for an element without one. */
        int contentEnd;
        int end;

        private Element(int number, Element parent, String name, int start) {
            this.number = number;
            this.parent = parent;
            this.name = name;
            this.start = start;
        }

        String attribute(String attributeName) {
            return attributes.stream().filter(attribute -> attribute.name().equals(attributeName)).map(Attribute::value).findFirst().orElse(null);
        }

        private boolean isEmptyTag() {
            return contentEnd == tagEnd && end == tagEnd;
        }
    }

    private final String text;
    private final List<Element> elements = new ArrayList<>();

    LayoutXml(String text) {
        this.text = text;
        parse();
    }

    List<Element> elements() {
        return elements;
    }

    Element element(int number) {
        return number >= 0 && number < elements.size() ? elements.get(number) : null;
    }

    /** The innermost element at this place, or null. */
    Element at(int offset) {
        Element found = null;
        for (Element element : elements) {
            if (element.start <= offset && offset < element.end) {
                found = element; // those inside come later
            }
        }
        return found;
    }

    /** @param value null or empty to remove the attribute */
    Edit setAttribute(Element element, String name, String value) {
        boolean remove = value == null || value.isEmpty();
        for (Attribute attribute : element.attributes) {
            if (attribute.name().equals(name)) {
                if (!remove) {
                    return new Edit(attribute.valueStart(), attribute.valueEnd() - attribute.valueStart(), escape(value));
                }
                int start = skipBlanksBack(attribute.start());
                return new Edit(start, attribute.valueEnd() + 1 - start, "");
            }
        }
        if (remove) {
            return new Edit(element.tagEnd, 0, "");
        }
        int offset = element.attributes.isEmpty() ? element.start + 1 + element.name.length()
                : element.attributes.get(element.attributes.size() - 1).valueEnd() + 1;
        return new Edit(offset, 0, "\n" + indent(element) + INDENT + name + "=\"" + escape(value) + "\"");
    }

    /** @param tag of the new element, its attributes on lines of their own */
    Edit addInto(Element parent, String tag) {
        String inside = indent(parent) + INDENT;
        String child = "\n\n" + inside + tag.replace("\n", "\n" + inside);
        if (parent.isEmptyTag()) {
            int slash = skipBlanksBack(parent.tagEnd - 2);
            return new Edit(slash, parent.tagEnd - slash, ">" + child + "\n" + indent(parent) + "</" + parent.name + ">");
        }
        int offset = Math.max(skipBlanksBack(parent.contentEnd), parent.tagEnd);
        return new Edit(offset, parent.contentEnd - offset, child + "\n" + indent(parent));
    }

    Edit addBehind(Element element, String tag) {
        return new Edit(element.end, 0, "\n\n" + indent(element) + tag.replace("\n", "\n" + indent(element)));
    }

    Edit remove(Element element) {
        int start = skipBlanksBack(element.start);
        return new Edit(start, element.end - start, "");
    }

    static String apply(String text, Edit edit) {
        return text.substring(0, edit.offset()) + edit.text() + text.substring(edit.offset() + edit.length());
    }

    private int skipBlanksBack(int offset) {
        int result = offset;
        while (result > 0 && Character.isWhitespace(text.charAt(result - 1))) {
            result--;
        }
        return result;
    }

    private String indent(Element element) {
        int line = text.lastIndexOf('\n', element.start) + 1;
        String before = text.substring(line, element.start);
        return before.isBlank() ? before : "";
    }

    private void parse() {
        Element open = null;
        int position = text.indexOf('<');
        while (position >= 0) {
            int next;
            if (text.startsWith("<!--", position)) {
                next = behind("-->", position);
            } else if (text.startsWith("<![CDATA[", position)) {
                next = behind("]]>", position);
            } else if (text.startsWith("<?", position) || text.startsWith("<!", position)) {
                next = behind(">", position);
            } else if (text.startsWith("</", position)) {
                next = behind(">", position);
                if (open != null && next > 0) {
                    open.contentEnd = position;
                    open.end = next;
                    open = open.parent;
                }
            } else {
                Element element = new Element(elements.size(), open, name(position + 1), position);
                next = readTag(element);
                if (next > 0) {
                    elements.add(element);
                    boolean empty = text.charAt(next - 2) == '/';
                    element.tagEnd = next;
                    element.contentEnd = empty ? next : text.length();
                    element.end = element.contentEnd;
                    open = empty ? open : element;
                }
            }
            position = next < 0 ? -1 : text.indexOf('<', next);
        }
    }

    private int behind(String mark, int from) {
        int found = text.indexOf(mark, from);
        return found < 0 ? -1 : found + mark.length();
    }

    private String name(int from) {
        int end = from;
        while (end < text.length() && !Character.isWhitespace(text.charAt(end)) && "/>=".indexOf(text.charAt(end)) < 0) {
            end++;
        }
        return text.substring(from, end);
    }

    /** @return the place behind the tag, -1 when it does not end */
    private int readTag(Element element) {
        int position = element.start + 1 + element.name.length();
        while (position < text.length()) {
            char c = text.charAt(position);
            if (c == '>') {
                return position + 1;
            }
            if (c == '<') {
                return -1;
            }
            if (Character.isWhitespace(c) || c == '/' || c == '=') {
                position++;
                continue;
            }
            String name = name(position);
            int quote = position + name.length();
            while (quote < text.length() && (Character.isWhitespace(text.charAt(quote)) || text.charAt(quote) == '=')) {
                quote++;
            }
            if (name.isEmpty() || quote >= text.length() || "\"'".indexOf(text.charAt(quote)) < 0) {
                return -1;
            }
            int end = text.indexOf(text.charAt(quote), quote + 1);
            if (end < 0) {
                return -1;
            }
            element.attributes.add(new Attribute(name, unescape(text.substring(quote + 1, end)), position, quote + 1, end));
            position = end + 1;
        }
        return -1;
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static String unescape(String value) {
        return value.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }
}
