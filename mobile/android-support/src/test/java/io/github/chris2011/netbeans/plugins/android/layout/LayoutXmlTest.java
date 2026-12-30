package io.github.chris2011.netbeans.plugins.android.layout;

import io.github.chris2011.netbeans.plugins.android.layout.LayoutXml.Element;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class LayoutXmlTest {

    private static final String LAYOUT = """
            <?xml version="1.0" encoding="utf-8"?>
            <!-- <NotThis/> -->
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:orientation="vertical">

                <TextView
                    android:id="@+id/title"
                    android:text="a > b &amp; 'c'" />

                <FrameLayout android:id="@+id/box"></FrameLayout>
            </LinearLayout>
            """;
    private final LayoutXml xml = new LayoutXml(LAYOUT);

    @Test
    public void findsElementsAndAttributes() {
        assertEquals(List.of("LinearLayout", "TextView", "FrameLayout"), xml.elements().stream().map(element -> element.name).toList());
        Element title = xml.element(1);
        assertEquals("a > b & 'c'", title.attribute("android:text"));
        assertEquals(xml.element(0), title.parent);
        assertEquals(title, xml.at(LAYOUT.indexOf("a > b")));
        assertEquals(xml.element(0), xml.at(LAYOUT.indexOf("vertical")));
        assertNull(xml.at(3));
    }

    @Test
    public void changesAttributes() {
        assertEquals(LAYOUT.replace("a > b &amp; 'c'", "&lt;&quot;"), change(xml.setAttribute(xml.element(1), "android:text", "<\"")));
        assertEquals(LAYOUT.replace("\n        android:id=\"@+id/title\"", ""), change(xml.setAttribute(xml.element(1), "android:id", "")));
        assertEquals(LAYOUT.replace("'c'\" />", "'c'\"\n        android:hint=\"x\" />"), change(xml.setAttribute(xml.element(1), "android:hint", "x")));
    }

    @Test
    public void addsAndRemovesElements() {
        assertEquals(LAYOUT.replace("</FrameLayout>\n", "</FrameLayout>\n\n    <View\n        a=\"b\" />\n"),
                change(xml.addInto(xml.element(0), "<View\n    a=\"b\" />")));
        assertEquals(LAYOUT.replace("></FrameLayout>", ">\n\n        <View />\n    </FrameLayout>"), change(xml.addInto(xml.element(2), "<View />")));
        assertEquals(LAYOUT.replace("'c'\" />", "'c'\">\n\n        <View />\n    </TextView>"), change(xml.addInto(xml.element(1), "<View />")));
        assertEquals(LAYOUT.replace("'c'\" />", "'c'\" />\n\n    <View />"), change(xml.addBehind(xml.element(1), "<View />")));
        assertEquals(LAYOUT.replace("\n\n    <FrameLayout android:id=\"@+id/box\"></FrameLayout>", ""), change(xml.remove(xml.element(2))));
    }

    @Test
    public void survivesAFileThatIsBeingTyped() {
        for (int length = 0; length < LAYOUT.length(); length++) {
            LayoutXml part = new LayoutXml(LAYOUT.substring(0, length));
            part.at(length);
        }
        assertEquals(1, new LayoutXml("<A><B c=\"").elements().size());
    }

    private static String change(LayoutXml.Edit edit) {
        return LayoutXml.apply(LAYOUT, edit);
    }
}
