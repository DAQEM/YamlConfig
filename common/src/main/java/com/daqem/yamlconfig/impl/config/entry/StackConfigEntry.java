package com.daqem.yamlconfig.impl.config.entry;

import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.IStackConfigEntry;
import com.daqem.yamlconfig.api.config.entry.serializer.IConfigEntrySerializer;
import com.daqem.yamlconfig.api.config.entry.type.IConfigEntryType;
import com.daqem.yamlconfig.api.node.IMapNode;
import com.daqem.yamlconfig.impl.config.entry.type.ConfigEntryTypes;
import com.daqem.yamlconfig.registry.YamlConfigRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.*;

public class StackConfigEntry extends BaseConfigEntry<LinkedHashMap<String, IConfigEntry<?>>> implements IStackConfigEntry {

    public StackConfigEntry(String key, LinkedHashMap<String, IConfigEntry<?>> defaultValue) {
        super(key, defaultValue);
    }

    @Override
    public void validate(LinkedHashMap<String, IConfigEntry<?>> value) {
    }

    @Override
    public IConfigEntryType<IConfigEntry<LinkedHashMap<String, IConfigEntry<?>>>, LinkedHashMap<String, IConfigEntry<?>>> getType() {
        //noinspection unchecked
        return (IConfigEntryType<IConfigEntry<LinkedHashMap<String, IConfigEntry<?>>>, LinkedHashMap<String, IConfigEntry<?>>>) (IConfigEntryType<?, ?>) ConfigEntryTypes.STACK;
    }

    public static class Serializer implements IConfigEntrySerializer<IStackConfigEntry, LinkedHashMap<String, IConfigEntry<?>>> {

        @Override
        public void toNode(IStackConfigEntry configEntry, IMapNode parentMap) {
            // Handled recursively by BaseConfig
        }

        @Override
        public void fromNode(IStackConfigEntry configEntry, IMapNode parentMap) {
            // Handled recursively by BaseConfig
        }

        @Override
        public void valueToNetwork(RegistryFriendlyByteBuf buf, IStackConfigEntry configEntry, LinkedHashMap<String, IConfigEntry<?>> value) {
        }

        @Override
        public LinkedHashMap<String, IConfigEntry<?>> valueFromNetwork(RegistryFriendlyByteBuf buf) {
            return null;
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf buf, IStackConfigEntry configEntry) {
            buf.writeUtf(configEntry.getKey());
            buf.writeInt(configEntry.getDefaultValue().size());
            for (Map.Entry<String, IConfigEntry<?>> entry : configEntry.getDefaultValue().entrySet()) {
                buf.writeUtf(entry.getKey());
                buf.writeIdentifier(entry.getValue().getType().getId());
                //noinspection unchecked
                ((IConfigEntry<Object>) entry.getValue()).getType().getSerializer()
                        .toNetwork(buf, (IConfigEntry<Object>) entry.getValue());
            }
            buf.writeInt(configEntry.get().size());
            for (Map.Entry<String, IConfigEntry<?>> entry : configEntry.get().entrySet()) {
                buf.writeUtf(entry.getKey());
                buf.writeIdentifier(entry.getValue().getType().getId());
                //noinspection unchecked
                ((IConfigEntry<Object>) entry.getValue()).getType().getSerializer()
                        .toNetwork(buf, (IConfigEntry<Object>) entry.getValue());
            }
            configEntry.getComments().toNetwork(buf);
        }

        // A server save carries the legacy full entry format. Resolve its types and enum classes
        // from the registered tree and leave validation to the server's own entries.
        static final ScopedValue<IConfigEntry<?>> SUBMITTED = ScopedValue.newInstance();

        public static IStackConfigEntry readSubmitted(RegistryFriendlyByteBuf buf, IStackConfigEntry schema) {
            return ScopedValue.where(SUBMITTED, schema).call(() -> new Serializer().fromNetwork(buf));
        }

        @Override
        public IStackConfigEntry fromNetwork(RegistryFriendlyByteBuf buf) {
            String key = buf.readUtf();
            IStackConfigEntry schema = SUBMITTED.isBound() ? (IStackConfigEntry) SUBMITTED.get() : null;
            var defaults = readEntries(buf, schema == null ? null : schema.getDefaultValue());
            var values = readEntries(buf, schema == null ? null : schema.get());
            StackConfigEntry configEntry = new StackConfigEntry(key, defaults);
            configEntry.set(values);
            configEntry.getComments().fromNetwork(buf);
            return configEntry;
        }

        private LinkedHashMap<String, IConfigEntry<?>> readEntries(RegistryFriendlyByteBuf buf,
                                                                   Map<String, IConfigEntry<?>> schema) {
            int size = buf.readInt();
            if (size < 0 || (schema != null && size != schema.size())) {
                throw new IllegalArgumentException("Invalid entry count");
            }
            var entries = new LinkedHashMap<String, IConfigEntry<?>>();
            for (int i = 0; i < size; i++) {
                String key = buf.readUtf();
                var id = buf.readIdentifier();
                IConfigEntry<?> decoded;
                if (schema == null) {
                    var type = YamlConfigRegistry.CONFIG_ENTRY.get(id).orElseThrow().value();
                    decoded = type.getSerializer().fromNetwork(buf);
                } else {
                    var expected = schema.get(key);
                    if (expected == null || !expected.getType().getId().equals(id)) {
                        throw new IllegalArgumentException("Unexpected entry " + key);
                    }
                    decoded = ScopedValue.where(SUBMITTED, expected)
                            .call(() -> expected.getType().getSerializer().fromNetwork(buf));
                }
                if (entries.put(key, decoded) != null) throw new IllegalArgumentException("Duplicate entry " + key);
            }
            return entries;
        }
    }
}
