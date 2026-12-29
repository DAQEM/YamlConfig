package com.daqem.yamlconfig.impl.config;

import com.daqem.knot.Knot;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.event.ConfigEvent;
import com.daqem.yamlconfig.networking.s2c.ClientboundSyncConfigPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import java.util.concurrent.TimeUnit;

/** Reloads registered config files that were edited outside the game, on the thread that owns them. */
public final class ConfigReloader {
    /** How long a file must stay unchanged before it is read, so editors can finish writing. */
    static final long QUIET_NANOS = TimeUnit.MILLISECONDS.toNanos(500);
    private static final int POLL_TICKS = 20;
    private static int serverTicks;
    private static int clientTicks;

    private ConfigReloader() {}

    public static void register() {
        Knot.Events.Server.Tick.SERVER_LEVEL_POST.register(level -> {
            if (level.dimension() == Level.OVERWORLD && ++serverTicks % POLL_TICKS == 0) {
                pollServer(level.getServer());
            }
        });
    }

    static void pollServer(MinecraftServer server) {
        long now = System.nanoTime();
        for (IConfig config : YamlConfig.CONFIG_MANAGER.getAllServerAndCommonConfigs()) {
            if (!reloadIfChanged(config, now)) continue;
            ConfigEvent.fireReload(config);
            ConfigEvent.fireUpdate(config, server.overworld());
            if (config.getType() == ConfigType.COMMON) {
                server.getPlayerList().getPlayers().forEach(player ->
                        Knot.NETWORKING.sendToPlayerIfSupported(player, new ClientboundSyncConfigPacket(config)));
            }
        }
    }

    /**
     * Call from the client tick. Client configs are always owned by the client. Common configs are
     * owned by the client only without a local server and when no server synced them.
     */
    public static void pollClient(boolean localServerRunning) {
        if (++clientTicks % POLL_TICKS != 0) return;
        long now = System.nanoTime();
        for (IConfig config : YamlConfig.CONFIG_MANAGER.getAllConfigs()) {
            boolean owned = config.getType() == ConfigType.CLIENT
                    || (config.getType() == ConfigType.COMMON && !localServerRunning && !config.isSynced());
            if (owned && reloadIfChanged(config, now)) ConfigEvent.fireReload(config);
        }
    }

    static boolean reloadIfChanged(IConfig config, long now) {
        return config instanceof BaseConfig base && base.isWatched() && base.fileTracker().changed(now, QUIET_NANOS)
                && base.reload();
    }
}
