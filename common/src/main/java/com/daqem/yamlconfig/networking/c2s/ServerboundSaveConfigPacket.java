package com.daqem.yamlconfig.networking.c2s;

import com.daqem.knot.api.codec.StreamCodec;
import com.daqem.knot.networking.CustomPacketPayload;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.config.serializer.IConfigSerializer;
import com.daqem.yamlconfig.event.ConfigEvent;
import com.daqem.yamlconfig.networking.YamlConfigNetworking;
import com.daqem.yamlconfig.networking.s2c.ClientboundSyncConfigPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

public class ServerboundSaveConfigPacket implements CustomPacketPayload {

    private final IConfig config;

    @SuppressWarnings("unchecked")
    public static final StreamCodec<FriendlyByteBuf, ServerboundSaveConfigPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeEnum(packet.config.getType());
                ((IConfigSerializer<IConfig>) packet.config.getType().getSerializer()).toNetwork(buf, packet.config);
            },
            buf -> {
                ConfigType type = buf.readEnum(ConfigType.class);
                IConfig config = type.getSerializer().fromNetwork(buf);
                return new ServerboundSaveConfigPacket(config);
            }
    );

    public ServerboundSaveConfigPacket(IConfig config) {
        this.config = config;
    }

    @Override
    public @NotNull Type<? extends @NotNull CustomPacketPayload> type() {
        return YamlConfigNetworking.SERVERBOUND_SAVE_CONFIG_PACKET;
    }

    public void handleServerSide(ServerPlayer serverPlayer) {
        if (serverPlayer.hasPermissions(2)) {
            IConfig existingConfig = YamlConfig.CONFIG_MANAGER.getConfig(config.getModId(), config.getName());
            existingConfig.updateEntries(config.getEntries());
            existingConfig.save();
            ConfigEvent.fireUpdate(this.config, serverPlayer.level());

            if (existingConfig.getType() == ConfigType.COMMON) {
                //Sync the config to the players on the server
                Objects.requireNonNull(serverPlayer.level().getServer()).getPlayerList().getPlayers().forEach(player ->
                        YamlConfigNetworking.sendToPlayer(player, new ClientboundSyncConfigPacket(existingConfig)));
            }
        }
    }
}
