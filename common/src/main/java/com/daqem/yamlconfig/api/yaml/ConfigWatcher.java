package com.daqem.yamlconfig.api.yaml;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static java.nio.file.StandardWatchEventKinds.*;

/** Watches one path across replacement, deletion and recreation. Close when its owner stops. */
public final class ConfigWatcher implements Closeable {
    private static final System.Logger LOGGER = System.getLogger(ConfigWatcher.class.getName());
    private final Path file;
    private final long delay;
    private final Consumer<Path> callback;
    private final WatchService service;
    private final Thread worker;
    private volatile boolean closed;
    private byte[] lastWrite;

    ConfigWatcher(Path file, Duration debounce, Consumer<Path> callback) throws IOException {
        this.file = file;
        this.delay = debounce.toNanos();
        if (delay <= 0) throw new IllegalArgumentException("Expected a positive debounce duration");
        this.callback = Objects.requireNonNull(callback);
        this.worker = Thread.ofVirtual().name("yamlconfig-" + file.getFileName()).unstarted(this::run);
        this.service = file.getFileSystem().newWatchService();
        try {
            file.getParent().register(service, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE);
        } catch (IOException | RuntimeException e) {
            service.close();
            throw e;
        }
    }

    void start() { worker.start(); }

    void written(Path target, byte[] text) {
        if (file.equals(target)) lastWrite = text;
    }

    private boolean ownWrite() {
        byte[] expected;
        synchronized (ConfigFiles.class) {
            expected = lastWrite;
        }
        if (expected == null) return false;
        try {
            if (Files.size(file) == expected.length && Arrays.equals(expected, Files.readAllBytes(file))) return true;
        } catch (IOException ignored) {
            // A deletion or unreadable replacement still needs to reach the owner.
        }
        synchronized (ConfigFiles.class) {
            if (expected != lastWrite) return true; // Another atomic write superseded this event.
            lastWrite = null;
        }
        return false;
    }

    private void run() {
        try (service) {
            boolean pending = false;
            long deadline = 0;
            while (!closed) {
                long remaining = deadline - System.nanoTime();
                if (pending && remaining <= 0) {
                    pending = false;
                    if (!ownWrite() && !closed) {
                        try {
                            callback.accept(file);
                        } catch (RuntimeException e) {
                            LOGGER.log(System.Logger.Level.WARNING, "Reload failed for " + file, e);
                        }
                    }
                    continue;
                }
                WatchKey key = pending ? service.poll(remaining, TimeUnit.NANOSECONDS) : service.take();
                if (key == null) continue;
                for (var event : key.pollEvents()) {
                    if (event.kind() == OVERFLOW || file.getFileName().equals(event.context())) {
                        pending = true;
                        deadline = System.nanoTime() + delay;
                    }
                }
                if (!key.reset()) break;
            }
        } catch (ClosedWatchServiceException ignored) {
            // close() wakes a blocked take or poll.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            LOGGER.log(System.Logger.Level.WARNING, "Failed to close watcher for " + file, e);
        } finally {
            ConfigFiles.unregister(this);
        }
    }

    /** Cancel pending notifications and wait for an in-progress callback, unless called by that callback. */
    @Override
    public void close() throws IOException {
        closed = true;
        service.close();
        if (Thread.currentThread() != worker) {
            try {
                worker.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted closing watcher for " + file, e);
            }
        }
    }
}
