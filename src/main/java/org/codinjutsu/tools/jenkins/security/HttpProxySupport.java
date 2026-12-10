package org.codinjutsu.tools.jenkins.security;

import com.intellij.openapi.util.text.StringUtil;
import com.intellij.util.net.ProxyAuthentication;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.NTCredentials;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.client.config.RequestConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.util.function.BiFunction;

/**
 * Applies the IDE HTTP proxy settings to Apache HttpClient requests.
 * <p>
 * Replacement for the deprecated {@code IdeHttpClientHelpers.ApacheHttpClient4}: the proxy is selected by the IDE
 * proxy selector and credentials are taken from the known IDE proxy authentication.
 *
 * @author whj
 * @date 2026/12/10
 */
final class HttpProxySupport {

    private HttpProxySupport() {
    }

    static void applyIdeProxy(@NotNull RequestConfig.Builder requestConfig,
                              @NotNull CredentialsProvider credentialsProvider,
                              @NotNull Proxy proxy) {
        applyProxy(requestConfig, credentialsProvider, proxy,
                (host, port) -> ProxyAuthentication.getInstance().getKnownAuthentication(host, port));
    }

    static void applyProxy(@NotNull RequestConfig.Builder requestConfig,
                           @NotNull CredentialsProvider credentialsProvider,
                           @NotNull Proxy proxy,
                           @NotNull BiFunction<String, Integer, com.intellij.credentialStore.@Nullable Credentials> credentialsLookup) {
        if (proxy.type() != Proxy.Type.HTTP || !(proxy.address() instanceof InetSocketAddress address)) {
            return;
        }
        final String host = address.getHostString();
        final int port = address.getPort();
        requestConfig.setProxy(new HttpHost(host, port));

        final var credentials = credentialsLookup.apply(host, port);
        if (credentials == null || StringUtil.isEmpty(credentials.getUserName())) {
            return;
        }
        final String login = credentials.getUserName();
        final String password = StringUtil.notNullize(credentials.getPasswordAsString());
        // same as the IDE helper: NTLM ('DOMAIN\\user') and basic credentials for the proxy
        credentialsProvider.setCredentials(new AuthScope(host, port, AuthScope.ANY_REALM, "NTLM"),
                createNtCredentials(login, password));
        credentialsProvider.setCredentials(new AuthScope(host, port), new UsernamePasswordCredentials(login, password));
    }

    /**
     * @param login {@code user}, {@code DOMAIN\\user} or {@code DOMAIN/user}
     */
    static @NotNull NTCredentials createNtCredentials(@NotNull String login, @NotNull String password) {
        final String normalizedLogin = login.replace('\\', '/');
        final int domainSeparator = normalizedLogin.indexOf('/');
        if (domainSeparator < 0) {
            return new NTCredentials(normalizedLogin, password, null, null);
        }
        return new NTCredentials(normalizedLogin.substring(domainSeparator + 1), password, null,
                normalizedLogin.substring(0, domainSeparator));
    }
}
