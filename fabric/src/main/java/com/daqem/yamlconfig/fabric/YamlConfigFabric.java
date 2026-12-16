package com.daqem.yamlconfig.fabric;

import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.event.PlayerJoinEvent;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public class YamlConfigFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        YamlConfig.init();

        registerEvents();
    }

    private void registerEvents() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                PlayerJoinEvent.onPlayerJoin(handler.player));
    }
}
