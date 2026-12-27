package com.daqem.yamlconfig.forge;

import com.daqem.knot.api.platform.Platform;
import com.daqem.yamlconfig.client.YamlConfigClient;
import com.daqem.yamlconfig.YamlConfig;
import net.minecraftforge.fml.common.Mod;

@Mod(YamlConfig.MOD_ID)
public class YamlConfigForge {

    public YamlConfigForge() {
        YamlConfig.init();
        Platform.INFO.executeOnPhysicalClient(() -> YamlConfigClient::init);
    }
}
