package com.daqem.yamlconfig;

import com.daqem.yamlconfig.api.yaml.YamlOps;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class YamlOpsTest {
    private static final YamlOps OPS = YamlOps.INSTANCE;

    @Test void nestedRoundTrip() {
        var codec = Codec.unboundedMap(Codec.STRING, Codec.LONG.listOf()).fieldOf("values").codec();
        var values = Map.of("a", List.of(Long.MAX_VALUE), "b", List.<Long>of());
        var node = codec.encodeStart(OPS, values).getOrThrow();
        assertEquals(values, codec.parse(OPS, node).getOrThrow());
        assertEquals(values, codec.parse(JsonOps.INSTANCE, OPS.convertTo(JsonOps.INSTANCE, node)).getOrThrow());
        assertTrue(OPS.get(node, "values").isSuccess());
        assertTrue(OPS.get(OPS.remove(node, "values"), "values").isError());
        assertTrue(OPS.get(node, "values").isSuccess());
        assertTrue(OPS.mergeToMap(node, OPS.createInt(1), OPS.empty()).isError());
        assertTrue(OPS.mergeToList(node, OPS.empty()).isError());
        assertTrue(Codec.BOOL.parse(OPS, OPS.createString("true")).isError());
        assertTrue(Codec.INT.parse(OPS, OPS.createString("001")).isError());
    }

    @Test void registryContext() {
        var provider = HolderLookup.Provider.create(Stream.empty());
        var codec = com.mojang.serialization.codecs.RecordCodecBuilder.<net.minecraft.core.HolderGetter.Provider>create(i -> RegistryOps.retrieveGetterProvider());
        assertSame(provider, codec.parse(YamlOps.withRegistries(provider), OPS.emptyMap()).getOrThrow());
        assertTrue(codec.parse(OPS, OPS.emptyMap()).isError());
    }
}
