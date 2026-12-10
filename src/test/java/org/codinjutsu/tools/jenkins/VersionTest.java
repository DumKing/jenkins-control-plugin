package org.codinjutsu.tools.jenkins;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 测试从构建生成的资源文件中读取插件版本
 *
 * @author whj
 * @date 2026/12/10
 */
class VersionTest {

    @Test
    void pluginVersionIsWrittenAtBuildTime() {
        assertThat(Version.getPluginVersion()).isPresent();
        assertThat(Version.getPluginVersion().orElseThrow()).doesNotContain("${").isNotBlank();
    }

    @Test
    void readVersion() {
        assertThat(Version.readVersion(stream("version=0.13.22\n"))).isEqualTo("0.13.22");
    }

    @Test
    void ignoreUnprocessedOrMissingVersion() {
        assertThat(Version.readVersion(stream("version=${pluginVersion}\n"))).isNull();
        assertThat(Version.readVersion(stream("other=1\n"))).isNull();
        assertThat(Version.readVersion(null)).isNull();
    }

    private static ByteArrayInputStream stream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.ISO_8859_1));
    }
}
