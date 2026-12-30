package io.github.chris2011.netbeans.plugins.android.preview.renderer;

import com.android.ide.common.rendering.api.ActionBarCallback;
import com.android.ide.common.rendering.api.AdapterBinding;
import com.android.ide.common.rendering.api.Bridge;
import com.android.ide.common.rendering.api.ILayoutPullParser;
import com.android.ide.common.rendering.api.LayoutlibCallback;
import com.android.ide.common.rendering.api.ResourceNamespace;
import com.android.ide.common.rendering.api.ResourceReference;
import com.android.ide.common.rendering.api.ResourceValue;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Map;
import org.kxml2.io.KXmlParser;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** What the renderer asks about the app: the ids of its resources, its layouts and its views. */
final class LayoutCallback extends LayoutlibCallback {

    private final Bridge bridge;
    private final AppLibraries libraries;

    LayoutCallback(Bridge bridge, AppLibraries libraries) {
        this.bridge = bridge;
        this.libraries = libraries;
    }

    @Override
    public Object loadView(String name, Class[] signature, Object[] arguments) throws Exception {
        try {
            return libraries.loadClass(name).getConstructor(signature).newInstance(arguments);
        } catch (ReflectiveOperationException | LinkageError ex) { // a view of the app: a gray box with its name
            ex.printStackTrace();
            return bridge.createMockView(name.substring(name.lastIndexOf('.') + 1), signature, arguments);
        }
    }

    @Override
    public String getApplicationId() {
        return "preview";
    }

    @Override
    public Class<?> findClass(String name) throws ClassNotFoundException {
        return libraries.loadClass(name);
    }

    @Override
    public ResourceReference resolveResourceId(int id) {
        return libraries.ids.find(id);
    }

    @Override
    public int getOrGenerateResourceId(ResourceReference resource) {
        return libraries.ids.of(resource);
    }

    @Override
    public ILayoutPullParser getParser(ResourceValue layout) {
        try {
            return LayoutParser.of(new FileInputStream(layout.getValue()));
        } catch (IOException | XmlPullParserException ex) {
            return null;
        }
    }

    @Override
    public XmlPullParser createXmlParserForFile(String file) {
        try {
            XmlPullParser parser = createXmlParser();
            parser.setInput(new FileInputStream(file), null);
            return parser;
        } catch (IOException | XmlPullParserException ex) {
            return null;
        }
    }

    @Override
    public XmlPullParser createXmlParserForPsiFile(String file) {
        return createXmlParserForFile(file);
    }

    @Override
    public XmlPullParser createXmlParser() {
        try {
            KXmlParser parser = new KXmlParser();
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
            return parser;
        } catch (XmlPullParserException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Override
    public AdapterBinding getAdapterBinding(Object view, Map<String, String> attributes) {
        return null;
    }

    @Override
    public ActionBarCallback getActionBarCallback() {
        return new ActionBarCallback();
    }

    @Override
    public ResourceNamespace.Resolver getImplicitNamespaces() {
        return ResourceNamespace.Resolver.TOOLS_ONLY;
    }

    @Override
    public boolean hasAndroidXAppCompat() {
        return true;
    }
}
