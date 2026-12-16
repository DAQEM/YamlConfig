package com.daqem.yamlconfig.fabric;

import com.daqem.yamlconfig.client.YamlConfigClient;
import com.daqem.yamlconfig.client.event.KeyPressEvent;
import com.daqem.yamlconfig.client.event.PlayerLeaveEvent;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class YamlConfigClientFabric implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        YamlConfigClient.init();
        registerEvents();
    }

    private void registerEvents() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                PlayerLeaveEvent.onPlayerLeave());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (YamlConfigClient.CONFIGS_KEY.consumeClick()) {
                KeyPressEvent.onKeyPress(client, KeyBindingHelper.getBoundKeyOf(YamlConfigClient.CONFIGS_KEY).getValue(), 0, 1);
            }
        });
    }
}
