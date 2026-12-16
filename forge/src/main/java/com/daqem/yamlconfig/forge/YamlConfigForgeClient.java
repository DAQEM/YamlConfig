package com.daqem.yamlconfig.forge;

import com.daqem.yamlconfig.client.YamlConfigClient;
import com.daqem.yamlconfig.client.event.KeyPressEvent;
import com.daqem.yamlconfig.client.event.PlayerLeaveEvent;
import com.daqem.yamlconfig.forge.platform.PlatformHelperForge;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

final class YamlConfigForgeClient {

    private YamlConfigForgeClient() {
    }

    static void init(IEventBus modEventBus) {
        YamlConfigClient.init();
        modEventBus.addListener(YamlConfigForgeClient::registerKeys);
        MinecraftForge.EVENT_BUS.addListener(YamlConfigForgeClient::onKeyInput);
        MinecraftForge.EVENT_BUS.addListener(YamlConfigForgeClient::onPlayerLogout);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        PlatformHelperForge.KEYS_TO_REGISTER.forEach(event::register);
    }

    private static void onKeyInput(InputEvent.Key event) {
        KeyPressEvent.onKeyPress(Minecraft.getInstance(), event.getKey(), event.getScanCode(), event.getAction());
    }

    // PlayerEvent.PlayerLoggedOutEvent is only fired on the server
    private static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        PlayerLeaveEvent.onPlayerLeave();
    }
}
