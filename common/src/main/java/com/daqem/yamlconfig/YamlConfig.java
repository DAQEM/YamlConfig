package com.daqem.yamlconfig;

import com.daqem.knot.Knot;
import com.daqem.yamlconfig.api.config.IConfigManager;
import com.daqem.yamlconfig.event.PlayerJoinEvent;
import com.daqem.yamlconfig.impl.config.ConfigManager;
import com.daqem.yamlconfig.impl.config.ConfigReloader;
import com.daqem.yamlconfig.networking.YamlConfigNetworking;
import com.daqem.yamlconfig.networking.c2s.ConfigPermissions;
import com.daqem.yamlconfig.registry.YamlConfigRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

public class YamlConfig {
    public static final String MOD_ID = "yamlconfig";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final IConfigManager CONFIG_MANAGER = new ConfigManager();

    public static void init() {
        YamlConfigRegistry.init();
        ConfigPermissions.register();
        YamlConfigNetworking.init();
        Knot.Events.Player.PLAYER_JOIN.register(PlayerJoinEvent::onPlayerJoin);
        ConfigReloader.register();
    }

    public static Identifier getId(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static MutableComponent translatable(String key) {
        return Component.translatable(MOD_ID + "." + key);
    }

    public static MutableComponent translatable(String key, Object... args) {
        return Component.translatable(MOD_ID + "." + key, args);
    }
}