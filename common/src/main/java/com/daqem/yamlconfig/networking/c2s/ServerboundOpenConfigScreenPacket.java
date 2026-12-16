package com.daqem.yamlconfig.networking.c2s;

import com.daqem.knot.api.codec.StreamCodec;
import com.daqem.knot.networking.CustomPacketPayload;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.networking.YamlConfigNetworking;
import com.daqem.yamlconfig.networking.s2c.ClientboundOpenConfigScreenPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

public class ServerboundOpenConfigScreenPacket implements CustomPacketPayload {

    private final String modId;
    private final String configName;

    public final IConfig config;

    public static final StreamCodec<FriendlyByteBuf, ServerboundOpenConfigScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeUtf(packet.modId);
                buf.writeUtf(packet.configName);
            },
            buf -> new ServerboundOpenConfigScreenPacket(YamlConfig.CONFIG_MANAGER.getConfig(buf.readUtf(), buf.readUtf()))
    );

    public ServerboundOpenConfigScreenPacket(String modId, String configName) {
        this.modId = modId;
        this.configName = configName;
        this.config = null;
    }

    public ServerboundOpenConfigScreenPacket(IConfig config) {
        this.modId = config.getModId();
        this.configName = config.getName();
        this.config = config;
    }

    @Override
    public @NotNull Type<? extends @NotNull CustomPacketPayload> type() {
        return YamlConfigNetworking.SERVERBOUND_OPEN_CONFIG_SCREEN_PACKET;
    }

    public void handleServerSide(ServerPlayer serverPlayer) {

        if (serverPlayer.hasPermissions(2)) {
            YamlConfigNetworking.sendToPlayer(
                    serverPlayer,
                    new ClientboundOpenConfigScreenPacket(this.config)
            );
        }
    }
}
