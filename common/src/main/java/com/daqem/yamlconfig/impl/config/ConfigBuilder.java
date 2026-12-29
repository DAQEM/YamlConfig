package com.daqem.yamlconfig.impl.config;

import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.ConfigExtension;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.config.IConfigBuilder;
import com.daqem.yamlconfig.api.config.entry.*;
import com.daqem.yamlconfig.api.config.entry.list.IStringListConfigEntry;
import com.daqem.yamlconfig.api.config.entry.list.numeric.IDoubleListConfigEntry;
import com.daqem.yamlconfig.api.config.entry.list.numeric.IFloatListConfigEntry;
import com.daqem.yamlconfig.api.config.entry.list.numeric.IIntegerListConfigEntry;
import com.daqem.yamlconfig.api.config.entry.map.IStringMapConfigEntry;
import com.daqem.yamlconfig.api.config.entry.map.numeric.IDoubleMapConfigEntry;
import com.daqem.yamlconfig.api.config.entry.map.numeric.IFloatMapConfigEntry;
import com.daqem.yamlconfig.api.config.entry.map.numeric.IIntegerMapConfigEntry;
import com.daqem.yamlconfig.api.config.entry.minecraft.IRegistryConfigEntry;
import com.daqem.yamlconfig.api.config.entry.minecraft.IIdentifierConfigEntry;
import com.daqem.yamlconfig.api.config.entry.numeric.IDoubleConfigEntry;
import com.daqem.yamlconfig.api.config.entry.numeric.IFloatConfigEntry;
import com.daqem.yamlconfig.api.config.entry.numeric.IIntegerConfigEntry;
import com.daqem.yamlconfig.api.config.entry.numeric.ILongConfigEntry;
import com.daqem.yamlconfig.api.exception.YamlConfigException;
import com.daqem.yamlconfig.impl.config.entry.*;
import com.daqem.yamlconfig.impl.config.entry.list.StringListConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.list.numeric.DoubleListConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.list.numeric.FloatListConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.list.numeric.IntegerListConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.map.StringMapConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.map.numeric.DoubleMapConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.map.numeric.FloatMapConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.map.numeric.IntegerMapConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.minecraft.RegistryConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.minecraft.IdentifierConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.numeric.DoubleConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.numeric.FloatConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.numeric.IntegerConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.numeric.LongConfigEntry;
import com.daqem.knot.api.platform.Platform;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;

public class ConfigBuilder implements IConfigBuilder {

    private final String modId;
    private final String name;
    private final ConfigExtension extension;
    private final ConfigType type;
    private final Path path;
    private boolean isBuilt = false;
    private boolean watched = true;

    private final Deque<IStackConfigEntry> contextStack = new ArrayDeque<>(Collections.singletonList(new StackConfigEntry("parent", new LinkedHashMap<>())));

    public ConfigBuilder(String modId) {
        this(modId, modId);
    }

    public ConfigBuilder(String modId, String name) {
        this(modId, name, ConfigExtension.YAML);
    }

    public ConfigBuilder(String modId, String name, ConfigExtension extension) {
        this(modId, name, extension, ConfigType.COMMON, Platform.INFO.getConfigFolder());
    }

    public ConfigBuilder(String modId, String name, ConfigType type) {
        this(modId, name, ConfigExtension.YAML, type, Platform.INFO.getConfigFolder());
    }

    public ConfigBuilder(String modId, String name, ConfigExtension extension, Path path) {
        this(modId, name, extension, ConfigType.COMMON, path);
    }

    public ConfigBuilder(String modId, String name, ConfigType type, Path path) {
        this(modId, name, ConfigExtension.YAML, type, path);
    }

    public ConfigBuilder(String modId, String name, ConfigExtension extension, ConfigType type) {
        this(modId, name, extension, type, Platform.INFO.getConfigFolder());
    }

    public ConfigBuilder(String modId, String name, ConfigExtension extension, ConfigType type, Path path) {
        this.modId = modId;
        this.name = name;
        this.extension = extension;
        this.type = type;
        this.path = path;
    }

    @Override
    public String getModId() {
        return this.modId;
    }

    @Override
    public String getName() {
        return this.name;
    }

    @Override
    public ConfigExtension getExtension() {
        return this.extension;
    }

    @Override
    public Path getPath() {
        return this.path;
    }

    @Override
    public boolean isBuilt() {
        return this.isBuilt;
    }

    @Override
    public IConfigBuilder setWatched(boolean watched) {
        if (isBuilt) throw new IllegalStateException("Config has already been built");
        this.watched = watched;
        return this;
    }

    @Override
    public IConfig build() {
        if (isBuilt) {
            throw new IllegalStateException("Config has already been built");
        }

        IConfig config = switch (this.type) {
            case CLIENT -> new ClientConfig(this.modId, this.name, this.extension, this.path, contextStack.peek());
            case COMMON -> new CommonConfig(this.modId, this.name, this.extension, this.path, contextStack.peek());
            case SERVER -> new ServerConfig(this.modId, this.name, this.extension, this.path, contextStack.peek());
        };

        if (config instanceof BaseConfig base) base.setWatched(watched);
        config.load();
        config.save();

        this.isBuilt = true;
        YamlConfig.CONFIG_MANAGER.registerConfig(config);
        return config;
    }

    @Override
    public <T extends IConfigEntry<?>> T define(T entry) {
        if (isBuilt) {
            throw new YamlConfigException("Cannot define new entries after the config has been built");
        }
        contextStack.peek().get().put(entry.getKey(), entry);
        return entry;
    }

    @Override
    public IBooleanConfigEntry defineBoolean(String key, boolean defaultValue) {
        return define(new BooleanConfigEntry(key, defaultValue));
    }

    @Override
    public IIntegerConfigEntry defineInteger(String key, int defaultValue) {
        return define(new IntegerConfigEntry(key, defaultValue));
    }

    @Override
    public IIntegerConfigEntry defineInteger(String key, int defaultValue, int minValue, int maxValue) {
        return define(new IntegerConfigEntry(key, defaultValue, minValue, maxValue));
    }

    @Override
    public ILongConfigEntry defineLong(String key, long defaultValue) {
        return define(new LongConfigEntry(key, defaultValue));
    }

    @Override
    public ILongConfigEntry defineLong(String key, long defaultValue, long minValue, long maxValue) {
        return define(new LongConfigEntry(key, defaultValue, minValue, maxValue));
    }

    @Override
    public IFloatConfigEntry defineFloat(String key, float defaultValue) {
        return define(new FloatConfigEntry(key, defaultValue));
    }

    @Override
    public IFloatConfigEntry defineFloat(String key, float defaultValue, float minValue, float maxValue) {
        return define(new FloatConfigEntry(key, defaultValue, minValue, maxValue));
    }

    @Override
    public IDoubleConfigEntry defineDouble(String key, double defaultValue) {
        return define(new DoubleConfigEntry(key, defaultValue));
    }

    @Override
    public IDoubleConfigEntry defineDouble(String key, double defaultValue, double minValue, double maxValue) {
        return define(new DoubleConfigEntry(key, defaultValue, minValue, maxValue));
    }

    @Override
    public IIntegerListConfigEntry defineIntegerList(String key, List<Integer> defaultValue) {
        return define(new IntegerListConfigEntry(key, defaultValue));
    }

    @Override
    public IIntegerListConfigEntry defineIntegerList(String key, List<Integer> defaultValue, int minLength, int maxLength) {
        return define(new IntegerListConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IIntegerListConfigEntry defineIntegerList(String key, List<Integer> defaultValue, int minLength, int maxLength, int minValue, int maxValue) {
        return define(new IntegerListConfigEntry(key, defaultValue, minLength, maxLength, minValue, maxValue));
    }

    @Override
    public IFloatListConfigEntry defineFloatList(String key, List<Float> defaultValue) {
        return define(new FloatListConfigEntry(key, defaultValue));
    }

    @Override
    public IFloatListConfigEntry defineFloatList(String key, List<Float> defaultValue, int minLength, int maxLength) {
        return define(new FloatListConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IFloatListConfigEntry defineFloatList(String key, List<Float> defaultValue, int minLength, int maxLength, float minValue, float maxValue) {
        return define(new FloatListConfigEntry(key, defaultValue, minLength, maxLength, minValue, maxValue));
    }

    @Override
    public IDoubleListConfigEntry defineDoubleList(String key, List<Double> defaultValue) {
        return define(new DoubleListConfigEntry(key, defaultValue));
    }

    @Override
    public IDoubleListConfigEntry defineDoubleList(String key, List<Double> defaultValue, int minLength, int maxLength) {
        return define(new DoubleListConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IDoubleListConfigEntry defineDoubleList(String key, List<Double> defaultValue, int minLength, int maxLength, double minValue, double maxValue) {
        return define(new DoubleListConfigEntry(key, defaultValue, minLength, maxLength, minValue, maxValue));
    }

    @Override
    public IIntegerMapConfigEntry defineIntegerMap(String key, Map<String, Integer> defaultValue) {
        return define(new IntegerMapConfigEntry(key, defaultValue));
    }

    @Override
    public IIntegerMapConfigEntry defineIntegerMap(String key, Map<String, Integer> defaultValue, int minLength, int maxLength) {
        return define(new IntegerMapConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IIntegerMapConfigEntry defineIntegerMap(String key, Map<String, Integer> defaultValue, int minLength, int maxLength, int minValue, int maxValue) {
        return define(new IntegerMapConfigEntry(key, defaultValue, minLength, maxLength, minValue, maxValue));
    }

    @Override
    public IFloatMapConfigEntry defineFloatMap(String key, Map<String, Float> defaultValue) {
        return define(new FloatMapConfigEntry(key, defaultValue));
    }

    @Override
    public IFloatMapConfigEntry defineFloatMap(String key, Map<String, Float> defaultValue, int minLength, int maxLength) {
        return define(new FloatMapConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IFloatMapConfigEntry defineFloatMap(String key, Map<String, Float> defaultValue, int minLength, int maxLength, float minValue, float maxValue) {
        return define(new FloatMapConfigEntry(key, defaultValue, minLength, maxLength, minValue, maxValue));
    }

    @Override
    public IDoubleMapConfigEntry defineDoubleMap(String key, Map<String, Double> defaultValue) {
        return define(new DoubleMapConfigEntry(key, defaultValue));
    }

    @Override
    public IDoubleMapConfigEntry defineDoubleMap(String key, Map<String, Double> defaultValue, int minLength, int maxLength) {
        return define(new DoubleMapConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IDoubleMapConfigEntry defineDoubleMap(String key, Map<String, Double> defaultValue, int minLength, int maxLength, double minValue, double maxValue) {
        return define(new DoubleMapConfigEntry(key, defaultValue, minLength, maxLength, minValue, maxValue));
    }

    @Override
    public <E extends Enum<E>> IEnumConfigEntry<E> defineEnum(String key, E defaultValue, Class<E> enumClass) {
        return define(new EnumConfigEntry<>(key, defaultValue, enumClass));
    }

    @Override
    public IStringConfigEntry defineString(String key, String defaultValue) {
        return define(new StringConfigEntry(key, defaultValue));
    }

    @Override
    public IStringConfigEntry defineString(String key, String defaultValue, int minLength, int maxLength) {
        return define(new StringConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IStringConfigEntry defineString(String key, String defaultValue, int minLength, int maxLength, String pattern) {
        return define(new StringConfigEntry(key, defaultValue, minLength, maxLength, pattern));
    }

    @Override
    public IStringConfigEntry defineString(String key, String defaultValue, int minLength, int maxLength, List<String> validValues) {
        return define(new StringConfigEntry(key, defaultValue, minLength, maxLength, validValues));
    }

    @Override
    public IStringConfigEntry defineString(String key, String defaultValue, int minLength, int maxLength, String pattern, List<String> validValues) {
        return define(new StringConfigEntry(key, defaultValue, minLength, maxLength, pattern, validValues));
    }

    @Override
    public IStringListConfigEntry defineStringList(String key, List<String> defaultValue) {
        return define(new StringListConfigEntry(key, defaultValue));
    }

    @Override
    public IStringListConfigEntry defineStringList(String key, List<String> defaultValue, int minLength, int maxLength) {
        return define(new StringListConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IStringListConfigEntry defineStringList(String key, List<String> defaultValue, String pattern) {
        return define(new StringListConfigEntry(key, defaultValue, pattern));
    }

    @Override
    public IStringListConfigEntry defineStringList(String key, List<String> defaultValue, List<String> validValues) {
        return define(new StringListConfigEntry(key, defaultValue, validValues));
    }

    @Override
    public IStringListConfigEntry defineStringList(String key, List<String> defaultValue, String pattern, List<String> validValues) {
        return define(new StringListConfigEntry(key, defaultValue, pattern, validValues));
    }

    @Override
    public IStringListConfigEntry defineStringList(String key, List<String> defaultValue, int minLength, int maxLength, String pattern) {
        return define(new StringListConfigEntry(key, defaultValue, minLength, maxLength, pattern));
    }

    @Override
    public IStringListConfigEntry defineStringList(String key, List<String> defaultValue, int minLength, int maxLength, List<String> validValues) {
        return define(new StringListConfigEntry(key, defaultValue, minLength, maxLength, validValues));
    }

    @Override
    public IStringListConfigEntry defineStringList(String key, List<String> defaultValue, int minLength, int maxLength, String pattern, List<String> validValues) {
        return define(new StringListConfigEntry(key, defaultValue, minLength, maxLength, pattern, validValues));
    }

    @Override
    public IStringMapConfigEntry defineStringMap(String key, Map<String, String> defaultValue) {
        return define(new StringMapConfigEntry(key, defaultValue));
    }

    @Override
    public IStringMapConfigEntry defineStringMap(String key, Map<String, String> defaultValue, int minLength, int maxLength) {
        return define(new StringMapConfigEntry(key, defaultValue, minLength, maxLength));
    }

    @Override
    public IStringMapConfigEntry defineStringMap(String key, Map<String, String> defaultValue, int minLength, int maxLength, String pattern) {
        return define(new StringMapConfigEntry(key, defaultValue, minLength, maxLength, pattern));
    }

    @Override
    public IStringMapConfigEntry defineStringMap(String key, Map<String, String> defaultValue, int minLength, int maxLength, List<String> validValues) {
        return define(new StringMapConfigEntry(key, defaultValue, minLength, maxLength, validValues));
    }

    @Override
    public IStringMapConfigEntry defineStringMap(String key, Map<String, String> defaultValue, int minLength, int maxLength, String pattern, List<String> validValues) {
        return define(new StringMapConfigEntry(key, defaultValue, minLength, maxLength, pattern, validValues));
    }

    @Override
    public IDateTimeConfigEntry defineDateTime(String key, LocalDateTime defaultValue) {
        return define(new DateTimeConfigEntry(key, defaultValue));
    }

    @Override
    public IDateTimeConfigEntry defineDateTime(String key, LocalDateTime defaultValue, LocalDateTime minDateTime, LocalDateTime maxDateTime) {
        return define(new DateTimeConfigEntry(key, defaultValue, minDateTime, maxDateTime));
    }

    @Override
    public <T> IRegistryConfigEntry<T> defineRegistry(String key, T defaultValue, Registry<T> registry) {
        return define(new RegistryConfigEntry<>(key, defaultValue, registry));
    }

    @Override
    public IIdentifierConfigEntry defineIdentifier(String key, Identifier defaultValue) {
        return define(new IdentifierConfigEntry(key, defaultValue));
    }

    @Override
    public IIdentifierConfigEntry defineIdentifier(String key, Identifier defaultValue, String pattern) {
        return define(new IdentifierConfigEntry(key, defaultValue, pattern));
    }

    @Override
    public void pop() {
        if (contextStack.size() <= 1) {
            throw new IllegalStateException("Cannot pop the root context");
        }
        contextStack.pop();
    }

    @Override
    public IStackConfigEntry push(String key) {
        StackConfigEntry stackConfigEntry = new StackConfigEntry(key, new LinkedHashMap<>());
        contextStack.peek().get().put(key, stackConfigEntry);
        contextStack.push(stackConfigEntry);
        return stackConfigEntry;
    }
}
