package com.daqem.yamlconfig.client.gui.component.entry.minecraft;

import com.daqem.uilib.gui.AbstractScreen;
import com.daqem.uilib.gui.background.BlurredBackground;
import com.daqem.uilib.gui.component.EmptyComponent;
import com.daqem.uilib.gui.widget.ButtonWidget;
import com.daqem.yamlconfig.YamlConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.lang.reflect.Method;
import java.util.function.Consumer;
import java.util.function.Function;

/** UILib's registry factory is optional so the same jar still runs with UILib 23.1.1. */
final class RegistryPickerScreen extends AbstractScreen {
    private record Factory(Method registry, Object theme) {
        static Factory find() {
            try {
                var picker = Class.forName("com.daqem.uilib.gui.form.SearchPicker");
                var theme = Class.forName("com.daqem.uilib.gui.Theme");
                return new Factory(picker.getMethod("registry", Font.class, int.class, int.class, Component.class,
                        theme, Registry.class, boolean.class, Function.class, Function.class, Consumer.class),
                        theme.getField("DEFAULT").get(null));
            } catch (ClassNotFoundException missing) {
                return null;
            } catch (ReflectiveOperationException incompatible) {
                YamlConfig.LOGGER.warn("UILib registry picker unavailable", incompatible);
                return null;
            }
        }
    }

    private static final Factory FACTORY = Factory.find();
    private final Screen parent;
    private final Registry<?> registry;
    private final Consumer<String> select;

    static boolean available() { return FACTORY != null; }

    RegistryPickerScreen(Screen parent, Registry<?> registry, Consumer<String> select) {
        super(YamlConfig.translatable("gui.choose_registry_value"));
        this.parent = parent;
        this.registry = registry;
        this.select = select;
        setBackground(new BlurredBackground());
    }

    @Override
    public void init() {
        Function<Object, Component> label = value -> switch (value) {
            case Item item -> item.getDefaultInstance().getHoverName();
            case Block block -> block.getName();
            case EntityType<?> entity -> entity.getDescription();
            default -> Component.empty();
        };
        Function<Object, ItemStack> icon = value -> switch (value) {
            case Item item -> item.getDefaultInstance();
            case Block block -> block.asItem().getDefaultInstance();
            default -> ItemStack.EMPTY;
        };
        Consumer<Object> choose = choice -> {
            select.accept(choice.toString()); // UILib Choice without tags is the registry id.
            onClose();
        };
        try {
            var picker = (EmptyComponent) FACTORY.registry.invoke(null, font, Math.min(420, width - 16),
                    Math.min(260, height - 52), getTitle(), FACTORY.theme, registry, false, label, icon, choose);
            picker.center();
            addComponent(picker);
        } catch (ReflectiveOperationException e) {
            YamlConfig.LOGGER.warn("Could not open registry picker", e);
        }
        addWidget(new ButtonWidget(width / 2 - 75, height - 23, 150, 20, YamlConfig.translatable("screen.config.cancel"),
                button -> onClose()));
        super.init();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
