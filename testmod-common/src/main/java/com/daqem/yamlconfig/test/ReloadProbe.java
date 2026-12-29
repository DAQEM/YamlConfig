package com.daqem.yamlconfig.test;

import com.daqem.knot.Knot;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.IStackConfigEntry;
import com.daqem.yamlconfig.event.ConfigEvent;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;

import java.util.concurrent.atomic.AtomicInteger;

/** Test commands that observe file reloads of registered configs. */
public final class ReloadProbe {
    private static final AtomicInteger RELOADS = new AtomicInteger();

    private ReloadProbe() {}

    public static void register() {
        ConfigEvent.registerReload(config -> {
            if (config.getModId().equals(TestMod.MOD_ID)) RELOADS.incrementAndGet();
        });
        Knot.Events.Server.COMMAND_REGISTER.register((dispatcher, access, environment) ->
                dispatcher.register(Commands.literal("yamlconfig_test")
                        .then(Commands.literal("reloads").executes(ctx -> {
                            int count = RELOADS.get();
                            ctx.getSource().sendSuccess(() -> Component.literal("reloads=" + count), false);
                            return count;
                        }))
                        .then(Commands.literal("value")
                                .then(Commands.argument("config", StringArgument.word())
                                        .then(Commands.argument("path", StringArgument.word())
                                                .executes(ctx -> {
                                                    String name = StringArgument.getString(ctx, "config");
                                                    String path = StringArgument.getString(ctx, "path");
                                                    Object value = value(YamlConfig.CONFIG_MANAGER.getConfig(TestMod.MOD_ID, name), path);
                                                    ctx.getSource().sendSuccess(() -> Component.literal("value=" + value), false);
                                                    return value == null ? 0 : 1;
                                                }))))));
    }

    private static Object value(IConfig config, String path) {
        if (config == null) return null;
        IConfigEntry<?> entry = config.getContext();
        for (String key : path.split("\\.")) {
            if (!(entry instanceof IStackConfigEntry stack)) return null;
            entry = stack.get().get(key);
        }
        return entry == null ? null : entry.get();
    }
}
