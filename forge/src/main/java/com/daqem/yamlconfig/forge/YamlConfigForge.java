package com.daqem.yamlconfig.forge;

import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.event.PlayerJoinEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(YamlConfig.MOD_ID)
public class YamlConfigForge {

    public YamlConfigForge() {
        YamlConfig.init();
        MinecraftForge.EVENT_BUS.register(this);

        // A mod has a single entry point in this version
        if (FMLEnvironment.dist == Dist.CLIENT) {
            YamlConfigForgeClient.init(FMLJavaModLoadingContext.get().getModEventBus());
        }
    }

    @SubscribeEvent
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            PlayerJoinEvent.onPlayerJoin(serverPlayer);
        }
    }
}
