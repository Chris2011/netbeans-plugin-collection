package io.github.chris2011.netbeans.plugins.android.preview.renderer;

import com.android.ide.common.rendering.api.AssetRepository;
import com.android.ide.common.rendering.api.Bridge;
import com.android.ide.common.rendering.api.HardwareConfig;
import com.android.ide.common.rendering.api.ILayoutLog;
import com.android.ide.common.rendering.api.RenderSession;
import com.android.ide.common.rendering.api.ResourceNamespace;
import com.android.ide.common.rendering.api.ResourceReference;
import com.android.ide.common.rendering.api.Result;
import com.android.ide.common.rendering.api.SessionParams;
import com.android.ide.common.resources.ResourceResolver;
import com.android.ide.common.resources.ResourceValueMap;
import com.android.ide.common.resources.configuration.FolderConfiguration;
import com.android.resources.Density;
import com.android.resources.ResourceType;
import com.android.resources.ScreenOrientation;
import com.android.resources.ScreenRound;
import com.android.resources.ScreenSize;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/** Draws layouts with the renderer of Android Studio (layoutlib). One per process: it holds native state. */
final class LayoutRenderer {

    private static final String SYSTEM = "android:";
    private static final int MIN_SDK = 21;
    /** From 35 on an app draws below the status bar, which hides the top of a layout that does not know about it. */
    private static final int TARGET_SDK = 34;
    private static final int UI_MODE_NORMAL = 0x01;
    private static final int UI_MODE_NIGHT_NO = 0x10;
    private static final int UI_MODE_NIGHT_YES = 0x20;

    /** What Android asks its device about itself. */
    private static final Map<String, String> BUILD_PROPERTIES = Map.of(
            "ro.build.version.sdk", "36", "ro.build.version.sdk_full", "36.0", "ro.build.version.release", "16",
            "ro.build.version.codename", "REL", "ro.build.version.all_codenames", "REL", "ro.build.version.known_codenames", "REL",
            "ro.build.type", "user", "ro.product.cpu.abilist", "x86_64", "ro.product.cpu.abilist64", "x86_64");

    /** Sizes in pixels, density in dpi. */
    record Screen(int width, int height, int density, boolean night) {
    }

    private final Bridge bridge;
    private final List<ResourceFolder> framework;
    private String frameworkScreen;
    private Map<ResourceType, ResourceValueMap> frameworkValues;

    /**
     * @param data the unpacked folder "data" of layoutlib-runtime
     * @param frameworkRes the unpacked folder "res" of layoutlib-resources
     */
    LayoutRenderer(File data, File frameworkRes, ILayoutLog log) throws Exception {
        framework = List.of(new ResourceFolder(ResourceNamespace.ANDROID, frameworkRes));
        bridge = (Bridge) Class.forName("com.android.layoutlib.bridge.Bridge").getConstructor().newInstance();
        File icu = first(new File(data, "icu"), ".dat");
        File keyboard = first(new File(data, "keyboards"), ".kcm");
        boolean ready = bridge.init(BUILD_PROPERTIES, new File(data, "fonts"), nativeLibraries(data).getPath() + File.separator,
                icu.getPath(), new File(data, "hyphen-data").getPath(), new String[]{keyboard.getPath()},
                ResourceFolder.enumValues(ResourceFolder.values(framework, FolderConfiguration.createDefault())), log);
        if (!ready) {
            throw new IOException("layoutlib does not start");
        }
    }

    private static File first(File folder, String extension) throws IOException {
        File[] files = folder.listFiles((dir, name) -> name.endsWith(extension));
        if (files == null || files.length == 0) {
            throw new IOException("No " + extension + " in " + folder);
        }
        return files[0];
    }

    /** The runtime of one system has exactly one folder with a lib64 folder. */
    private static File nativeLibraries(File data) throws IOException {
        File[] systems = data.listFiles(folder -> new File(folder, "lib64").isDirectory());
        if (systems == null || systems.length == 0) {
            throw new IOException("No native libraries in " + data);
        }
        return new File(systems[0], "lib64");
    }

    /** @param theme with "android:" before the name for one of the system */
    RenderSession render(String xml, String theme, Screen screen, List<ResourceFolder> app, AppLibraries libraries, ILayoutLog log) throws Exception {
        Density density = Density.create(screen.density());
        boolean portrait = screen.height() >= screen.width();
        String qualifiers = "w" + screen.width() * 160 / screen.density() + "dp-h" + screen.height() * 160 / screen.density()
                + "dp-" + (portrait ? "port" : "land") + (screen.night() ? "-night-" : "-notnight-") + density.getResourceValue();
        FolderConfiguration device = FolderConfiguration.createDefault();
        device.set(FolderConfiguration.getConfigForQualifierString(qualifiers));
        if (!qualifiers.equals(frameworkScreen)) {
            frameworkValues = ResourceFolder.values(framework, device);
            frameworkScreen = qualifiers;
        }

        boolean systemTheme = theme.startsWith(SYSTEM);
        ResourceReference themeReference = new ResourceReference(systemTheme ? ResourceNamespace.ANDROID : ResourceNamespace.RES_AUTO,
                ResourceType.STYLE, theme.substring(systemTheme ? SYSTEM.length() : 0).replace('.', '_'));
        ResourceResolver resources = ResourceResolver.create(Map.of(ResourceNamespace.ANDROID, frameworkValues,
                ResourceNamespace.RES_AUTO, ResourceFolder.values(app, device)), themeReference);
        HardwareConfig hardware = new HardwareConfig(screen.width(), screen.height(), density, screen.density(),
                screen.density(), ScreenSize.NORMAL, portrait ? ScreenOrientation.PORTRAIT : ScreenOrientation.LANDSCAPE,
                ScreenRound.NOTROUND, false);
        SessionParams parameters = new SessionParams(LayoutParser.of(xml), SessionParams.RenderingMode.NORMAL, "app",
                hardware, resources, new LayoutCallback(bridge, libraries), MIN_SDK, TARGET_SDK, log, TARGET_SDK);
        parameters.setUiMode(UI_MODE_NORMAL | (screen.night() ? UI_MODE_NIGHT_YES : UI_MODE_NIGHT_NO));
        parameters.setAssetRepository(new Files());
        RenderSession session = bridge.createSession(parameters);
        Result result = session.getResult();
        if (result.isSuccess()) {
            result = session.render();
        }
        if (!result.isSuccess()) {
            throw new IOException(result.getErrorMessage() == null ? result.getStatus().name() : result.getErrorMessage(),
                    result.getException());
        }
        return session;
    }

    /** Fonts and pictures of the resources, which are plain files here. */
    private static final class Files extends AssetRepository {

        @Override
        public boolean isSupported() {
            return true;
        }

        @Override
        public InputStream openNonAsset(int cookie, String path, int mode) throws IOException {
            return new FileInputStream(path);
        }

        @Override
        public boolean isFileResource(String path) {
            return new File(path).isFile();
        }
    }
}
