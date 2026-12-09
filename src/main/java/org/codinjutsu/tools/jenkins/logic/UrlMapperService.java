package org.codinjutsu.tools.jenkins.logic;

import com.intellij.openapi.components.Service;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.util.UriUtil;
import org.codinjutsu.tools.jenkins.JenkinsSettings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.UnaryOperator;

@Service
final class UrlMapperService {

    public @NotNull UnaryOperator<String> getMapper(@NotNull JenkinsSettings jenkinsSettings, @NotNull String serverUrl) {
        return getMapper(jenkinsSettings, serverUrl, null);
    }

    /**
     * Creates a mapper which rewrites URLs reported by Jenkins to the configured server address.
     * <p>
     * If 'Jenkins URL' is configured (and differs from the server address) it is used as the source URL.
     * Otherwise, the URL reported by the Jenkins server itself is used. This handles Jenkins behind a reverse proxy,
     * where Jenkins reports an internal URL (e.g. {@code https://jenkins.internal/}) which is not reachable from the IDE.
     */
    public @NotNull UnaryOperator<String> getMapper(@NotNull JenkinsSettings jenkinsSettings, @NotNull String serverUrl,
                                                    @Nullable String jenkinsUrlFromServer) {
        final String jenkinsUrl = Optional.of(jenkinsSettings.getJenkinsUrl())
                .filter(StringUtil::isNotEmpty)
                .filter(configured -> !isSameUrl(configured, serverUrl))
                .orElse(StringUtil.notNullize(jenkinsUrlFromServer));
        return getMapper(jenkinsUrl, serverUrl);
    }

    public @NotNull UnaryOperator<String> getMapper(@NotNull String jenkinsUrl, @NotNull String serverUrl) {
        final boolean useDefault = StringUtil.isEmpty(jenkinsUrl) || isSameUrl(jenkinsUrl, serverUrl);
        return useDefault ? UnaryOperator.identity() :
                new JenkinsUrlMapper(serverUrl, jenkinsUrl);
    }

    private static boolean isSameUrl(@NotNull String left, @NotNull String right) {
        return StringUtil.equalsIgnoreCase(UriUtil.trimTrailingSlashes(left), UriUtil.trimTrailingSlashes(right));
    }
}
