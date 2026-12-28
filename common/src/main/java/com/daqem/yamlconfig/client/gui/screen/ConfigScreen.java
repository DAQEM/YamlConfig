package com.daqem.yamlconfig.client.gui.screen;

import com.daqem.uilib.gui.AbstractScreen;
import com.daqem.uilib.gui.background.BlurredBackground;
import com.daqem.uilib.gui.component.EmptyComponent;
import com.daqem.uilib.gui.component.sprite.SpriteComponent;
import com.daqem.uilib.gui.component.text.TextComponent;
import com.daqem.uilib.gui.widget.ButtonWidget;
import com.daqem.uilib.gui.widget.ScrollContainerWidget;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.ConfigType;
import com.daqem.yamlconfig.api.config.IConfig;
import com.daqem.yamlconfig.api.gui.component.IConfigEntryComponent;
import com.daqem.yamlconfig.client.gui.ConfigEntryComponentBuilder;
import com.daqem.yamlconfig.client.gui.component.ConfigCategoryComponent;
import com.daqem.yamlconfig.client.gui.component.MarginComponent;
import com.daqem.yamlconfig.client.gui.component.entry.BaseConfigEntryComponent;
import com.daqem.yamlconfig.event.ConfigEvent;
import com.daqem.yamlconfig.networking.c2s.ServerboundSaveConfigPacket;
import com.daqem.knot.Knot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class ConfigScreen extends AbstractScreen {

    private final Screen previousScreen;
    private final IConfig config;
    private ConfigCategoryComponent fields;
    private ScrollContainerWidget scroll;

    public ConfigScreen(Screen previousScreen, IConfig config) {
        super(Component.empty().append(config.getModName()).append(Component.literal(" - ")).append(config.getDisplayName()));
        this.previousScreen = previousScreen;
        this.config = config;
        setBackground(new BlurredBackground());
    }

    @Override
    public void init() {
        SpriteComponent headerBackground = new SpriteComponent(0, 32, this.width, 2, YamlConfig.getId("header_separator"));
        SpriteComponent contentBackground = new SpriteComponent(0, 34, this.width, this.height - 66, YamlConfig.getId("menu_background"));
        SpriteComponent footerBackground = new SpriteComponent(0, this.height - 32, this.width, 2, YamlConfig.getId("footer_separator"));

        TextComponent title = new TextComponent(0, 10, getTitle());
        title.setDrawShadow(true);
        title.centerHorizontally();

        ButtonWidget cancelButton = new ButtonWidget(width / 2 - 152, height - 27, 150, 20, YamlConfig.translatable("screen.config.cancel"), button -> this.onClose());

        // Minecraft reinitializes this screen when returning from the registry picker.
        if (fields == null) fields = new ConfigEntryComponentBuilder(config).build();

        List<IConfigEntryComponent<?>> configEntryComponents = fields.getAllConfigEntryComponents();

        ButtonWidget saveChangesButton = new ButtonWidget(width / 2 + 2, height - 27, 150, 20, YamlConfig.translatable("screen.config.save"), button -> {
            configEntryComponents.forEach(IConfigEntryComponent::applyValue);
            if (this.config.getType() == ConfigType.CLIENT) {
                this.config.save();
                ConfigEvent.fireUpdate(this.config, Minecraft.getInstance().level);
            } else {
                Knot.NETWORKING.sendToServerIfSupported(new ServerboundSaveConfigPacket(this.config));
            }

            this.onClose();
        }) {
            @Override
            protected void extractContents(@NotNull GuiGraphicsExtractor guiGraphics) {
                this.active = configEntryComponents.stream().noneMatch(IConfigEntryComponent::hasValidationErrors);
                super.extractContents(guiGraphics);
            }
        };

        EmptyComponent scrollContainerComponent = new EmptyComponent(this.width / 2 - (330 / 2), 34, 330, this.height - 34 - 32);

        ScrollContainerWidget scrollContainerWidget = new ScrollContainerWidget(330, this.height - 34 - 32);

        scrollContainerWidget.addComponent(new MarginComponent(BaseConfigEntryComponent.TOTAL_WIDTH, 10));
        scrollContainerWidget.addComponent(fields);
        scrollContainerWidget.addComponent(new MarginComponent(BaseConfigEntryComponent.TOTAL_WIDTH, 10));

        if (scroll != null) scrollContainerWidget.setScrollAmount(scroll.scrollAmount());
        scroll = scrollContainerWidget;
        scrollContainerComponent.addWidget(scrollContainerWidget);

        this.addComponent(headerBackground);
        this.addComponent(contentBackground);
        this.addComponent(footerBackground);
        this.addComponent(title);
        this.addWidget(cancelButton);
        this.addWidget(saveChangesButton);
        this.addComponent(scrollContainerComponent);

        super.init();
    }

    @Override
    public void onClose() {
        if (this.previousScreen != null) {
            Minecraft.getInstance().gui.setScreen(this.previousScreen);
        } else {
            super.onClose();
        }
    }
}
