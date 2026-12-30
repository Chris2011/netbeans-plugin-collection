package io.github.chris2011.netbeans.plugins.android.preview.renderer;

import com.android.ide.common.rendering.api.ResourceNamespace;
import com.android.ide.common.rendering.api.ResourceReference;
import com.android.resources.ResourceType;
import java.io.File;
import java.io.IOException;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Libraries of an app, such as Material: their classes, their resources and the classes R, which only a build of the app
 * creates. Gradle lists them, one "jar", "res" or "symbols" with its path per line.
 */
final class AppLibraries extends URLClassLoader {

    private static final String BUILD = "android.os.Build";

    static final AppLibraries NONE = new AppLibraries(new URL[0]);

    final ResourceIds ids = new ResourceIds();
    final List<ResourceFolder> resources = new ArrayList<>();
    /** Lines "type name [attributes]" per package. */
    private final Map<String, List<String>> symbols = new HashMap<>();

    private AppLibraries(URL[] jars) {
        super(jars, AppLibraries.class.getClassLoader());
    }

    static AppLibraries read(Path list) throws IOException {
        List<URL> jars = new ArrayList<>();
        List<File> resFolders = new ArrayList<>();
        Map<String, List<String>> symbols = new HashMap<>();
        for (String line : Files.readAllLines(list)) {
            String[] parts = line.split(" ", 2);
            File file = new File(parts[1]);
            if (!file.exists()) {
                continue; // Gradle clears its cache now and then, and a library without resources names a folder that is not there
            }
            switch (parts[0]) {
                case "jar" -> jars.add(file.toURI().toURL());
                case "res" -> resFolders.add(file);
                case "symbols" -> {
                    List<String> lines = Files.readAllLines(file.toPath());
                    symbols.put(lines.get(0).strip(), lines.subList(1, lines.size()));
                }
                default -> throw new IOException(line);
            }
        }
        AppLibraries libraries = new AppLibraries(jars.toArray(URL[]::new));
        libraries.symbols.putAll(symbols);
        resFolders.stream().map(folder -> new ResourceFolder(ResourceNamespace.RES_AUTO, folder)).forEach(libraries.resources::add);
        return libraries;
    }

    /** Own classes first: the renderer brings an older Kotlin and Guava along than the app may need. */
    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.startsWith("java.") || name.startsWith("android.") || name.startsWith("com.android.")) {
            return super.loadClass(name, resolve);
        }
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            if (loaded != null) {
                return loaded;
            }
            try {
                return findClass(name);
            } catch (ClassNotFoundException ex) {
                return super.loadClass(name, resolve);
            }
        }
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        if (name.equals(BUILD) || name.startsWith(BUILD + "$")) {
            return defineBuild(name);
        }
        int r = name.indexOf(".R$");
        List<String> lines = r < 0 ? null : symbols.get(name.substring(0, r));
        return lines == null ? super.findClass(name) : defineR(name, name.substring(r + ".R$".length()), lines);
    }

    private Class<?> defineR(String className, String type, List<String> lines) {
        Map<String, Object> values = new HashMap<>();
        for (String line : lines) {
            String[] parts = line.strip().split(" ");
            if (!parts[0].equals(type)) {
                continue;
            }
            if (!type.equals("styleable")) {
                values.put(parts[1], ids.of(new ResourceReference(ResourceNamespace.RES_AUTO, ResourceType.fromClassName(type), parts[1])));
                continue;
            }
            int[] attributes = new int[parts.length - 2];
            for (int i = 0; i < attributes.length; i++) {
                attributes[i] = attribute(parts[i + 2]);
                values.put(parts[1] + "_" + parts[i + 2].replace(':', '_'), i);
            }
            values.put(parts[1], attributes);
        }
        return defineConstants(className, values);
    }

    /** The renderer has this class only under another name; Android Studio changes the libraries instead. */
    private Class<?> defineBuild(String name) throws ClassNotFoundException {
        Map<String, Object> values = new HashMap<>();
        try {
            for (Field field : Class.forName(name.replace(BUILD, "android.os._Original_Build")).getFields()) {
                if (Modifier.isStatic(field.getModifiers()) && field.get(null) != null) {
                    values.put(field.getName(), field.get(null));
                }
            }
        } catch (IllegalAccessException ex) {
            throw new ClassNotFoundException(name, ex);
        }
        return defineConstants(name, values);
    }

    private Class<?> defineConstants(String className, Map<String, Object> values) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, className.replace('.', '/'), null, "java/lang/Object", null);
        values.forEach((field, value) -> writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, field,
                Type.getDescriptor(MethodType.methodType(value.getClass()).unwrap().returnType()), null, null));
        writer.visitEnd();
        byte[] code = writer.toByteArray();
        Class<?> result = defineClass(className, code, 0, code.length);
        try {
            for (Map.Entry<String, Object> value : values.entrySet()) {
                result.getField(value.getKey()).set(null, value.getValue());
            }
        } catch (ReflectiveOperationException ex) {
            throw new LinkageError(className, ex);
        }
        return result;
    }

    private int attribute(String name) {
        if (name.startsWith("android:") || name.startsWith("android_")) {
            try {
                return Class.forName("android.R$attr").getField(name.substring("android:".length())).getInt(null);
            } catch (ReflectiveOperationException ex) {
                return 0; // newer than the renderer
            }
        }
        return ids.of(new ResourceReference(ResourceNamespace.RES_AUTO, ResourceType.ATTR, name));
    }
}
