package com.daqem.yamlconfig.networking;

import com.daqem.knot.Knot;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.client.networking.ClientboundOpenConfigScreenPacketHandler;
import com.daqem.yamlconfig.client.networking.ClientboundOpenConfigsScreenPacketHandler;
import com.daqem.yamlconfig.client.networking.ClientboundSyncConfigPacketHandler;
import com.daqem.yamlconfig.networking.c2s.ServerboundOpenConfigScreenPacket;
import com.daqem.yamlconfig.networking.c2s.ServerboundOpenConfigsScreenPacket;
import com.daqem.yamlconfig.networking.c2s.ServerboundSaveConfigPacket;
import com.daqem.yamlconfig.networking.s2c.ClientboundOpenConfigScreenPacket;
import com.daqem.yamlconfig.networking.s2c.ClientboundOpenConfigsScreenPacket;
import com.daqem.yamlconfig.networking.s2c.ClientboundSyncConfigPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface YamlConfigNetworking {

    CustomPacketPayload.Type<ClientboundSyncConfigPacket> CLIENTBOUND_SYNC_CONFIG = new CustomPacketPayload.Type<>(YamlConfig.getId("clientbound_sync_config"));
    CustomPacketPayload.Type<ClientboundOpenConfigsScreenPacket> CLIENTBOUND_OPEN_CONFIGS_SCREEN_PACKET = new CustomPacketPayload.Type<>(YamlConfig.getId("clientbound_open_configs_screen_packet"));
    CustomPacketPayload.Type<ClientboundOpenConfigScreenPacket> CLIENTBOUND_OPEN_CONFIG_SCREEN_PACKET = new CustomPacketPayload.Type<>(YamlConfig.getId("clientbound_open_config_screen_packet"));

    CustomPacketPayload.Type<ServerboundOpenConfigsScreenPacket> SERVERBOUND_OPEN_CONFIGS_SCREEN_PACKET = new CustomPacketPayload.Type<>(YamlConfig.getId("serverbound_open_configs_screen_packet"));
    CustomPacketPayload.Type<ServerboundOpenConfigScreenPacket> SERVERBOUND_OPEN_CONFIG_SCREEN_PACKET = new CustomPacketPayload.Type<>(YamlConfig.getId("serverbound_open_config_screen_packet"));
    CustomPacketPayload.Type<ServerboundSaveConfigPacket> SERVERBOUND_SAVE_CONFIG_PACKET = new CustomPacketPayload.Type<>(YamlConfig.getId("serverbound_save_config_packet"));

    static void init() {
        // C2S
        Knot.NETWORKING.registerServerbound(SERVERBOUND_OPEN_CONFIGS_SCREEN_PACKET, ServerboundOpenConfigsScreenPacket.STREAM_CODEC,
                () -> (payload, context) -> payload.handleServerSide(context.player()));
        Knot.NETWORKING.registerServerbound(SERVERBOUND_OPEN_CONFIG_SCREEN_PACKET, ServerboundOpenConfigScreenPacket.STREAM_CODEC,
                () -> (payload, context) -> payload.handleServerSide(context.player()));
        Knot.NETWORKING.registerServerbound(SERVERBOUND_SAVE_CONFIG_PACKET, ServerboundSaveConfigPacket.STREAM_CODEC,
                () -> (payload, context) -> payload.handleServerSide(context.player()));

        // S2C
        Knot.NETWORKING.registerClientbound(CLIENTBOUND_SYNC_CONFIG, ClientboundSyncConfigPacket.STREAM_CODEC,
                () -> (payload, context) -> ClientboundSyncConfigPacketHandler.handleClientSide(payload));
        Knot.NETWORKING.registerClientbound(CLIENTBOUND_OPEN_CONFIGS_SCREEN_PACKET, ClientboundOpenConfigsScreenPacket.STREAM_CODEC,
                () -> (payload, context) -> ClientboundOpenConfigsScreenPacketHandler.handleClientSide(payload));
        Knot.NETWORKING.registerClientbound(CLIENTBOUND_OPEN_CONFIG_SCREEN_PACKET, ClientboundOpenConfigScreenPacket.STREAM_CODEC,
                () -> (payload, context) -> ClientboundOpenConfigScreenPacketHandler.handleClientSide(payload));
    }
}