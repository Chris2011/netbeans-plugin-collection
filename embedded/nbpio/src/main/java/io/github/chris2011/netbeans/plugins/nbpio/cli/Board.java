package io.github.chris2011.netbeans.plugins.nbpio.cli;

import java.util.List;

/** A board PlatformIO knows. {@code frameworks} is empty for boards without one. */
public record Board(String id, String name, String platform, List<String> frameworks) {

    @Override
    public String toString() {
        return name + " (" + id + ")"; // some names exist twice
    }
}
