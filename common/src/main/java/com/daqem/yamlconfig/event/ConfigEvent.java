package com.daqem.yamlconfig.event;

import com.daqem.yamlconfig.api.config.IConfig;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class ConfigEvent {

    private static final List<BiConsumer<IConfig, Level>> LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<Consumer<IConfig>> RELOAD_LISTENERS = new CopyOnWriteArrayList<>();

    /**
     * Called on the server thread after a server or common config changed, either through the
     * config screen or because its file was edited. The level is the editing player's level or the overworld.
     */
    public static void register(BiConsumer<IConfig, Level> listener) {
        LISTENERS.add(listener);
    }

    /**
     * Called after a registered config was reloaded because its file changed on disk.
     * Server and common configs run on the server thread, client configs on the client thread.
     * On a client without a local server, common configs that are not synced from a server
     * are reloaded on the client thread.
     */
    public static void registerReload(Consumer<IConfig> listener) {
        RELOAD_LISTENERS.add(listener);
    }

    public static void fireUpdate(IConfig config, Level level) {
        for (BiConsumer<IConfig, Level> listener : LISTENERS) {
            listener.accept(config, level);
        }
    }

    public static void fireReload(IConfig config) {
        for (Consumer<IConfig> listener : RELOAD_LISTENERS) {
            listener.accept(config);
        }
    }
}
