package com.daqem.yamlconfig.networking.c2s;

import com.daqem.knot.permissions.PermissionsService;
import com.daqem.yamlconfig.api.config.ConfigExtension;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.numeric.IIntegerConfigEntry;
import com.daqem.yamlconfig.api.config.entry.serializer.IConfigEntrySerializer;
import com.daqem.yamlconfig.api.config.entry.type.IConfigEntryType;
import com.daqem.yamlconfig.api.exception.ConfigEntryValidationException;
import com.daqem.yamlconfig.api.yaml.YamlDocumentException;
import com.daqem.yamlconfig.impl.config.ClientConfig;
import com.daqem.yamlconfig.impl.config.ServerConfig;
import com.daqem.yamlconfig.impl.config.entry.DateTimeConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.StackConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.numeric.IntegerConfigEntry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;

class ServerConfigEditTest {
    @TempDir Path directory;

    @Test void separatePermissionsAndFallback() {
        var service = new PermissionsService() {
            public boolean check(ServerPlayer player, String node, PermissionLevel fallback) {
                assertEquals(PermissionLevel.byId(2), fallback);
                return switch (node) {
                    case "yamlconfig.config.view" -> true;
                    case "yamlconfig.config.edit" -> false;
                    default -> throw new AssertionError(node);
                };
            }
            public boolean check(ServerPlayer player, String node) { throw new AssertionError(); }
            public boolean check(CommandSourceStack source, String node) { throw new AssertionError(); }
            public boolean check(CommandSourceStack source, String node, PermissionLevel fallback) { throw new AssertionError(); }
        };
        assertTrue(ConfigPermissions.VIEW.allowed(service, null));
        assertFalse(ConfigPermissions.EDIT.allowed(service, null));
    }

    // Keep unit tests independent of the mod registry bootstrap.
    private static final IConfigEntryType<IIntegerConfigEntry, Integer> TYPE = new IConfigEntryType<>() {
        public Identifier getId() { return Identifier.parse("test:integer"); }
        public IConfigEntrySerializer<IIntegerConfigEntry, Integer> getSerializer() {
            return new IntegerConfigEntry.Serializer();
        }
    };

    private static StackConfigEntry entries(int first, int second, int max) {
        var fields = new LinkedHashMap<String, IConfigEntry<?>>();
        for (String key : new String[]{"first", "second"}) {
            fields.put(key, new IntegerConfigEntry(key, key.equals("first") ? first : second, 0, max) {
                @Override @SuppressWarnings("unchecked")
                public IConfigEntryType<IConfigEntry<Integer>, Integer> getType() {
                    return (IConfigEntryType<IConfigEntry<Integer>, Integer>) (IConfigEntryType<?, ?>) TYPE;
                }
            });
        }
        return new StackConfigEntry("parent", fields);
    }

    @Test void stackWireFormatWorksInBothDirections() {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            var serializer = new StackConfigEntry.Serializer();
            var empty = new StackConfigEntry("root", new LinkedHashMap<>());
            serializer.toNetwork(buf, empty);
            assertEquals("root", serializer.fromNetwork(buf).getKey());
            serializer.toNetwork(buf, entries(4, 99, 100));
            var decoded = StackConfigEntry.Serializer.readSubmitted(buf, entries(1, 2, 5));
            assertEquals(99, decoded.get().get("second").get());
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }

    @Test void boundedDateTimeConsumesExactlyOneEntryOnTheWire() {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            var serializer = new DateTimeConfigEntry.Serializer();
            var value = LocalDateTime.of(2026, 12, 29, 8, 0);
            var entry = new DateTimeConfigEntry("start", value, value.minusDays(1), value.plusDays(1));
            entry.set(value.plusHours(1));
            serializer.toNetwork(buf, entry);
            buf.writeUtf("next");
            var decoded = serializer.fromNetwork(buf);
            assertEquals(entry.get(), decoded.get());
            assertEquals(entry.getDefaultValue(), decoded.getDefaultValue());
            assertEquals(entry.getMinDateTime(), decoded.getMinDateTime());
            assertEquals(entry.getMaxDateTime(), decoded.getMaxDateTime());
            assertEquals("next", buf.readUtf());
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }

    @Test void rejectsClientAndUnknownTargets() {
        var client = new ClientConfig("test", "example", ConfigExtension.YAML, directory, entries(1, 2, 5));
        assertFalse(ConfigPermissions.accessible(null));
        assertFalse(ConfigPermissions.accessible(client));
        assertThrows(IllegalArgumentException.class, () -> ServerConfigEdit.save(client, entries(3, 4, 5)));
    }

    @Test void validatesBeforeMutationAndRollsBackOnFailure() throws IOException {
        var target = new ServerConfig("test", "example", ConfigExtension.YAML, directory, entries(1, 2, 5));
        assertFalse(ServerboundSaveConfigPacket.matches(target, ConfigType.COMMON, ConfigExtension.YAML));
        assertFalse(ServerboundSaveConfigPacket.matches(target, ConfigType.SERVER, ConfigExtension.TOML));
        var file = directory.resolve("example.yaml");
        var first = target.getEntries().get("first");
        assertThrows(ConfigEntryValidationException.class, () -> ServerConfigEdit.save(target, entries(4, 99, 100)));
        var extra = entries(3, 4, 5);
        extra.get().put("extra", extra.get().get("second"));
        assertThrows(IllegalArgumentException.class, () -> ServerConfigEdit.save(target, extra));
        assertEquals(1, first.get());
        assertFalse(Files.exists(file));

        Files.writeString(file, "bad: [");
        assertThrows(YamlDocumentException.class, () -> ServerConfigEdit.save(target, entries(4, 3, 5)));
        assertEquals(1, first.get());
        assertEquals("bad: [", Files.readString(file));

        Files.writeString(file, "first: 1 # inline\nother: '001'\nsecond: 2\n");
        ServerConfigEdit.save(target, entries(4, 3, 5));
        assertEquals(4, first.get());
        assertEquals("first: 4 # inline\nother: '001'\nsecond: 3\n", Files.readString(file));
    }
}
