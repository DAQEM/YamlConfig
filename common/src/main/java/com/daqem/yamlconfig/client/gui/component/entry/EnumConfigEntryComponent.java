package com.daqem.yamlconfig.client.gui.component.entry;

import com.daqem.uilib.gui.widget.CycleButtonWidget;
import com.daqem.yamlconfig.api.config.entry.IConfigEnum;
import com.daqem.yamlconfig.api.config.entry.IEnumConfigEntry;
import net.minecraft.client.gui.components.AbstractCycleButton;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.List;

public class EnumConfigEntryComponent<E extends Enum<E>> extends BaseConfigEntryComponent<IEnumConfigEntry<E>> {

    private final CycleButtonWidget<E> cycleButtonComponent;

    public EnumConfigEntryComponent(String key, IEnumConfigEntry<E> configEntry) {
        super(key, configEntry, 0, 0, DEFAULT_HEIGHT);

        List<E> values = Arrays.asList(configEntry.getEnumClass().getEnumConstants());
        E value = configEntry.get();
        int index = values.indexOf(value);

        this.cycleButtonComponent = new CycleButtonWidget<>(
                KEY_WIDTH + GAP_WIDTH,
                0,
                VALUE_WIDTH,
                DEFAULT_HEIGHT,
                Component.empty(),
                index,
                value,
                () -> value,
                AbstractCycleButton.ValueListSupplier.create(values),
                e -> displayName(key, e),
                CycleButton::createDefaultNarrationMessage,
                (cycleButton, o) -> {
                },
                o -> null,
                CycleButton.DisplayState.VALUE,
                (cycleButton, object1) -> null
        );
        this.cycleButtonComponent.setValue(configEntry.get());
        this.addWidget(this.cycleButtonComponent);
    }

    /** Entry-specific translation, then {@link IConfigEnum#getDisplayName()}, then a readable form of the constant name. */
    public static Component displayName(String entryTranslationKey, Enum<?> value) {
        String translationKey = IConfigEnum.translationKey(entryTranslationKey, value);
        if (Language.getInstance().has(translationKey)) return Component.translatable(translationKey);
        if (value instanceof IConfigEnum display) return display.getDisplayName();
        return Component.literal(IConfigEnum.readableName(value.name()));
    }

    @Override
    public boolean isOriginalValue() {
        return this.getConfigEntry().getDefaultValue().equals(this.cycleButtonComponent.getValue());
    }

    @Override
    public void resetValue() {
        this.cycleButtonComponent.setValue(this.getConfigEntry().getDefaultValue());
    }

    @Override
    public void applyValue() {
        this.getConfigEntry().set(this.cycleButtonComponent.getValue());
    }
}