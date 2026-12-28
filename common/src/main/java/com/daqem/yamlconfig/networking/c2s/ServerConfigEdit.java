package com.daqem.yamlconfig.networking.c2s;

import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.IEnumConfigEntry;
import com.daqem.yamlconfig.api.config.entry.IStackConfigEntry;
import com.daqem.yamlconfig.api.config.entry.minecraft.IRegistryConfigEntry;
import com.daqem.yamlconfig.impl.config.BaseConfig;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Stage the complete edit against the registered schema before touching live values. */
final class ServerConfigEdit {
    private record Change<T>(IConfigEntry<T> entry, T before, T after) {
        void apply() { entry.set(after); }
        void rollback() { entry.set(before); }
    }

    private final List<Change<?>> changes = new ArrayList<>();

    static void save(IConfig target, IStackConfigEntry submitted) throws IOException {
        if (!ConfigPermissions.accessible(target)) throw new IllegalArgumentException("Invalid config");
        ServerConfigEdit edit = new ServerConfigEdit();
        edit.stage(target.getContext(), submitted);
        try {
            edit.changes.forEach(Change::apply);
            if (target instanceof BaseConfig base) base.saveChecked();
            else target.save();
        } catch (RuntimeException | IOException e) {
            edit.changes.reversed().forEach(Change::rollback);
            throw e;
        }
    }

    private void stage(IStackConfigEntry schema, IStackConfigEntry submitted) {
        if (!schema.getKey().equals(submitted.getKey()) || !schema.get().keySet().equals(submitted.get().keySet())) {
            throw new IllegalArgumentException("Mismatched config fields");
        }
        schema.get().forEach((key, entry) -> {
            IConfigEntry<?> candidate = submitted.get().get(key);
            if (!key.equals(candidate.getKey()) || !entry.getType().equals(candidate.getType())) {
                throw new IllegalArgumentException("Invalid entry " + key);
            }
            if (entry instanceof IStackConfigEntry stack) {
                stage(stack, (IStackConfigEntry) candidate);
            } else {
                if (entry instanceof IRegistryConfigEntry<?> registry
                        && registry.getRegistry() != ((IRegistryConfigEntry<?>) candidate).getRegistry()) {
                    throw new IllegalArgumentException("Incorrect registry for " + key);
                }
                stageValue(entry, candidate.get());
            }
        });
    }

    @SuppressWarnings("unchecked")
    private <T> void stageValue(IConfigEntry<T> entry, Object value) {
        if (entry instanceof IEnumConfigEntry<?> e && !e.getEnumClass().isInstance(value)) {
            throw new IllegalArgumentException("Incorrect enum for " + entry.getKey());
        }
        T next = (T) Objects.requireNonNull(value);
        entry.validate(next);
        changes.add(new Change<>(entry, entry.get(), next));
    }
}
