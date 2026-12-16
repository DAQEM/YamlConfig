package com.daqem.yamlconfig.registry;

import com.mojang.serialization.Lifecycle;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * A registry that is never frozen, so that other mods can register to it at any time.
 * <p>
 * Minecraft only gives a regular holder its value when the registry freezes, and every lookup before that throws.
 * An intrusive holder has its value from the start.
 */
class OpenMappedRegistry<T> extends MappedRegistry<T> {

    OpenMappedRegistry(ResourceKey<? extends Registry<T>> key, Lifecycle lifecycle) {
        super(key, lifecycle, true);
    }

    @Override
    public Holder.Reference<T> registerMapping(int id, ResourceKey<T> key, T value, Lifecycle lifecycle) {
        this.createIntrusiveHolder(value);
        return super.registerMapping(id, key, value, lifecycle);
    }
}
