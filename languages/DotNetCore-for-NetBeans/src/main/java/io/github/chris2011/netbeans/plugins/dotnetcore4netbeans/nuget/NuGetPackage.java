package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

/**
 * A package as the lists show it.
 *
 * @param installed the version in the project, null when it is not installed
 * @param latest the newest version, null when nobody asked for it
 * @param description empty when unknown, like the other texts
 */
record NuGetPackage(String id, String installed, String latest, String description, String owners, long downloads) {

    static NuGetPackage installed(String id, String version) {
        return new NuGetPackage(id, version, null, "", "", 0);
    }
}
