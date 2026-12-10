package org.codinjutsu.tools.jenkins.util;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.GZIPInputStream;

/**
 * Handles Jenkins console notes ({@code hudson.console.ConsoleNote}) embedded in the raw console log, similar to
 * the Jenkins web page.
 * <p>
 * A console note is encoded as {@code ESC[8mha:<base64>ESC[0m} and annotates the rest of the line. The web page
 * hides the note and, depending on the note type, styles the annotated line (e.g. Maven warnings, pipeline steps).
 * This filter removes the note and translates known note types into ANSI escape codes, which are rendered by the
 * console. Notes may be split across log chunks, so the filter is stateful and must be used for one log only.
 *
 * @author whj
 * @date 2026/12/09
 */
public final class ConsoleNoteFilter {

    static final String PREAMBLE = "\u001B[8mha:";
    static final String POSTAMBLE = "\u001B[0m";
    static final String RESET = "\u001B[0m";
    /**
     * Guard against unbounded buffering if a note is never terminated.
     */
    private static final int MAX_PENDING_NOTE_LENGTH = 1024 * 1024;

    enum Style {
        NONE(""),
        WARNING("\u001B[33m"),
        ERROR("\u001B[31m"),
        PIPELINE("\u001B[90m"),
        BOLD("\u001B[1m");

        private final String ansiCode;

        Style(String ansiCode) {
            this.ansiCode = ansiCode;
        }
    }

    private final StringBuilder pending = new StringBuilder();
    private Style activeStyle = Style.NONE;

    /**
     * @return the chunk without console notes; text which might belong to an incomplete note is kept back
     */
    public @NotNull String filter(@Nullable String chunk) {
        if (chunk != null) {
            pending.append(chunk);
        }
        final String text = pending.toString();
        pending.setLength(0);

        final StringBuilder out = new StringBuilder(text.length());
        int pos = 0;
        while (pos < text.length()) {
            final int noteStart = text.indexOf(PREAMBLE, pos);
            if (noteStart < 0) {
                final int keepFrom = text.length() - partialPreambleLength(text, pos);
                appendText(out, text, pos, keepFrom);
                pending.append(text, keepFrom, text.length());
                break;
            }
            appendText(out, text, pos, noteStart);
            final int noteEnd = text.indexOf(POSTAMBLE, noteStart + PREAMBLE.length());
            if (noteEnd < 0) {
                if (text.length() - noteStart > MAX_PENDING_NOTE_LENGTH) {
                    appendText(out, text, noteStart, text.length());
                } else {
                    pending.append(text, noteStart, text.length());
                }
                break;
            }
            startStyle(out, styleOf(text.substring(noteStart + PREAMBLE.length(), noteEnd)));
            pos = noteEnd + POSTAMBLE.length();
        }
        return out.toString();
    }

    /**
     * @return remaining buffered text at the end of the log
     */
    public @NotNull String flush() {
        final StringBuilder out = new StringBuilder(pending);
        pending.setLength(0);
        if (activeStyle != Style.NONE) {
            out.append(RESET);
            activeStyle = Style.NONE;
        }
        return out.toString();
    }

    private void startStyle(@NotNull StringBuilder out, @NotNull Style style) {
        if (style == Style.NONE) {
            return;
        }
        if (activeStyle != Style.NONE) {
            out.append(RESET);
        }
        out.append(style.ansiCode);
        activeStyle = style;
    }

    /**
     * Appends plain text; an active style ends at the end of the line (like the web page).
     */
    private void appendText(@NotNull StringBuilder out, @NotNull String text, int from, int to) {
        int start = from;
        while (start < to && activeStyle != Style.NONE) {
            final int lineEnd = text.indexOf('\n', start);
            if (lineEnd < 0 || lineEnd >= to) {
                break;
            }
            final int contentEnd = lineEnd > start && text.charAt(lineEnd - 1) == '\r' ? lineEnd - 1 : lineEnd;
            out.append(text, start, contentEnd).append(RESET);
            activeStyle = Style.NONE;
            start = contentEnd;
        }
        out.append(text, start, to);
    }

    /**
     * @return length of a suffix of {@code text[from..]} which is a prefix of the preamble
     */
    private static int partialPreambleLength(@NotNull String text, int from) {
        final int max = Math.min(PREAMBLE.length() - 1, text.length() - from);
        for (int length = max; length > 0; length--) {
            if (text.startsWith(PREAMBLE.substring(0, length), text.length() - length)) {
                return length;
            }
        }
        return 0;
    }

    static @NotNull Style styleOf(@NotNull String encodedNote) {
        final String className = noteClassName(encodedNote);
        if (className == null) {
            return Style.NONE;
        }
        if (className.endsWith("MavenWarningNote")) {
            return Style.WARNING;
        }
        if (className.endsWith("MavenErrorNote")) {
            return Style.ERROR;
        }
        if (className.endsWith("NewNodeConsoleNote")) {
            return Style.PIPELINE;
        }
        if (className.endsWith("MojoNote") || className.endsWith("AntTargetNote")) {
            return Style.BOLD;
        }
        return Style.NONE;
    }

    /**
     * Reads the class name of a console note without deserializing it.
     * Format (see {@code ConsoleNote#encodeToBytes}): [-macLength, mac], length, gzip(java serialized note).
     */
    static @Nullable String noteClassName(@NotNull String encodedNote) {
        try {
            final byte[] bytes = Base64.getDecoder().decode(encodedNote.trim());
            final DataInputStream data = new DataInputStream(new ByteArrayInputStream(bytes));
            final int macSize = -data.readInt();
            final int size;
            if (macSize > 0) {
                data.skipBytes(macSize);
                size = data.readInt();
            } else {
                size = -macSize;
            }
            if (size <= 0 || size > bytes.length) {
                return null;
            }
            final byte[] gzip = new byte[size];
            data.readFully(gzip);
            try (InputStream serialized = new GZIPInputStream(new ByteArrayInputStream(gzip))) {
                return readSerializedClassName(serialized);
            }
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }

    private static @Nullable String readSerializedClassName(@NotNull InputStream serialized) throws IOException {
        final DataInputStream in = new DataInputStream(serialized);
        // STREAM_MAGIC, STREAM_VERSION, TC_OBJECT, TC_CLASSDESC
        if (in.readUnsignedShort() != 0xACED || in.readUnsignedShort() != 5
                || in.readUnsignedByte() != 0x73 || in.readUnsignedByte() != 0x72) {
            return null;
        }
        final byte[] name = new byte[in.readUnsignedShort()];
        in.readFully(name);
        return new String(name, StandardCharsets.UTF_8);
    }
}
