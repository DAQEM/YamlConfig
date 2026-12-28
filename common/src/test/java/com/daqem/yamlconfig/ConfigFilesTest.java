package com.daqem.yamlconfig;

import com.daqem.yamlconfig.api.yaml.ConfigFiles;
import com.daqem.yamlconfig.api.yaml.YamlDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.LinkedBlockingQueue;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.*;

class ConfigFilesTest {
    @TempDir Path directory;

    @Test void failedMoveCleansUpAndAllowsRetry() throws IOException {
        var path = Files.createDirectory(directory.resolve("quest.yaml"));
        var original = Files.writeString(path.resolve("existing"), "safe");
        assertThrows(IOException.class, () -> ConfigFiles.writeAtomic(path, "failed"));
        assertEquals("safe", Files.readString(original));
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count());
        }
        Files.delete(original);
        Files.delete(path);
        ConfigFiles.writeAtomic(path, "recovered");
        assertEquals("recovered", Files.readString(path));
    }

    @Test void watchesOnlyExternalChangesAndStopsOnClose() throws Exception {
        Path file = directory.resolve("quest.yaml");
        var calls = new LinkedBlockingQueue<Path>();
        var watcher = ConfigFiles.watch(file, Duration.ofMillis(80), calls::add);
        try (watcher) {
            YamlDocument.parse("name: local").save(file);
            Files.writeString(directory.resolve("other.yaml"), "ignored");
            assertNull(calls.poll(300, MILLISECONDS));
            ConfigFiles.writeAtomic(file, "name: local2");
            for (int i = 0; i < 10; i++) Files.writeString(file, "name: " + i);
            assertEquals(file, calls.poll(3, SECONDS));
            assertNull(calls.poll(250, MILLISECONDS));
            Files.delete(file);
            assertEquals(file, calls.poll(3, SECONDS));
            Files.writeString(file, "name: recreated");
            assertEquals(file, calls.poll(3, SECONDS));
            Files.writeString(file, "name: pending");
        }
        watcher.close();
        Files.writeString(file, "name: closed");
        assertNull(calls.poll(250, MILLISECONDS));
    }

    @Test void badReloadDoesNotStopWatching() throws Exception {
        var file = directory.resolve("quest.yaml");
        var results = new LinkedBlockingQueue<String>();
        try (var watcher = ConfigFiles.watch(file, Duration.ofMillis(30), path -> {
            try {
                results.add(YamlDocument.read(path).render());
            } catch (IOException | RuntimeException e) {
                results.add("failed");
                throw new IllegalStateException(e);
            }
        })) {
            Files.writeString(file, "broken: [");
            assertEquals("failed", results.poll(3, SECONDS));
            Files.writeString(file, "ok: true");
            assertEquals("ok: true\n", results.poll(3, SECONDS));
        }
    }
}
