package com.daqem.yamlconfig.networking.c2s;

import com.daqem.knot.Knot;
import com.daqem.knot.permissions.PermissionsService;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.IConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;

/** Permission checks for the server config screens. */
public enum ConfigPermissions {
    VIEW("yamlconfig.config.view"),
    EDIT("yamlconfig.config.edit");

    private final String node;

    ConfigPermissions(String node) {
        this.node = node;
    }

    public static void register() {
        // NeoForge gathers the required nodes before the server starts.
        for (var permission : values()) {
            Knot.PERMISSIONS.require(permission.node, PermissionLevel.GAMEMASTERS);
        }
    }

    boolean allowed(ServerPlayer player) {
        return allowed(Knot.PERMISSIONS, player);
    }

    boolean allowed(PermissionsService permissions, ServerPlayer player) {
        return permissions.check(player, node, PermissionLevel.GAMEMASTERS);
    }

    static boolean accessible(IConfig config) {
        return config != null && (config.getType() == ConfigType.SERVER || config.getType() == ConfigType.COMMON);
    }
}
