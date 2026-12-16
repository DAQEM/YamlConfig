package com.daqem.yamlconfig.networking.s2c;

import com.daqem.knot.api.codec.ByteBufCodecs;
import com.daqem.knot.api.codec.StreamCodec;
import com.daqem.knot.networking.CustomPacketPayload;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.type.IConfigEntryType;
import com.daqem.yamlconfig.networking.YamlConfigNetworking;
import com.daqem.yamlconfig.registry.YamlConfigRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class ClientboundSyncConfigPacket implements CustomPacketPayload {

    public final IConfig config;
    public final Map<String, ?> data;

    private static final StreamCodec<FriendlyByteBuf, Object> SYNC_VALUE_CODEC = StreamCodec.of(
            (buf, obj) -> {
                if (obj instanceof IConfigEntry<?> entry) {
                    buf.writeResourceLocation(entry.getType().getId());
                    //noinspection unchecked
                    ((IConfigEntry<Object>) entry).getType().getSerializer()
                            .valueToNetwork(buf, (IConfigEntry<Object>) entry, entry.get());
                }
            },
            buf -> {
                ResourceLocation typeId = buf.readResourceLocation();
                IConfigEntryType<?, ?> type = YamlConfigRegistry.CONFIG_ENTRY.get(typeId);
                return Objects.requireNonNull(type).getSerializer().valueFromNetwork(buf);
            }
    );

    private static final StreamCodec<FriendlyByteBuf, Map<String, Object>> SYNC_DATA_CODEC =
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, SYNC_VALUE_CODEC);

    @SuppressWarnings("unchecked")
    public static final StreamCodec<FriendlyByteBuf, ClientboundSyncConfigPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            packet -> packet.config.getModId(),
            ByteBufCodecs.STRING_UTF8,
            packet -> packet.config.getName(),
            SYNC_DATA_CODEC,
            packet -> (Map<String, Object>) (Map<?, ?>) packet.config.getSyncEntries(),
            (modId, name, data) -> new ClientboundSyncConfigPacket(YamlConfig.CONFIG_MANAGER.getConfig(modId, name), data)
    );

    public ClientboundSyncConfigPacket(IConfig config) {
        this(config, null);
    }

    public ClientboundSyncConfigPacket(IConfig config, Map<String, ?> data) {
        this.config = config;
        this.data = data;
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return YamlConfigNetworking.CLIENTBOUND_SYNC_CONFIG;
    }
}
