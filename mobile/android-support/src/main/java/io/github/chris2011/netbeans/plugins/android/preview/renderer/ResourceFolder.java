package io.github.chris2011.netbeans.plugins.android.preview.renderer;

import com.android.ide.common.rendering.api.AttrResourceValue;
import com.android.ide.common.rendering.api.ResourceNamespace;
import com.android.ide.common.rendering.api.ResourceValue;
import com.android.ide.common.rendering.api.StyleableResourceValue;
import com.android.ide.common.resources.MergingException;
import com.android.ide.common.resources.ResourceMergerItem;
import com.android.ide.common.resources.ResourceSet;
import com.android.ide.common.resources.ResourceValueMap;
import com.android.ide.common.resources.configuration.FolderConfiguration;
import com.android.resources.ResourceType;
import com.android.utils.StdLogger;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A folder "res" with all its values, pictures and layouts. */
final class ResourceFolder {

    /** Every variant of a resource: for other sizes, languages, at night. */
    private final Map<ResourceType, Map<String, List<ResourceMergerItem>>> types = new EnumMap<>(ResourceType.class);

    ResourceFolder(ResourceNamespace namespace, File folder) {
        ResourceSet set = new ResourceSet(folder.getPath(), namespace, null, false, null);
        set.setCheckDuplicates(false);
        set.setShouldParseResourceIds(namespace != ResourceNamespace.ANDROID); // takes long, and those have fixed ids
        set.addSource(folder);
        try {
            set.loadFromFiles(new StdLogger(StdLogger.Level.ERROR));
        } catch (MergingException ex) {
            System.err.println(ex.getMessage()); // a file that is being edited: the others are loaded
        }
        for (ResourceMergerItem item : set.getDataMap().values()) {
            types.computeIfAbsent(item.getType(), type -> new HashMap<>()).computeIfAbsent(item.getName(), name -> new ArrayList<>()).add(item);
        }
    }

    /** The values that a device with this configuration takes. A later folder wins: the app comes after its libraries. */
    static Map<ResourceType, ResourceValueMap> values(List<ResourceFolder> folders, FolderConfiguration device) {
        Map<ResourceType, ResourceValueMap> result = new EnumMap<>(ResourceType.class);
        for (ResourceType type : ResourceType.values()) {
            result.put(type, ResourceValueMap.create());
        }
        for (ResourceFolder folder : folders) {
            folder.types.forEach((type, names) -> names.values().forEach(items -> {
                ResourceMergerItem item = device.findMatchingConfigurable(items);
                ResourceValue value = item == null ? null : item.getResourceValue();
                if (value != null) {
                    result.get(type).put(value);
                }
            }));
        }
        return result;
    }

    /** Names of the values that attributes such as layout_width know, with their numbers. */
    static Map<String, Map<String, Integer>> enumValues(Map<ResourceType, ResourceValueMap> values) {
        Map<String, Map<String, Integer>> result = new HashMap<>();
        values.get(ResourceType.ATTR).values().forEach(value -> collect(value, result));
        for (ResourceValue value : values.get(ResourceType.STYLEABLE).values()) {
            if (value instanceof StyleableResourceValue styleable) {
                styleable.getAllAttributes().forEach(attribute -> collect(attribute, result));
            }
        }
        return result;
    }

    private static void collect(ResourceValue value, Map<String, Map<String, Integer>> result) {
        if (value instanceof AttrResourceValue attribute && attribute.getAttributeValues() != null
                && !attribute.getAttributeValues().isEmpty()) {
            result.put(value.getName(), attribute.getAttributeValues());
        }
    }
}
