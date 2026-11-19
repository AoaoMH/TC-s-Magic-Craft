package tc.magiccraft.client.gui.panel;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import tc.magiccraft.client.ClientKeybinds;

/**
 * Fixed 360x220 arcane-grimoire main magic panel (default K) with Spell Book, Talents, and Attributes pages.
 */
public final class MagicPanelScreen extends Screen {
    public enum Tab {
        SPELL_BOOK("screen.tcmagic.tab.spell_book"),
        TALENT_TREE("screen.tcmagic.tab.talent_tree"),
        ATTRIBUTES("screen.tcmagic.tab.attributes");

        private final String translationKey;

        Tab(String translationKey) {
            this.translationKey = translationKey;
        }

        public Component title() {
            return Component.translatable(translationKey);
        }
    }

    private final SpellBookPage spellBookPage = new SpellBookPage();
    private final TalentPage talentPage = new TalentPage();
    private final AttributePage attributePage = new AttributePage();
    private PanelLayout layout = PanelLayout.of(PanelLayout.MIN_WIDTH, PanelLayout.MIN_HEIGHT);
    private Tab activeTab = Tab.SPELL_BOOK;

    public MagicPanelScreen() {
        super(Component.translatable("screen.tcmagic.main_panel"));
    }

    @Override
    protected void init() {
        super.init();
        layout = PanelLayout.of(width, height);
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        layout = PanelLayout.of(width, height);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(0, 0, width, height, 0x86070910);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        PanelTheme.drawFrame(graphics, layout.panel());
        drawTabs(graphics, mouseX, mouseY);
        currentPage().render(graphics, font, layout, mouseX, mouseY);
    }

    private void drawTabs(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Tab[] tabs = Tab.values();
        int startX = tabsStartX(layout.tabBar(), tabs.length);
        int tabY = layout.tabBar().y();
        for (int index = 0; index < tabs.length; index++) {
            Tab tab = tabs[index];
            int tx = startX + index * (PanelTheme.TAB_W + PanelTheme.TAB_GAP);
            boolean selected = tab == activeTab;
            boolean hovered = mouseX >= tx && mouseX < tx + PanelTheme.TAB_W && mouseY >= tabY && mouseY < tabY + PanelTheme.TAB_H;
            PanelTheme.drawTab(graphics, tx, tabY, selected, hovered);
            int textColor = selected ? PanelTheme.COLOR_GOLD : (hovered ? PanelTheme.COLOR_TEXT : 0xFFB0BCD4);
            PanelTheme.drawFittedCenteredText(graphics, font, tab.title(), tx + PanelTheme.TAB_W / 2, tabY + 7, PanelTheme.TAB_W - 12, textColor);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            Tab[] tabs = Tab.values();
            int startX = tabsStartX(layout.tabBar(), tabs.length);
            int tabY = layout.tabBar().y();
            if (event.y() >= tabY && event.y() < tabY + PanelTheme.TAB_H) {
                for (int index = 0; index < tabs.length; index++) {
                    int tx = startX + index * (PanelTheme.TAB_W + PanelTheme.TAB_GAP);
                    if (event.x() >= tx && event.x() < tx + PanelTheme.TAB_W) {
                        if (activeTab != tabs[index]) {
                            currentPage().onDeactivated();
                            activeTab = tabs[index];
                        }
                        PanelTheme.playClick();
                        return true;
                    }
                }
            }
        }
        if (currentPage().mouseClicked(event, doubleClick, layout)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (currentPage().mouseScrolled(x, y, scrollX, scrollY, layout)) {
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ClientKeybinds.MAIN_PANEL.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private PanelPage currentPage() {
        return switch (activeTab) {
            case SPELL_BOOK -> spellBookPage;
            case TALENT_TREE -> talentPage;
            case ATTRIBUTES -> attributePage;
        };
    }

    private static int tabsStartX(PanelLayout.Rect tabBar, int count) {
        int totalW = count * PanelTheme.TAB_W + (count - 1) * PanelTheme.TAB_GAP;
        return tabBar.x() + (tabBar.width() - totalW) / 2;
    }
}
