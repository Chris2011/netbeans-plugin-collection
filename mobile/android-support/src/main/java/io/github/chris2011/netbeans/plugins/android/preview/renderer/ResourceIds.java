package io.github.chris2011.netbeans.plugins.android.preview.renderer;

import com.android.ide.common.rendering.api.ResourceReference;
import java.util.HashMap;
import java.util.Map;

/** Numbers of the resources of the app, as the real build would give them. */
final class ResourceIds {

    private static final int APP = 0x7f000000;

    private final Map<ResourceReference, Integer> ids = new HashMap<>();
    private final Map<Integer, ResourceReference> references = new HashMap<>();

    synchronized int of(ResourceReference resource) {
        return ids.computeIfAbsent(resource, key -> {
            int id = APP + (key.getResourceType().ordinal() + 1 << 16) + references.size();
            references.put(id, key);
            return id;
        });
    }

    synchronized ResourceReference find(int id) {
        return references.get(id);
    }
}
