package org.codinjutsu.tools.jenkins;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.Properties;

public class Version {

    private Version() {
        throw new IllegalStateException("Utility class");
    }

    public static final String PLUGIN_ID = "Jenkins Control Plugin";
    public static final String PLUGIN_NAME = "Jenkins Plugin";

    /**
     * Resource written at build time (see {@code processResources} in build.gradle).
     */
    static final String VERSION_RESOURCE = "plugin-version.properties";

    /**
     * @return the plugin version, or empty if it is not available (e.g. resource not processed)
     */
    public static @NotNull Optional<String> getPluginVersion() {
        return Optional.ofNullable(readVersion(Version.class.getResourceAsStream(VERSION_RESOURCE)));
    }

    static @Nullable String readVersion(@Nullable InputStream versionResource) {
        if (versionResource == null) {
            return null;
        }
        try (InputStream in = versionResource) {
            final Properties properties = new Properties();
            properties.load(in);
            final String version = properties.getProperty("version", "").trim();
            // unexpanded placeholder means the resource was not processed by the build
            return version.isEmpty() || version.contains("${") ? null : version;
        } catch (IOException e) {
            return null;
        }
    }
}
