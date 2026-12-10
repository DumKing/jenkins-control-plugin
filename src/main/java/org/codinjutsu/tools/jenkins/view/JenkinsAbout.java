package org.codinjutsu.tools.jenkins.view;

import com.intellij.ide.AboutPopupDescriptionProvider;
import org.codinjutsu.tools.jenkins.Version;
import org.jetbrains.annotations.Nullable;

public class JenkinsAbout implements AboutPopupDescriptionProvider {

    @Nullable
    @Override
    public String getDescription() {
        // read from the plugin itself: the platform API to look up plugin descriptors is internal
        return Version.getPluginVersion()
                .map(version -> String.format("%s %s", Version.PLUGIN_NAME, version))
                .orElse(null);
    }
}
