package com.daqem.yamlconfig.impl.config;

import com.daqem.yamlconfig.api.config.ConfigExtension;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.networking.s2c.ClientboundOpenConfigScreenPacket;
import com.daqem.yamlconfig.networking.s2c.ClientboundOpenConfigsScreenPacket;
import com.daqem.yamlconfig.networking.s2c.ClientboundSyncConfigPacket;
import com.daqem.yamlconfig.registry.YamlConfigRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Sends and saves a config with one entry of every built-in type.
 */
class ConfigRoundTripTest {

    private static final int ENTRY_COUNT = 18;

    @TempDir
    Path directory;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        YamlConfigRegistry.init();
    }

    @Test
    void syncPacketAppliesEveryEntry() {
        IConfig config = createConfig(ConfigExtension.YAML);
        Map<String, Object> defaults = values(config);
        changeValues(config);
        Map<String, Object> changed = values(config);

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ClientboundSyncConfigPacket.STREAM_CODEC.encode(buf, new ClientboundSyncConfigPacket(config));
        resetValues(config);
        assertEquals(defaults, values(config));

        ClientboundSyncConfigPacket decoded = ClientboundSyncConfigPacket.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        decoded.config.sync(decoded.data);

        assertEquals(changed, values(config));
        assertTrue(config.isSynced());
    }

    @Test
    void openConfigScreenPacketKeepsValuesAndDefaults() {
        IConfig config = createConfig(ConfigExtension.YAML);
        Map<String, Object> defaults = values(config);
        changeValues(config);

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ClientboundOpenConfigScreenPacket.STREAM_CODEC.encode(buf, new ClientboundOpenConfigScreenPacket(config));
        IConfig decoded = ClientboundOpenConfigScreenPacket.STREAM_CODEC.decode(buf).config;

        assertEquals(0, buf.readableBytes());
        assertEquals(config.getName(), decoded.getName());
        assertEquals(ConfigType.COMMON, decoded.getType());
        assertEquals(values(config), values(decoded));
        resetValues(decoded);
        assertEquals(defaults, values(decoded));
    }

    @Test
    void openConfigsScreenPacketKeepsConfigs() {
        IConfig config = createConfig(ConfigExtension.TOML);

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ClientboundOpenConfigsScreenPacket.STREAM_CODEC.encode(buf, new ClientboundOpenConfigsScreenPacket(new HashMap<>(Map.of("test", List.of(config)))));
        Map<String, List<IConfig>> decoded = ClientboundOpenConfigsScreenPacket.STREAM_CODEC.decode(buf).configs;

        assertEquals(0, buf.readableBytes());
        assertEquals("test", decoded.get("test").get(0).getModId());
        assertEquals(config.getName(), decoded.get("test").get(0).getName());
        assertEquals(ConfigExtension.TOML, decoded.get("test").get(0).getExtension());
    }

    @ParameterizedTest
    @EnumSource(ConfigExtension.class)
    void fileKeepsEveryEntry(ConfigExtension extension) {
        IConfig config = createConfig(extension);
        changeValues(config);
        Map<String, Object> changed = values(config);
        config.save();

        IConfig loaded = createConfig(extension);
        assertEquals(changed, values(loaded));
    }

    private IConfig createConfig(ConfigExtension extension) {
        ConfigBuilder builder = new ConfigBuilder("test", "round-trip", extension, ConfigType.COMMON, directory);
        builder.defineBoolean("boolean", true);
        builder.defineDateTime("date_time", LocalDateTime.of(2024, 2, 29, 12, 30, 15));
        builder.defineEnum("enum", Difficulty.HARD, Difficulty.class);
        builder.push("strings");
        builder.defineString("string", "one", 0, 10, "^[a-z]+$");
        builder.defineStringList("list", List.of("one", "two"));
        builder.defineStringMap("map", Map.of("one", "1", "two", "2"));
        builder.pop();
        builder.push("numbers");
        builder.defineInteger("integer", 1, 0, 10);
        builder.defineLong("long", 1L, 0L, Long.MAX_VALUE);
        builder.defineFloat("float", 0.5F, 0.0F, 1.0F);
        builder.defineDouble("double", 0.5D, 0.0D, 1.0D);
        builder.defineIntegerList("integer_list", List.of(1, 2));
        builder.defineFloatList("float_list", List.of(0.5F, 1.5F));
        builder.defineDoubleList("double_list", List.of(0.5D, 1.5D));
        builder.defineIntegerMap("integer_map", Map.of("one", 1));
        builder.defineFloatMap("float_map", Map.of("half", 0.5F));
        builder.defineDoubleMap("double_map", Map.of("half", 0.5D));
        builder.pop();
        builder.push("minecraft");
        builder.defineIdentifier("identifier", new ResourceLocation("minecraft", "dirt"));
        builder.defineRegistry("registry", Items.DIAMOND_SWORD, BuiltInRegistries.ITEM);
        builder.pop();
        return builder.build();
    }

    private static void changeValues(IConfig config) {
        Map<String, Object> defaults = values(config);
        assertEquals(ENTRY_COUNT, defaults.size());
        set(config, "boolean", false);
        set(config, "date_time", LocalDateTime.of(2025, 6, 1, 23, 59, 59));
        set(config, "enum", Difficulty.PEACEFUL);
        set(config, "strings.string", "changed");
        set(config, "strings.list", List.of("three"));
        set(config, "strings.map", Map.of("three", "3"));
        set(config, "numbers.integer", 7);
        set(config, "numbers.long", 5_000_000_000L);
        set(config, "numbers.float", 0.25F);
        set(config, "numbers.double", 0.1D);
        set(config, "numbers.integer_list", List.of(3, 4, 5));
        set(config, "numbers.float_list", List.of(0.25F));
        set(config, "numbers.double_list", List.of(0.1D));
        set(config, "numbers.integer_map", Map.of("two", 2));
        set(config, "numbers.float_map", Map.of("quarter", 0.25F));
        set(config, "numbers.double_map", Map.of("tenth", 0.1D));
        set(config, "minecraft.identifier", new ResourceLocation("test", "changed"));
        set(config, "minecraft.registry", Items.APPLE);
        values(config).forEach((key, value) -> assertNotEquals(defaults.get(key), value, key));
    }

    private static void resetValues(IConfig config) {
        config.getEntries().forEach((key, entry) -> set(config, key, entry.getDefaultValue()));
    }

    @SuppressWarnings("unchecked")
    private static void set(IConfig config, String key, Object value) {
        ((IConfigEntry<Object>) config.getEntries().get(key)).set(value);
    }

    private static Map<String, Object> values(IConfig config) {
        Map<String, Object> values = new HashMap<>();
        config.getEntries().forEach((key, entry) -> values.put(key, entry.get()));
        return values;
    }
}
