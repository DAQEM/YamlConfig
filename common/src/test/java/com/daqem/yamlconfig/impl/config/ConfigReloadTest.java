package com.daqem.yamlconfig.impl.config;

import com.daqem.yamlconfig.api.config.ConfigExtension;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.IConfigEnum;
import com.daqem.yamlconfig.api.config.entry.numeric.IIntegerConfigEntry;
import com.daqem.yamlconfig.api.config.entry.serializer.IConfigEntrySerializer;
import com.daqem.yamlconfig.api.config.entry.type.IConfigEntryType;
import com.daqem.yamlconfig.impl.config.entry.StackConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.numeric.IntegerConfigEntry;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;

class ConfigReloadTest {
    private static final long QUIET = 500;
    @TempDir Path directory;

    // Keep unit tests independent of the mod registry bootstrap.
    private static final IConfigEntryType<IIntegerConfigEntry, Integer> TYPE = new IConfigEntryType<>() {
        public Identifier getId() { return Identifier.parse("test:integer"); }
        public IConfigEntrySerializer<IIntegerConfigEntry, Integer> getSerializer() {
            return new IntegerConfigEntry.Serializer();
        }
    };

    private ServerConfig config() {
        var fields = new LinkedHashMap<String, IConfigEntry<?>>();
        for (String key : new String[]{"first", "second"}) {
            fields.put(key, new IntegerConfigEntry(key, 1, 0, 10) {
                @Override @SuppressWarnings("unchecked")
                public IConfigEntryType<IConfigEntry<Integer>, Integer> getType() {
                    return (IConfigEntryType<IConfigEntry<Integer>, Integer>) (IConfigEntryType<?, ?>) TYPE;
                }
            });
        }
        return new ServerConfig("test", "example", ConfigExtension.YAML, directory, new StackConfigEntry("parent", fields));
    }

    private static void edit(Path file, String text, long modified) throws IOException {
        Files.writeString(file, text);
        Files.setLastModifiedTime(file, FileTime.fromMillis(modified));
    }

    @Test void ownWritesAreNotExternalChanges() {
        var config = config();
        config.load(); // Creates the file with defaults.
        assertFalse(config.fileTracker().changed(0, QUIET));
        assertFalse(config.fileTracker().changed(QUIET * 2, QUIET));
        config.save();
        assertFalse(config.fileTracker().changed(QUIET * 4, QUIET));
        assertFalse(config.fileTracker().changed(QUIET * 6, QUIET));
    }

    @Test void reportsAnEditOnceItIsQuietAndReloadsAtomically() throws IOException {
        var config = config();
        config.load();
        Path file = directory.resolve("example.yaml");
        var tracker = config.fileTracker();

        edit(file, "first: 4\nsecond: 5\n", 1_000);
        assertFalse(tracker.changed(0, QUIET), "first sighting starts the quiet period");
        assertFalse(tracker.changed(QUIET - 1, QUIET));
        edit(file, "first: 6\nsecond: 7\n# still typing\n", 2_000);
        assertFalse(tracker.changed(QUIET, QUIET), "a further write restarts the quiet period");
        assertTrue(tracker.changed(QUIET * 2, QUIET));
        assertTrue(config.reload());
        assertEquals(6, config.getEntries().get("first").get());
        assertEquals(7, config.getEntries().get("second").get());
        assertFalse(tracker.changed(QUIET * 3, QUIET), "reloading remembers the new content");

        edit(file, "first: [", 3_000);
        assertFalse(tracker.changed(QUIET * 4, QUIET));
        assertTrue(tracker.changed(QUIET * 6, QUIET));
        assertFalse(config.reload(), "a broken file is rejected");
        assertEquals(6, config.getEntries().get("first").get());
        assertFalse(tracker.changed(QUIET * 8, QUIET), "a rejected file is not retried until edited again");
    }

    @Test void touchingWithoutChangesAndDeletingAreIgnored() throws IOException {
        var config = config();
        config.load();
        Path file = directory.resolve("example.yaml");
        var tracker = config.fileTracker();
        Files.setLastModifiedTime(file, FileTime.fromMillis(5_000));
        assertFalse(tracker.changed(0, QUIET));
        assertFalse(tracker.changed(QUIET, QUIET), "identical content is not a change");
        Files.delete(file);
        assertFalse(tracker.changed(QUIET * 2, QUIET));
        assertFalse(tracker.changed(QUIET * 4, QUIET));
        assertFalse(config.reload());
        assertFalse(Files.exists(file), "reload never recreates a deleted file");
    }

    @Test void unwatchedConfigsAreSkipped() throws IOException {
        var config = config();
        config.load();
        config.setWatched(false);
        edit(directory.resolve("example.yaml"), "first: 9\n", 9_000);
        assertFalse(ConfigReloader.reloadIfChanged(config, 0));
        assertFalse(ConfigReloader.reloadIfChanged(config, Long.MAX_VALUE / 2));
        assertEquals(1, config.getEntries().get("first").get());
        config.setWatched(true);
        assertFalse(ConfigReloader.reloadIfChanged(config, 0));
        assertTrue(ConfigReloader.reloadIfChanged(config, ConfigReloader.QUIET_NANOS));
        assertEquals(9, config.getEntries().get("first").get());
    }

    @Test void readableEnumNames() {
        assertEquals("Top Left", IConfigEnum.readableName("TOP_LEFT"));
        assertEquals("Hard", IConfigEnum.readableName("HARD"));
        assertEquals("Top Left", IConfigEnum.readableName("topLeft"));
        assertEquals("Item 2", IConfigEnum.readableName("ITEM_2"));
        assertEquals("", IConfigEnum.readableName("_"));
        assertEquals("yamlconfig.mod.client.tracker.anchor.top_left",
                IConfigEnum.translationKey("mod.client.tracker.anchor", Anchor.TOP_LEFT));
    }

    private enum Anchor { TOP_LEFT }
}
