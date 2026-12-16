package com.daqem.yamlconfig.impl.config;

import com.daqem.yamlconfig.impl.config.entry.EnumConfigEntry;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnumNetworkTest {
    private enum Mode { FIRST, SECOND }
    private enum Undeclared { OTHER }

    @Test
    void declaredEnumRoundTrips() {
        var entry = new EnumConfigEntry<>("mode", Mode.FIRST, Mode.class);
        var codec = new EnumConfigEntry.Serializer<Mode>();
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            codec.valueToNetwork(buf, entry, Mode.SECOND);
            assertEquals(Mode.SECOND, codec.valueFromNetwork(buf));
            codec.toNetwork(buf, entry);
            assertEquals(Mode.FIRST, codec.fromNetwork(buf).get());
        } finally {
            buf.release();
        }
    }

    @Test
    void rejectsUndeclaredTypesInValuesAndEntries() {
        var codec = new EnumConfigEntry.Serializer<Undeclared>();
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeUtf(Undeclared.class.getName());
            buf.writeEnum(Undeclared.OTHER);
            assertThrows(IllegalArgumentException.class, () -> codec.valueFromNetwork(buf));
            buf.clear();
            buf.writeUtf("mode");
            buf.writeUtf(Undeclared.class.getName());
            buf.writeUtf("OTHER");
            buf.writeUtf("OTHER");
            assertThrows(IllegalArgumentException.class, () -> codec.fromNetwork(buf));
        } finally {
            buf.release();
        }
    }
}
