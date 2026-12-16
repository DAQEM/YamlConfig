package com.daqem.yamlconfig.impl.config.entry;

import com.daqem.yamlconfig.api.config.entry.comment.IComments;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.IEnumConfigEntry;
import com.daqem.yamlconfig.api.config.entry.serializer.IConfigEntrySerializer;
import com.daqem.yamlconfig.api.config.entry.type.IConfigEntryType;
import com.daqem.yamlconfig.api.exception.ConfigEntryValidationException;
import com.daqem.yamlconfig.api.node.IConfigNode;
import com.daqem.yamlconfig.api.node.IMapNode;
import com.daqem.yamlconfig.api.node.IValueNode;
import com.daqem.yamlconfig.impl.config.entry.type.ConfigEntryTypes;
import com.daqem.yamlconfig.impl.node.ConfigValueNode;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class EnumConfigEntry<E extends Enum<E>> extends BaseConfigEntry<E> implements IEnumConfigEntry<E> {

    // A packet may only refer to an enum that a local config has already declared.
    private static final Map<String, Class<? extends Enum<?>>> DECLARED_ENUMS = new ConcurrentHashMap<>();
    private final Class<E> enumClass;

    public EnumConfigEntry(String key, E defaultValue, Class<E> enumClass) {
        super(key, defaultValue);
        this.enumClass = enumClass;
        DECLARED_ENUMS.putIfAbsent(enumClass.getName(), enumClass);
    }

    @Override
    public void validate(E value) throws ConfigEntryValidationException {
        if (value == null) {
            throw new ConfigEntryValidationException(getKey(), "Value cannot be null");
        }
    }

    @Override
    public IConfigEntryType<IConfigEntry<E>, E> getType() {
        //noinspection unchecked
        return (IConfigEntryType<IConfigEntry<E>, E>) (IConfigEntryType<?, ?>) ConfigEntryTypes.ENUM;
    }

    @Override
    public Class<E> getEnumClass() {
        return enumClass;
    }

    @Override
    public IComments getComments() {
        IComments comments = super.getComments();
        if (comments.showValidationParameters()) {
            comments.addValidationParameter("Allowed values: " + Stream.of(getEnumClass().getEnumConstants()).map(s -> "'" + s + "'").toList());
        }
        if (comments.showDefaultValues()) {
            comments.addDefaultValues(getDefaultValue().toString());
        }
        return comments;
    }

    public static class Serializer<E extends Enum<E>> implements IConfigEntrySerializer<IEnumConfigEntry<E>, E> {

        @Override
        public void toNode(IEnumConfigEntry<E> configEntry, IMapNode parentMap) {
            ConfigValueNode<String> node = new ConfigValueNode<>(configEntry.get().name());
            node.setComments(configEntry.getComments().getComments());
            parentMap.put(configEntry.getKey(), node);
        }

        @Override
        public void fromNode(IEnumConfigEntry<E> configEntry, IMapNode parentMap) {
            IConfigNode node = parentMap.get(configEntry.getKey());
            if (node instanceof IValueNode<?> valueNode && valueNode.getValue() != null) {
                try {
                    configEntry.set(Enum.valueOf(configEntry.getEnumClass(), valueNode.getValue().toString()));
                } catch (IllegalArgumentException e) {
                    // Keep default if invalid enum
                }
            }
        }

        @Override
        public void valueToNetwork(FriendlyByteBuf buf, IEnumConfigEntry<E> configEntry, E value) {
            buf.writeUtf(configEntry.getEnumClass().getName());
            buf.writeEnum(value);
        }

        @Override
        public E valueFromNetwork(FriendlyByteBuf buf) {
            return buf.readEnum(declaredEnum(buf.readUtf()));
        }

        @SuppressWarnings("unchecked")
        private Class<E> declaredEnum(String name) {
            Class<? extends Enum<?>> type = DECLARED_ENUMS.get(name);
            if (type == null) {
                throw new IllegalArgumentException("Unknown config enum type");
            }
            return (Class<E>) type;
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, IEnumConfigEntry<E> configEntry) {
            buf.writeUtf(configEntry.getKey());
            buf.writeUtf(configEntry.getEnumClass().getName());
            buf.writeUtf(configEntry.get().name());
            buf.writeUtf(configEntry.getDefaultValue().name());
            configEntry.getComments().toNetwork(buf);
        }

        @Override
        public IEnumConfigEntry<E> fromNetwork(FriendlyByteBuf buf) {
            String key = buf.readUtf();
            String enumClassName = buf.readUtf();
            String enumValue = buf.readUtf();
            String defaultEnumValue = buf.readUtf();
            Class<E> enumClass = declaredEnum(enumClassName);
            EnumConfigEntry<E> configEntry = new EnumConfigEntry<>(key, Enum.valueOf(enumClass, defaultEnumValue), enumClass);
            configEntry.set(Enum.valueOf(enumClass, enumValue));
            configEntry.getComments().fromNetwork(buf);
            return configEntry;
        }
    }
}
