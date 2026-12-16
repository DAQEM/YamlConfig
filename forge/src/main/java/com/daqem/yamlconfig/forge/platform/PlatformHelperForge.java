package com.daqem.yamlconfig.forge.platform;

import com.daqem.yamlconfig.platform.IPlatformHelper;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class PlatformHelperForge implements IPlatformHelper {

    public static final List<KeyMapping> KEYS_TO_REGISTER = new ArrayList<>();

    @Override
    public Path getConfigDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public void registerKeyBinding(KeyMapping mapping) {
        KEYS_TO_REGISTER.add(mapping);
    }
}
