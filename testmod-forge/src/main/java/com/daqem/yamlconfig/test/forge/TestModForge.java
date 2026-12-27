package com.daqem.yamlconfig.test.forge;

import com.daqem.knot.api.platform.Platform;
import com.daqem.yamlconfig.test.TestMod;
import com.daqem.yamlconfig.test.TestModClient;
import com.daqem.yamlconfig.test.TestModServer;
import net.minecraftforge.fml.common.Mod;

@Mod(TestMod.MOD_ID)
public class TestModForge {

    public TestModForge() {
        TestMod.init();

        Platform.INFO.executeOnPhysicalClient(() -> TestModClient::init);
        Platform.INFO.executeOnDedicatedServer(() -> TestModServer::init);
    }
}
