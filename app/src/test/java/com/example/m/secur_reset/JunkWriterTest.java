package com.example.m.secur_reset;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class JunkWriterTest {

    private final List<Long> reports = new ArrayList<>();
    private final JunkWriter.ProgressListener recorder = new JunkWriter.ProgressListener() {
        @Override
        public void onProgress(long written, long total) {
            reports.add(written);
        }
    };

    @Test
    public void writesExactlyTotalBytesWhenNotAMultipleOfChunkSize() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        long total = 3 * JunkWriter.CHUNK_SIZE + 17;

        long written = new JunkWriter(new Random(1), 1024).write(out, total, recorder);

        assertEquals(total, written);
        assertEquals(total, out.size());
    }

    @Test
    public void writesNothingForZeroBytesButStillReportsCompletion() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        long written = new JunkWriter(new Random(1), 1024).write(out, 0, recorder);

        assertEquals(0, written);
        assertEquals(0, out.size());
        assertEquals(1, reports.size());
        assertEquals(Long.valueOf(0), reports.get(0));
    }

    @Test
    public void throttlesProgressReportsAndAlwaysReportsTheEnd() throws IOException {
        long total = 10 * JunkWriter.CHUNK_SIZE + 5;
        long interval = 4 * JunkWriter.CHUNK_SIZE;

        new JunkWriter(new Random(1), interval).write(new ByteArrayOutputStream(), total, recorder);

        assertEquals(3, reports.size());
        assertEquals(Long.valueOf(4 * 1024), reports.get(0));
        assertEquals(Long.valueOf(8 * 1024), reports.get(1));
        assertEquals(Long.valueOf(total), reports.get(2));
    }

    @Test
    public void writtenBytesAreRandomNotZeroFilled() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new JunkWriter(new Random(42), 1024).write(out, 4096, null);

        int nonZero = 0;
        for (byte b : out.toByteArray()) {
            if (b != 0) {
                nonZero++;
            }
        }
        assertTrue("expected mostly non-zero bytes, got " + nonZero, nonZero > 4000);
    }

    @Test
    public void propagatesWriteFailuresSoTheCallerCanStillReset() {
        OutputStream full = new OutputStream() {
            private int count;

            @Override
            public void write(int b) throws IOException {
                throw new IOException("disk full");
            }

            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                if (++count > 2) {
                    throw new IOException("disk full");
                }
            }
        };

        try {
            new JunkWriter(new Random(1), 1024).write(full, 10 * 1024, recorder);
            fail("expected IOException");
        } catch (IOException expected) {
            assertEquals("disk full", expected.getMessage());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNegativeTotal() throws IOException {
        new JunkWriter(new Random(1), 1024).write(new ByteArrayOutputStream(), -1, null);
    }

    @Test
    public void percentHandlesEdgesAndLargeSizes() {
        assertEquals(0, JunkWriter.percent(0, 1000));
        assertEquals(50, JunkWriter.percent(500, 1000));
        assertEquals(100, JunkWriter.percent(1000, 1000));
        assertEquals(100, JunkWriter.percent(2000, 1000));
        assertEquals(100, JunkWriter.percent(0, 0));
        long sixtyFourGb = 64L * 1024 * 1024 * 1024;
        assertEquals(25, JunkWriter.percent(sixtyFourGb / 4, sixtyFourGb));
    }

    @Test
    public void randomNameIsAlphanumericWithRequestedLength() {
        String a = JunkWriter.randomName(new Random(1), 24);
        String b = JunkWriter.randomName(new Random(2), 24);

        assertEquals(24, a.length());
        assertTrue(a.matches("[A-Za-z0-9]{24}"));
        assertNotEquals(a, b);
    }
}
