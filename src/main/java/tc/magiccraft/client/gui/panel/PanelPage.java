package tc.magiccraft.client.gui.panel;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/** One tab page inside {@link MagicPanelScreen}. */
interface PanelPage {
    void render(GuiGraphicsExtractor graphics, Font font, PanelLayout layout, int mouseX, int mouseY);

    default boolean mouseClicked(MouseButtonEvent event, boolean doubleClick, PanelLayout layout) {
        return false;
    }

    default boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY, PanelLayout layout) {
        return false;
    }

    default void onDeactivated() {
    }
}
