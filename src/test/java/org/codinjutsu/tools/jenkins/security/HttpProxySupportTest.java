package org.codinjutsu.tools.jenkins.security;

import com.intellij.credentialStore.Credentials;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.NTCredentials;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.Proxy;

import static org.assertj.core.api.Assertions.assertThat;

class HttpProxySupportTest {

    private final RequestConfig.Builder requestConfig = RequestConfig.custom();
    private final BasicCredentialsProvider credentialsProvider = new BasicCredentialsProvider();

    @Test
    void noProxy() {
        HttpProxySupport.applyProxy(requestConfig, credentialsProvider, Proxy.NO_PROXY, (host, port) -> null);
        assertThat(requestConfig.build().getProxy()).isNull();
    }

    @Test
    void socksProxyIsNotHandled() {
        HttpProxySupport.applyProxy(requestConfig, credentialsProvider,
                new Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved("socks.example.org", 1080)),
                (host, port) -> null);
        assertThat(requestConfig.build().getProxy()).isNull();
    }

    @Test
    void httpProxyWithoutCredentials() {
        HttpProxySupport.applyProxy(requestConfig, credentialsProvider, httpProxy(), (host, port) -> null);
        assertThat(requestConfig.build().getProxy()).isEqualTo(new HttpHost("proxy.example.org", 3128));
        assertThat(credentialsProvider.getCredentials(new AuthScope("proxy.example.org", 3128))).isNull();
    }

    @Test
    void httpProxyWithCredentials() {
        HttpProxySupport.applyProxy(requestConfig, credentialsProvider, httpProxy(),
                (host, port) -> "proxy.example.org".equals(host) && port == 3128 ? new Credentials("DOMAIN\\user", "secret") : null);
        assertThat(requestConfig.build().getProxy()).isEqualTo(new HttpHost("proxy.example.org", 3128));

        final var basic = credentialsProvider.getCredentials(new AuthScope("proxy.example.org", 3128));
        assertThat(basic).isNotNull();
        assertThat(basic.getUserPrincipal().getName()).isEqualTo("DOMAIN\\user");
        assertThat(basic.getPassword()).isEqualTo("secret");

        final var ntlm = credentialsProvider.getCredentials(
                new AuthScope("proxy.example.org", 3128, AuthScope.ANY_REALM, "NTLM"));
        assertThat(ntlm).isInstanceOf(NTCredentials.class);
        assertThat(((NTCredentials) ntlm).getDomain()).isEqualTo("DOMAIN");
        assertThat(((NTCredentials) ntlm).getUserName()).isEqualTo("user");
    }

    private static Proxy httpProxy() {
        return new Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved("proxy.example.org", 3128));
    }
}
