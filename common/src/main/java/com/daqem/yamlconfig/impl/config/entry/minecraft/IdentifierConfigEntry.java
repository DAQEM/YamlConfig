package com.daqem.yamlconfig.impl.config.entry.minecraft;

import com.daqem.yamlconfig.api.config.entry.comment.IComments;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import com.daqem.yamlconfig.api.config.entry.minecraft.IIdentifierConfigEntry;
import com.daqem.yamlconfig.api.config.entry.serializer.IConfigEntrySerializer;
import com.daqem.yamlconfig.api.config.entry.type.IConfigEntryType;
import com.daqem.yamlconfig.api.exception.ConfigEntryValidationException;
import com.daqem.yamlconfig.api.node.IConfigNode;
import com.daqem.yamlconfig.api.node.IMapNode;
import com.daqem.yamlconfig.api.node.IValueNode;
import com.daqem.yamlconfig.impl.config.entry.BaseConfigEntry;
import com.daqem.yamlconfig.impl.config.entry.type.ConfigEntryTypes;
import com.daqem.yamlconfig.impl.node.ConfigValueNode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public class IdentifierConfigEntry extends BaseConfigEntry<ResourceLocation> implements IIdentifierConfigEntry {

    private final String pattern;

    public IdentifierConfigEntry(String key, ResourceLocation defaultValue) {
        this(key, defaultValue, null);
    }

    public IdentifierConfigEntry(String key, ResourceLocation defaultValue, String pattern) {
        super(key, defaultValue);
        this.pattern = pattern;
    }

    @Override
    public void validate(ResourceLocation value) throws ConfigEntryValidationException {
        if (pattern != null && !value.toString().matches(pattern)) {
            throw new ConfigEntryValidationException(getKey(), "Value does not match pattern: " + pattern);
        }
    }

    @Override
    public IConfigEntryType<IConfigEntry<ResourceLocation>, ResourceLocation> getType() {
        //noinspection unchecked
        return (IConfigEntryType<IConfigEntry<ResourceLocation>, ResourceLocation>) (IConfigEntryType<?, ?>) ConfigEntryTypes.RESOURCE_LOCATION;
    }

    @Override
    public String getPattern() {
        return pattern;
    }

    @Override
    public IComments getComments() {
        IComments comments = super.getComments();
        if (comments.showValidationParameters()) {
            if (pattern != null) {
                comments.addValidationParameter("Pattern: " + pattern);
            }
        }
        if (comments.showDefaultValues()) {
            comments.addDefaultValues("'" + getDefaultValue() + "'");
        }
        return comments;
    }

    public static class Serializer implements IConfigEntrySerializer<IIdentifierConfigEntry, ResourceLocation> {

        @Override
        public void toNode(IIdentifierConfigEntry configEntry, IMapNode parentMap) {
            ConfigValueNode<String> node = new ConfigValueNode<>(configEntry.get().toString());
            node.setComments(configEntry.getComments().getComments());
            parentMap.put(configEntry.getKey(), node);
        }

        @Override
        public void fromNode(IIdentifierConfigEntry configEntry, IMapNode parentMap) {
            IConfigNode node = parentMap.get(configEntry.getKey());
            if (node instanceof IValueNode<?> valueNode && valueNode.getValue() != null) {
                ResourceLocation rl = ResourceLocation.tryParse(valueNode.getValue().toString());
                if (rl != null) {
                    configEntry.set(rl);
                }
            }
        }

        @Override
        public void valueToNetwork(RegistryFriendlyByteBuf buf, IIdentifierConfigEntry configEntry, ResourceLocation value) {
            buf.writeResourceLocation(value);
        }

        @Override
        public ResourceLocation valueFromNetwork(RegistryFriendlyByteBuf buf) {
            return buf.readResourceLocation();
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf buf, IIdentifierConfigEntry configEntry) {
            buf.writeUtf(configEntry.getKey());
            buf.writeResourceLocation(configEntry.get());
            buf.writeResourceLocation(configEntry.getDefaultValue());
            buf.writeUtf(configEntry.getPattern() == null ? "" : configEntry.getPattern());
            configEntry.getComments().toNetwork(buf);
        }

        @Override
        public IIdentifierConfigEntry fromNetwork(RegistryFriendlyByteBuf buf) {
            String key = buf.readUtf();
            ResourceLocation value = buf.readResourceLocation();
            ResourceLocation defaultValue = buf.readResourceLocation();
            String pattern = buf.readUtf();
            IdentifierConfigEntry configEntry = new IdentifierConfigEntry(key, defaultValue, pattern.isEmpty() ? null : pattern);
            configEntry.set(value);
            configEntry.getComments().fromNetwork(buf);
            return configEntry;
        }
    }
}
