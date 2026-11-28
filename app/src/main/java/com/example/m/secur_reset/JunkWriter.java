package com.example.m.secur_reset;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Random;

/**
 * Writes random bytes to a stream and reports progress.
 *
 * Plain Java (no Android classes) so it can be unit tested on the host.
 */
final class JunkWriter {

    /** Receives progress updates while junk is being written. */
    interface ProgressListener {
        void onProgress(long written, long total);
    }

    static final int CHUNK_SIZE = 1024;
    /** Report progress about once per MiB instead of once per KiB to avoid flooding the UI thread. */
    static final long DEFAULT_REPORT_INTERVAL = 1024L * 1024L;

    private static final char[] NAME_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789".toCharArray();

    private final Random random;
    private final long reportInterval;

    JunkWriter(Random random, long reportInterval) {
        if (reportInterval <= 0) {
            throw new IllegalArgumentException("reportInterval must be positive");
        }
        this.random = random;
        this.reportInterval = reportInterval;
    }

    /**
     * Writes exactly {@code total} random bytes to {@code out}.
     * The listener is called at least every {@code reportInterval} bytes and always once at the end.
     *
     * @return the number of bytes written
     */
    long write(OutputStream out, long total, ProgressListener listener) throws IOException {
        if (total < 0) {
            throw new IllegalArgumentException("total must not be negative");
        }
        byte[] buffer = new byte[CHUNK_SIZE];
        long written = 0;
        long lastReported = 0;
        while (written < total) {
            int len = (int) Math.min(CHUNK_SIZE, total - written);
            random.nextBytes(buffer);
            out.write(buffer, 0, len);
            written += len;
            if (listener != null && written - lastReported >= reportInterval && written < total) {
                listener.onProgress(written, total);
                lastReported = written;
            }
        }
        out.flush();
        if (listener != null) {
            listener.onProgress(written, total);
        }
        return written;
    }

    /** Progress as a whole percentage in [0, 100]; 100 when there is nothing to write. */
    static int percent(long written, long total) {
        if (total <= 0) {
            return 100;
        }
        long clamped = Math.max(0, Math.min(written, total));
        return (int) ((clamped * 100) / total);
    }

    /** Random alphanumeric name of the given length. */
    static String randomName(Random random, int length) {
        StringBuilder name = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            name.append(NAME_CHARS[random.nextInt(NAME_CHARS.length)]);
        }
        return name.toString();
    }
}
