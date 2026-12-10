package org.codinjutsu.tools.jenkins.util;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 测试 Jenkins 日志注解的隐藏和按类型着色
 *
 * @author whj
 * @date 2026/12/09
 */
class ConsoleNoteFilterTest {

    /**
     * Real note from Jenkins: hudson.tasks._maven.MavenWarningNote
     */
    private static final String MAVEN_WARNING_NOTE = "\u001B[8mha:////4MW3mLwKhEYoLwgLNPeD1tAfrIbPDl2GMF/xOEsisHipAAAAYh+LCAAAAAAAAP9b85aBtbiIQSWjNKU4P0+vJLE4u1gvPjexLDVPzxdEhicW5WXmpfvll6SeOJwgmrt9CSsTA0NFEYMUVEtyfl5xfk6qnjOEBilkgABGkMICAEQzmI1iAAAA\u001B[0m";
    private static final String HYPERLINK_NOTE = note("hudson.console.HyperlinkNote");
    private static final String ERROR_NOTE = note("hudson.tasks._maven.MavenErrorNote");
    private static final String PIPELINE_NOTE = note("org.jenkinsci.plugins.workflow.job.console.NewNodeConsoleNote");

    private static final String YELLOW = "\u001B[33m";
    private static final String RED = "\u001B[31m";
    private static final String GRAY = "\u001B[90m";
    private static final String RESET = "\u001B[0m";

    private final ConsoleNoteFilter filter = new ConsoleNoteFilter();

    @Test
    void readClassNameOfRealNote() {
        final String encoded = MAVEN_WARNING_NOTE.substring(ConsoleNoteFilter.PREAMBLE.length(),
                MAVEN_WARNING_NOTE.length() - ConsoleNoteFilter.POSTAMBLE.length());
        assertThat(ConsoleNoteFilter.noteClassName(encoded)).isEqualTo("hudson.tasks._maven.MavenWarningNote");
    }

    @Test
    void ignoreInvalidNote() {
        assertThat(ConsoleNoteFilter.noteClassName("not base64 !")).isNull();
        assertThat(ConsoleNoteFilter.noteClassName("AAAA")).isNull();
    }

    @Test
    void styleMavenWarningLine() {
        assertThat(filter.filter(MAVEN_WARNING_NOTE + "[WARNING] deprecated\nnext line\n"))
                .isEqualTo(YELLOW + "[WARNING] deprecated" + RESET + "\nnext line\n");
    }

    @Test
    void styleEndsBeforeWindowsLineEnding() {
        assertThat(filter.filter(ERROR_NOTE + "[ERROR] failed\r\n"))
                .isEqualTo(RED + "[ERROR] failed" + RESET + "\r\n");
    }

    @Test
    void stylePipelineLine() {
        assertThat(filter.filter(PIPELINE_NOTE + "[Pipeline] stage\n"))
                .isEqualTo(GRAY + "[Pipeline] stage" + RESET + "\n");
    }

    @Test
    void removeUnstyledNote() {
        assertThat(filter.filter("Started by user " + HYPERLINK_NOTE + "test\n"))
                .isEqualTo("Started by user test\n");
        assertThat(filter.flush()).isEmpty();
    }

    @Test
    void removeMultipleNotes() {
        assertThat(filter.filter("a" + HYPERLINK_NOTE + "b\n" + HYPERLINK_NOTE + HYPERLINK_NOTE + "c\n"))
                .isEqualTo("ab\nc\n");
    }

    @Test
    void keepTextWithoutNote() {
        assertThat(filter.filter("plain log line\n")).isEqualTo("plain log line\n");
    }

    @Test
    void keepOtherAnsiEscapeCodes() {
        final String colored = "\u001B[32mSUCCESS\u001B[0m\n";
        assertThat(filter.filter(colored)).isEqualTo(colored);
    }

    @Test
    void handleNoteSplitAcrossChunks() {
        final int split = MAVEN_WARNING_NOTE.length() / 2;
        assertThat(filter.filter("before\n" + MAVEN_WARNING_NOTE.substring(0, split))).isEqualTo("before\n");
        assertThat(filter.filter(MAVEN_WARNING_NOTE.substring(split) + "[WARNING] x\n"))
                .isEqualTo(YELLOW + "[WARNING] x" + RESET + "\n");
    }

    @Test
    void handlePreambleSplitAcrossChunks() {
        assertThat(filter.filter("before \u001B[8")).isEqualTo("before ");
        assertThat(filter.filter(HYPERLINK_NOTE.substring(3) + "after\n")).isEqualTo("after\n");
    }

    @Test
    void handleStyledLineSplitAcrossChunks() {
        assertThat(filter.filter(MAVEN_WARNING_NOTE + "[WARNING] first ")).isEqualTo(YELLOW + "[WARNING] first ");
        assertThat(filter.filter("part\nnext\n")).isEqualTo("part" + RESET + "\nnext\n");
    }

    @Test
    void releaseIncompletePrefixWhenNotANote() {
        assertThat(filter.filter("x \u001B[")).isEqualTo("x ");
        assertThat(filter.filter("32mgreen\n")).isEqualTo("\u001B[32mgreen\n");
    }

    @Test
    void flushAtEndOfLog() {
        assertThat(filter.filter("x " + HYPERLINK_NOTE.substring(0, 20))).isEqualTo("x ");
        assertThat(filter.flush()).isEqualTo(HYPERLINK_NOTE.substring(0, 20));
        assertThat(filter.flush()).isEmpty();
    }

    @Test
    void flushResetsActiveStyle() {
        assertThat(filter.filter(MAVEN_WARNING_NOTE + "[WARNING] no newline")).isEqualTo(YELLOW + "[WARNING] no newline");
        assertThat(filter.flush()).isEqualTo(RESET);
    }

    @Test
    void handleNull() {
        assertThat(filter.filter(null)).isEmpty();
    }

    /**
     * Encodes a note like {@code ConsoleNote#encodeToBytes} (with a dummy MAC); only the class descriptor is written.
     */
    private static String note(String className) {
        try {
            final ByteArrayOutputStream serialized = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(serialized))) {
                out.writeShort(0xACED);
                out.writeShort(5);
                out.writeByte(0x73);
                out.writeByte(0x72);
                final byte[] name = className.getBytes(StandardCharsets.UTF_8);
                out.writeShort(name.length);
                out.write(name);
            }
            final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(encoded)) {
                out.writeInt(-32);
                out.write(new byte[32]);
                out.writeInt(serialized.size());
                out.write(serialized.toByteArray());
            }
            return ConsoleNoteFilter.PREAMBLE + Base64.getEncoder().encodeToString(encoded.toByteArray())
                    + ConsoleNoteFilter.POSTAMBLE;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
