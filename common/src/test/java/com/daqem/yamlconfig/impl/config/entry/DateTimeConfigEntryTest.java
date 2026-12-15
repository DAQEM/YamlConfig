package com.daqem.yamlconfig.impl.config.entry;

import com.daqem.yamlconfig.api.config.entry.IDateTimeConfigEntry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DateTimeConfigEntryTest {

    private static final LocalDateTime MIN = LocalDateTime.of(1969, 7, 20, 20, 17, 40);
    private static final LocalDateTime DEFAULT = LocalDateTime.of(2024, 2, 29, 12, 30, 15);
    private static final LocalDateTime VALUE = LocalDateTime.of(2025, 6, 1, 23, 59, 59);
    private static final LocalDateTime MAX = LocalDateTime.of(2038, 1, 19, 3, 14, 8);

    static Stream<Arguments> bounds() {
        return Stream.of(
                Arguments.of(null, null),
                Arguments.of(MIN, null),
                Arguments.of(null, MAX),
                Arguments.of(MIN, MAX)
        );
    }

    @ParameterizedTest(name = "min={0}, max={1}")
    @MethodSource("bounds")
    void networkRoundTripKeepsEntryAndConsumesBuffer(LocalDateTime min, LocalDateTime max) {
        DateTimeConfigEntry entry = new DateTimeConfigEntry("date", DEFAULT, min, max);
        entry.withComments("first", "second");
        entry.set(VALUE);

        DateTimeConfigEntry.Serializer serializer = new DateTimeConfigEntry.Serializer();
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        serializer.toNetwork(buf, entry);
        IDateTimeConfigEntry decoded = serializer.fromNetwork(buf);

        assertEquals("date", decoded.getKey());
        assertEquals(DEFAULT, decoded.getDefaultValue());
        assertEquals(VALUE, decoded.get());
        assertEquals(min, decoded.getMinDateTime());
        assertEquals(max, decoded.getMaxDateTime());
        assertEquals(List.of("first", "second"), decoded.getComments().getComments(false));
        assertEquals(0, buf.readableBytes());
    }
}
