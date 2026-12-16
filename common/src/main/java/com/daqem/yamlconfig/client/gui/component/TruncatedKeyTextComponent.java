package com.daqem.yamlconfig.client.gui.component;

import com.daqem.uilib.gui.component.text.TruncatedTextComponent;
import com.daqem.yamlconfig.YamlConfig;
import com.daqem.yamlconfig.api.config.entry.IConfigEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class TruncatedKeyTextComponent extends TruncatedTextComponent {

    private final @Nullable IConfigEntry<?> configEntry;

    public TruncatedKeyTextComponent(String key, int maxWidth, @Nullable IConfigEntry<?> configEntry, boolean bold) {
        super(0, 5, maxWidth, YamlConfig.translatable(key).withStyle(Style.EMPTY.withBold(bold)));
        this.configEntry = configEntry;
    }

    @Override
    public void extractRenderState(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, int parentWidth, int parentHeight) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick, parentWidth, parentHeight);
        if (configEntry != null && this.isHovered(mouseX, mouseY)) {
            List<String> comments = configEntry
                    .getComments()
                    .getComments(false);

            // Deferred to the screen, so the tooltip is not clipped by the scissor of the scroll container.
            Screen screen = Minecraft.getInstance().screen;
            if (!comments.isEmpty() && screen != null) {
                screen.setTooltipForNextRenderPass(
                        Language.getInstance().getVisualOrder(
                                comments.stream()
                                        .map(Component::literal)
                                        .map(comment -> (FormattedText) comment)
                                        .toList()),
                        DefaultTooltipPositioner.INSTANCE,
                        false);
            }
        }
    }

    private boolean isHovered(int mouseX, int mouseY) {
        ScreenRectangle rectangle = this.getRectangle();
        return mouseX >= rectangle.left() && mouseX < rectangle.right() && mouseY >= rectangle.top() && mouseY < rectangle.bottom();
    }

    @Override
    public @NotNull ScreenRectangle getRectangle() {
        return new ScreenRectangle(this.getTotalX(), this.getTotalY(), this.getWidth(), this.getHeight());
    }
}
