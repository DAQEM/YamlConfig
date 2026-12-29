package com.daqem.yamlconfig.impl.config;

import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.ConfigExtension;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.IStackConfigEntry;
import com.daqem.yamlconfig.api.config.entry.map.IMapConfigEntry;
import com.daqem.yamlconfig.api.config.entry.type.IConfigEntryType;
import com.daqem.yamlconfig.api.config.serializer.IConfigSerializer;
import com.daqem.yamlconfig.api.node.IConfigNode;
import com.daqem.yamlconfig.api.node.IMapNode;
import com.daqem.yamlconfig.api.yaml.ConfigFiles;
import com.daqem.yamlconfig.api.yaml.YamlDocument;
import com.daqem.yamlconfig.impl.config.entry.type.ConfigEntryTypes;
import com.daqem.yamlconfig.impl.node.ConfigMapNode;
import com.mojang.datafixers.util.Function5;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public abstract class BaseConfig implements IConfig {

    private final String modId;
    private final String name;
    private final ConfigExtension extension;
    private final ConfigType type;
    private final Path path;
    private final IStackConfigEntry context;
    private boolean isSynced = false;
    private boolean watched = true;
    private ConfigFileTracker fileTracker;

    public BaseConfig(String modId, String name, ConfigExtension extension, ConfigType type, Path path, IStackConfigEntry context) {
        this.modId = modId;
        this.name = name;
        this.extension = extension;
        this.type = type;
        this.path = path;
        this.context = context;
    }

    @Override
    public void load() {
        Path file = file();

        if (Files.notExists(file)) {
            YamlConfig.LOGGER.info("Config file not found, creating default: {}{}", name, extension.getExtension());
            save(); // Save defaults to create the file
            return;
        }

        try {
            deserializeFromNode(readRoot(file), context);

            setSynced(false);
            YamlConfig.LOGGER.info("Loaded config file: {}{}", name, extension.getExtension());
        } catch (Exception e) {
            YamlConfig.LOGGER.error("Failed to load config file: {}{}", name, extension.getExtension(), e);
        } finally {
            fileTracker().remember();
        }
    }

    /**
     * Re-read an existing file into the live values. A file that fails to parse leaves every value unchanged.
     * Keys missing from the file keep their current value. Unlike {@link #load()}, a missing file is not recreated.
     *
     * @return true if the file was read and applied
     */
    @Override
    public boolean reload() {
        Path file = file();
        if (!Files.isRegularFile(file)) return false;
        try {
            IMapNode root = readRoot(file);
            deserializeFromNode(root, context);
            YamlConfig.LOGGER.info("Reloaded changed config file: {}", file);
            return true;
        } catch (Exception e) {
            YamlConfig.LOGGER.warn("Kept current values because the changed config file could not be read: {}", file, e);
            return false;
        } finally {
            fileTracker().remember();
        }
    }

    private IMapNode readRoot(Path file) throws Exception {
        if (extension == ConfigExtension.YAML) {
            return YamlDocument.read(file).mapping();
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            return extension.createFormat().read(reader);
        }
    }

    private Path file() {
        return path.resolve(name + extension.getExtension());
    }

    /** Tracks the content this config last read or wrote, to detect external edits. */
    public synchronized ConfigFileTracker fileTracker() {
        if (fileTracker == null) fileTracker = new ConfigFileTracker(file());
        return fileTracker;
    }

    @Override
    public boolean isWatched() {
        return watched;
    }

    public void setWatched(boolean watched) {
        this.watched = watched;
    }

    private void deserializeFromNode(IMapNode parent, IStackConfigEntry stack) {
        for (Map.Entry<String, IConfigEntry<?>> entrySet : stack.get().entrySet()) {
            String key = entrySet.getKey();
            IConfigEntry<?> entry = entrySet.getValue();

            // If key is missing in file, we skip (keeping default value)
            if (!parent.containsKey(key)) continue;

            if (entry instanceof IStackConfigEntry childStack) {
                IConfigNode node = parent.get(key);
                if (node instanceof IMapNode mapNode) {
                    deserializeFromNode(mapNode, childStack);
                }
            } else {
                deserializeEntry(entry, parent);
            }
        }
    }

    private <T> void deserializeEntry(IConfigEntry<T> entry, IMapNode parent) {
        entry.getType().getSerializer().fromNode(entry, parent);
    }

    @Override
    public void save() {
        try {
            saveChecked();
        } catch (Exception e) {
            YamlConfig.LOGGER.error("Failed to save config file: {}{}", name, extension.getExtension(), e);
        }
    }

    /** As save(), but report failure to callers that need to roll back an edit. */
    public void saveChecked() throws IOException {
        Path file = file();
        ConfigMapNode values = new ConfigMapNode();
        serializeToNode(values, context);
        if (extension == ConfigExtension.YAML && !Files.notExists(file)) {
            // Re-read before writing. A broken file must survive ConfigBuilder's load/save cycle.
            YamlDocument document = YamlDocument.read(file);
            replaceMapEntries(document.mapping(), values, context);
            document.merge(values);
            document.save(file);
        } else {
            StringWriter writer = new StringWriter();
            extension.createFormat().write(writer, values);
            ConfigFiles.writeAtomic(file, writer.toString());
        }
        fileTracker().remember();
        YamlConfig.LOGGER.info("Saved config file: {}", file);
    }

    // Keys inside a typed map belong to its value. Deleting one must not resurrect it as an unknown field.
    private void replaceMapEntries(IMapNode old, IMapNode values, IStackConfigEntry stack) {
        for (IConfigEntry<?> entry : stack.get().values()) {
            String key = entry.getKey();
            if (entry instanceof IStackConfigEntry child && old.get(key) instanceof IMapNode before
                    && values.get(key) instanceof IMapNode after) {
                replaceMapEntries(before, after, child);
            } else if (entry instanceof IMapConfigEntry<?> && values.containsKey(key)) {
                YamlDocument.replace(old, key, values.get(key));
                values.remove(key);
            }
        }
    }

    private void serializeToNode(IMapNode parent, IStackConfigEntry stack) {
        for (IConfigEntry<?> entry : stack.get().values()) {
            if (entry instanceof IStackConfigEntry childStack) {
                ConfigMapNode childNode = new ConfigMapNode();
                // Transfer comments from the stack entry to the map node
                childNode.setComments(childStack.getComments().getComments());
                serializeToNode(childNode, childStack);
                parent.put(childStack.getKey(), childNode);
            } else {
                // Use helper to handle wildcard capture
                serializeEntry(entry, parent);
            }
        }
    }

    private <T> void serializeEntry(IConfigEntry<T> entry, IMapNode parent) {
        entry.getType().getSerializer().toNode(entry, parent);
    }

    @Override
    public void sync(Map<String, ?> data) {
        if (data == null) return;
        for (Map.Entry<String, IConfigEntry<?>> entry : this.getSyncEntries().entrySet()) {
            if (data.containsKey(entry.getKey())) {
                setEntryValue(entry.getValue(), data.get(entry.getKey()));
            }
        }
        setSynced(true);
    }

    @SuppressWarnings("unchecked")
    private <T> void setEntryValue(IConfigEntry<T> entry, Object value) {
        try {
            entry.set((T) value);
        } catch (ClassCastException e) {
            YamlConfig.LOGGER.error("Failed to sync config entry: {}", entry.getKey(), e);
        }
    }

    @Override
    public String getModId() {
        return modId;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public ConfigExtension getExtension() {
        return extension;
    }

    @Override
    public ConfigType getType() {
        return type;
    }

    @Override
    public Path getPath() {
        return path;
    }

    @Override
    public IStackConfigEntry getContext() {
        return context;
    }

    @Override
    public Map<String, IConfigEntry<?>> getEntries() {
        return context.getEntries();
    }

    @Override
    public Map<String, IConfigEntry<?>> getSyncEntries() {
        return context.getEntries().entrySet().stream()
                .filter(entry -> entry.getValue().shouldBeSynced())
                .collect(HashMap::new, (map, entry) -> map.put(entry.getKey(), entry.getValue()), Map::putAll);
    }

    @Override
    public boolean isSynced() {
        return isSynced;
    }

    @Override
    public void setSynced(boolean synced) {
        isSynced = synced;
    }

    @Override
    public Component getDisplayName() {
        return YamlConfig.translatable(modId + "." + name);
    }

    @Override
    public Component getModName() {
        return YamlConfig.translatable(modId);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, BaseConfig> STREAM_CODEC = StreamCodec.of(
            (buf, config) -> {
                buf.writeEnum(config.getType());

                buf.writeUtf(config.getModId());
                buf.writeUtf(config.getName());
                buf.writeEnum(config.getExtension());
                buf.writeUtf(config.getPath().toString());
            },
            buf -> {
                ConfigType type = buf.readEnum(ConfigType.class);

                String modId = buf.readUtf();
                String name = buf.readUtf();
                ConfigExtension extension = buf.readEnum(ConfigExtension.class);
                Path path = Path.of(buf.readUtf());

                return switch (type) {
                    case CLIENT -> new ClientConfig(modId, name, extension, path, null);
                    case COMMON -> new CommonConfig(modId, name, extension, path, null);
                    case SERVER -> new ServerConfig(modId, name, extension, path, null);
                };
            }
    );

    @Override
    public void updateEntries(Map<String, IConfigEntry<?>> entries) {
        var existingEntries = context.getEntries();
        for (Map.Entry<String, IConfigEntry<?>> entry : entries.entrySet()) {
            if (existingEntries.containsKey(entry.getKey())) {
                IConfigEntry<?> existingEntry = existingEntries.get(entry.getKey());
                if (existingEntry.getType().equals(entry.getValue().getType())) {
                    //noinspection unchecked
                    ((IConfigEntry<Object>) existingEntry).set(entry.getValue().get());
                }
            }
        }
    }

    public static class BaseConfigSerializer<T extends IConfig> implements IConfigSerializer<T> {

        private final Function5<String, String, ConfigExtension, Path, IStackConfigEntry, T> configConstructor;

        public BaseConfigSerializer(Function5<String, String, ConfigExtension, Path, IStackConfigEntry, T> configConstructor) {
            this.configConstructor = configConstructor;
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf buf, T config) {
            buf.writeUtf(config.getModId());
            buf.writeUtf(config.getName());
            buf.writeEnum(config.getExtension());
            buf.writeUtf(config.getPath().toString());

            IConfigEntryType<IStackConfigEntry, LinkedHashMap<String, IConfigEntry<?>>> type = ConfigEntryTypes.STACK;
            type.getSerializer().toNetwork(buf, config.getContext());
        }

        @Override
        public T fromNetwork(RegistryFriendlyByteBuf buf) {
            String modId = buf.readUtf();
            String name = buf.readUtf();
            ConfigExtension extension = buf.readEnum(ConfigExtension.class);
            Path path = Path.of(buf.readUtf());

            IConfigEntryType<IStackConfigEntry, LinkedHashMap<String, IConfigEntry<?>>> type = ConfigEntryTypes.STACK;
            IStackConfigEntry context = type.getSerializer().fromNetwork(buf);

            return configConstructor.apply(modId, name, extension, path, context);
        }
    }
}