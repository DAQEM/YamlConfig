package com.daqem.yamlconfig.test.forge;

import com.daqem.yamlconfig.test.TestMod;
import com.daqem.yamlconfig.test.TestModClient;
import com.daqem.yamlconfig.test.TestModServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(TestMod.MOD_ID)
public class TestModForge {

    public TestModForge() {
        TestMod.init();

        // A mod has a single entry point in this version
        if (FMLEnvironment.dist == Dist.CLIENT) {
            TestModClient.init();
        } else {
            TestModServer.init();
        }
    }
}
