package com.daqem.yamlconfig.api.yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** UTF-8 file operations shared by documents and registered configs. */
public final class ConfigFiles {
    private static final Set<ConfigWatcher> WATCHERS = new HashSet<>();

    private ConfigFiles() {}

    /** Watch an existing directory's file. The callback runs on the watcher's thread after a quiet period. */
    public static synchronized ConfigWatcher watch(Path file, Duration debounce, Consumer<Path> callback) throws IOException {
        var watcher = new ConfigWatcher(file.toAbsolutePath().normalize(), debounce, callback);
        WATCHERS.add(watcher);
        watcher.start();
        return watcher;
    }

    static synchronized void unregister(ConfigWatcher watcher) {
        WATCHERS.remove(watcher);
    }

    /** Replace via a sibling temporary file. Fail without truncating the original if atomic moves are unsupported. */
    public static void writeAtomic(Path file, String text) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        Path directory = target.getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".yamlconfig-", ".tmp");
        try {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            Files.write(temporary, bytes);
            if (Files.exists(target) && Files.getFileAttributeView(target, PosixFileAttributeView.class) != null) {
                Files.setPosixFilePermissions(temporary, Files.getPosixFilePermissions(target));
            }
            synchronized (ConfigFiles.class) {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                WATCHERS.forEach(watcher -> watcher.written(target, bytes));
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
