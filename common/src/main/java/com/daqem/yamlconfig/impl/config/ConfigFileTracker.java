package com.daqem.yamlconfig.impl.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Remembers the content a config last loaded or wrote and reports external edits once the file
 * has stopped changing. Polling keeps this free of threads and per-file OS watch handles.
 */
public final class ConfigFileTracker {
    private record Stamp(long modified, long size) {}

    private final Path file;
    private Stamp known;
    private byte[] knownDigest;
    private Stamp pending;
    private long pendingSince;

    public ConfigFileTracker(Path file) {
        this.file = file;
    }

    /** Record the current file content as our own, so it never counts as an external edit. */
    public synchronized void remember() {
        try {
            Stamp stamp = stamp();
            known = stamp;
            knownDigest = digest(Files.readAllBytes(file));
        } catch (IOException e) {
            known = null;
            knownDigest = null;
        }
        pending = null;
    }

    /**
     * Returns true once the file's content differs from what was last remembered and its size and
     * modification time stayed the same for {@code quietNanos}. A missing file never counts.
     * The caller must reload and then call {@link #remember()}.
     */
    public synchronized boolean changed(long now, long quietNanos) {
        Stamp stamp;
        try {
            stamp = stamp();
        } catch (IOException e) {
            pending = null;
            return false;
        }
        if (stamp.equals(known)) {
            pending = null;
            return false;
        }
        if (!stamp.equals(pending)) {
            pending = stamp;
            pendingSince = now;
            return false;
        }
        if (now - pendingSince < quietNanos) return false;
        try {
            byte[] digest = digest(Files.readAllBytes(file));
            if (knownDigest != null && Arrays.equals(digest, knownDigest)) {
                // Touched or rewritten with identical content.
                known = stamp;
                pending = null;
                return false;
            }
        } catch (IOException e) {
            return false;
        }
        return true;
    }

    private Stamp stamp() throws IOException {
        if (!Files.isRegularFile(file)) throw new NoSuchFileException(file.toString());
        return new Stamp(Files.getLastModifiedTime(file).toMillis(), Files.size(file));
    }

    private static byte[] digest(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
