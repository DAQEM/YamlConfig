package com.daqem.yamlconfig.networking.c2s;

import com.daqem.knot.Knot;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.ConfigExtension;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.config.serializer.IConfigSerializer;
import com.daqem.yamlconfig.event.ConfigEvent;
import com.daqem.yamlconfig.impl.config.entry.StackConfigEntry;
import com.daqem.yamlconfig.networking.YamlConfigNetworking;
import com.daqem.yamlconfig.networking.s2c.ClientboundSyncConfigPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;

public class ServerboundSaveConfigPacket implements CustomPacketPayload {
    private final IConfig config;
    private final byte[] payload;

    @SuppressWarnings("unchecked")
    public static final StreamCodec<RegistryFriendlyByteBuf, ServerboundSaveConfigPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                if (packet.payload != null) {
                    buf.writeBytes(packet.payload);
                    return;
                }
                buf.writeEnum(packet.config.getType());
                ((IConfigSerializer<IConfig>) packet.config.getType().getSerializer()).toNetwork(buf, packet.config);
            },
            buf -> {
                // Keep the existing wire format. Decode the bounded custom payload only after authorization.
                byte[] bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                return new ServerboundSaveConfigPacket(bytes);
            }
    );

    public ServerboundSaveConfigPacket(IConfig config) {
        this.config = config;
        this.payload = null;
    }

    private ServerboundSaveConfigPacket(byte[] payload) {
        this.config = null;
        this.payload = payload;
    }

    @Override
    public @NotNull Type<? extends @NotNull CustomPacketPayload> type() {
        return YamlConfigNetworking.SERVERBOUND_SAVE_CONFIG_PACKET;
    }

    public void handleServerSide(ServerPlayer player) {
        if (!ConfigPermissions.EDIT.allowed(player)) return;
        IConfig target;
        try {
            if (payload == null) {
                target = YamlConfig.CONFIG_MANAGER.getConfig(config.getModId(), config.getName());
                if (!matches(target, config.getType(), config.getExtension())) return;
                ServerConfigEdit.save(target, config.getContext());
            } else {
                var buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(payload), player.registryAccess());
                try {
                    ConfigType type = buf.readEnum(ConfigType.class);
                    target = YamlConfig.CONFIG_MANAGER.getConfig(buf.readUtf(), buf.readUtf());
                    if (!matches(target, type, buf.readEnum(ConfigExtension.class))) return;
                    buf.readUtf(); // Ignore the client's filesystem path.
                    var submitted = StackConfigEntry.Serializer.readSubmitted(buf, target.getContext());
                    if (buf.isReadable()) return;
                    ServerConfigEdit.save(target, submitted);
                } finally {
                    buf.release();
                }
            }
        } catch (RuntimeException | IOException e) {
            YamlConfig.LOGGER.warn("Rejected config save by {}: {}", player.getUUID(), e.getMessage());
            return;
        }
        ConfigEvent.fireUpdate(target, player.level());
        if (target.getType() == ConfigType.COMMON) {
            player.level().getServer().getPlayerList().getPlayers().forEach(recipient ->
                    Knot.NETWORKING.sendToPlayerIfSupported(recipient, new ClientboundSyncConfigPacket(target)));
        }
    }

    static boolean matches(IConfig target, ConfigType type, ConfigExtension extension) {
        return ConfigPermissions.accessible(target) && target.getType() == type && target.getExtension() == extension;
    }
}
