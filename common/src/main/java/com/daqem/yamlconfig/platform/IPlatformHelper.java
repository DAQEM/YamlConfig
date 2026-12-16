package com.daqem.yamlconfig.platform;

import net.minecraft.client.KeyMapping;

import java.nio.file.Path;

public interface IPlatformHelper {

    Path getConfigDirectory();

    void registerKeyBinding(KeyMapping mapping);
}
