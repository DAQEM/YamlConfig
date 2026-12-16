package com.daqem.yamlconfig.client.gui.component.entry.minecraft;

import com.daqem.uilib.gui.widget.EditBoxWidget;
import com.daqem.uilib.util.ValidationErrors;
import com.daqem.yamlconfig.api.config.entry.minecraft.IRegistryConfigEntry;
import com.daqem.yamlconfig.client.gui.component.entry.BaseConfigEntryComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public class RegistryConfigEntryComponent<T> extends BaseConfigEntryComponent<IRegistryConfigEntry<T>> {

    private final EditBoxWidget editBoxWidget;

    public RegistryConfigEntryComponent(String key, IRegistryConfigEntry<T> configEntry) {
        super(key, configEntry, 0, 0, DEFAULT_HEIGHT);

        this.editBoxWidget = new EditBoxWidget(
                Minecraft.getInstance().font,
                KEY_WIDTH + GAP_WIDTH,
                0,
                VALUE_WIDTH,
                DEFAULT_HEIGHT,
                Component.empty()
        ) {
            @Override
            public List<Component> validateInput(String input) {
                List<Component> list = super.validateInput(input);
                ResourceLocation value = ResourceLocation.tryParse(input);
                if (value == null || value.getPath().isEmpty() || value.getNamespace().isEmpty() || value.getPath().contains(" ") || value.getNamespace().contains(" ")) {
                    list.add(ValidationErrors.invalidIdentifier());
                } else {
                    if (!getConfigEntry().getRegistry().keySet().contains(value)) {
                        list.add(ValidationErrors.invalidRegistryValue());
                    }
                }
                return list;
            }
        };

        ResourceLocation resourceLocation = getConfigEntry().getRegistry().getKey(getConfigEntry().get());
        String stringValue = resourceLocation != null ? resourceLocation.toString() : "unknown";

        editBoxWidget.setValue(stringValue);
        editBoxWidget.setMaxLength(256);

        this.addWidget(editBoxWidget);
    }

    @Override
    public boolean isOriginalValue() {
        T defaultValue = getConfigEntry().getDefaultValue();
        return getEnteredValue().filter(value -> value == defaultValue).isPresent();
    }

    @Override
    public void resetValue() {
        ResourceLocation resourceLocation = getConfigEntry().getRegistry().getKey(getConfigEntry().getDefaultValue());
        String stringValue = resourceLocation != null ? resourceLocation.toString() : "unknown";
        this.editBoxWidget.setValue(stringValue);
    }

    @Override
    public void applyValue() {
        if (this.editBoxWidget.hasInputValidationErrors()) return;
        getEnteredValue().ifPresent(value -> getConfigEntry().set(value));
    }

    /**
     * Called every frame while the user is typing, so an invalid id has to give an empty value instead of an exception.
     */
    private Optional<T> getEnteredValue() {
        return Optional.ofNullable(ResourceLocation.tryParse(this.editBoxWidget.getValue()))
                .flatMap(id -> getConfigEntry().getRegistry().getOptional(id));
    }

    @Override
    public boolean hasValidationErrors() {
        return this.editBoxWidget.hasInputValidationErrors();
    }
}