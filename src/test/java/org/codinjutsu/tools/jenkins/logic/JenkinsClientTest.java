package org.codinjutsu.tools.jenkins.logic;

import org.codinjutsu.tools.jenkins.security.SecurityClient;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 测试 JenkinsClient 对 Jenkins 返回地址的映射
 *
 * @author whj
 * @date 2026/12/09
 */
class JenkinsClientTest {

    private final JenkinsClient jenkinsClient = new JenkinsClient(URI.create("https://jks.365001.xyz/"),
            Mockito.mock(SecurityClient.class),
            new JenkinsUrlMapper("https://jks.365001.xyz", "https://abl-jks.aboluo.tech/"));

    @Test
    void mapAbsoluteUrlReportedByJenkins() {
        assertThat(jenkinsClient.mapPath("https://abl-jks.aboluo.tech/job/java-test/3/logText/progressiveText"))
                .isEqualTo("https://jks.365001.xyz/job/java-test/3/logText/progressiveText");
    }

    @Test
    void keepRelativePath() {
        assertThat(jenkinsClient.mapPath("/job/java-test/")).isEqualTo("/job/java-test/");
        assertThat(jenkinsClient.mapPath(null)).isNull();
    }
}
