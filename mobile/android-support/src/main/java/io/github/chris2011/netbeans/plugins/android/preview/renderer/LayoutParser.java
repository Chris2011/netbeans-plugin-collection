package io.github.chris2011.netbeans.plugins.android.preview.renderer;

import com.android.ide.common.rendering.api.ILayoutPullParser;
import com.android.ide.common.rendering.api.ResourceNamespace;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import org.kxml2.io.KXmlParser;
import org.xmlpull.v1.XmlPullParserException;

/** Reads the layout. The cookie of a view is the number of its element in the file, so that the editor finds it again. */
final class LayoutParser extends KXmlParser implements ILayoutPullParser {

    private static final String TOOLS = "http://schemas.android.com/tools";
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";

    /** False for layouts that are only included: their views are not in the file of the editor. */
    private final boolean main;
    private int element = -1;

    private LayoutParser(boolean main) throws XmlPullParserException {
        this.main = main;
        setFeature(FEATURE_PROCESS_NAMESPACES, true);
    }

    static LayoutParser of(String xml) throws XmlPullParserException {
        LayoutParser parser = new LayoutParser(true);
        Reader reader = new StringReader(xml);
        parser.setInput(reader);
        return parser;
    }

    static LayoutParser of(InputStream file) throws XmlPullParserException {
        LayoutParser parser = new LayoutParser(false);
        parser.setInput(file, null);
        return parser;
    }

    @Override
    public int next() throws XmlPullParserException, IOException {
        int event = super.next();
        if (event == START_TAG) {
            element++;
        }
        return event;
    }

    /** What stands in tools: replaces the value of the app, as in Android Studio. */
    @Override
    public String getAttributeValue(String namespace, String name) {
        if (ANDROID.equals(namespace)) {
            String preview = super.getAttributeValue(TOOLS, name);
            if (preview != null) {
                return preview;
            }
        }
        return super.getAttributeValue(namespace, name);
    }

    @Override
    public Object getViewCookie() {
        return main ? Integer.valueOf(element) : null;
    }

    @Override
    public ResourceNamespace getLayoutNamespace() {
        return ResourceNamespace.RES_AUTO;
    }
}
