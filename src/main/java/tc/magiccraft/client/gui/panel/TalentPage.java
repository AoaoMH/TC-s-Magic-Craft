package tc.magiccraft.client.gui.panel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import tc.magiccraft.client.ClientMagicState;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.item.WandAffix;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.network.ResetSpellTalentsPayload;
import tc.magiccraft.core.network.UnlockSpellTalentPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.AttributeFactors;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.StatModifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Per-spell 10-tier talent track, option comparison cards, and two-step reset confirmation. */
public final class TalentPage implements PanelPage {
    private static final int RESET_W = 64;
    private static final int CONFIRM_W = 56;
    private static final int CANCEL_W = 38;
    private static final int BTN_H = 16;

    public record StatComparison(SpellStat stat, String beforeText, String afterText) {
        public String arrowText() {
            return beforeText + " → " + afterText;
        }
    }

    private final SpellListPane listPane = new SpellListPane();
    @Nullable
    private Identifier confirmingResetSpell;

    @Override
    public void render(GuiGraphicsExtractor graphics, Font font, PanelLayout layout, int mouseX, int mouseY) {
        PanelLayout.Rect body = layout.body();
        MagicData data = ClientMagicState.data();
        List<Identifier> learned = data.learnedSpells();
        if (learned.isEmpty()) {
            confirmingResetSpell = null;
            int centerX = body.centerX();
            int centerY = body.centerY();
            graphics.centeredText(font, Component.translatable("screen.tcmagic.talents.empty_learned"), centerX, centerY - 12, PanelTheme.COLOR_GOLD);
            graphics.centeredText(font, Component.translatable("screen.tcmagic.talents.empty_learned_desc"), centerX, centerY + 4, PanelTheme.COLOR_MUTED);
            return;
        }

        listPane.render(
                graphics,
                font,
                layout,
                learned,
                data,
                false,
                (spellId, ignored) -> Component.translatable("screen.tcmagic.talents.progress_short", data.talentsFor(spellId).size()),
                mouseX,
                mouseY);

        Identifier selectedSpell = listPane.selectedSpell(learned);
        if (selectedSpell == null) {
            return;
        }
        if (confirmingResetSpell != null && !confirmingResetSpell.equals(selectedSpell)) {
            confirmingResetSpell = null;
        }

        PanelLayout.Rect detail = layout.detail();
        int detailLeft = detail.x();
        int detailTop = detail.y();
        int detailRight = detail.right();
        int detailBottom = detail.bottom();
        int remaining = TalentProgress.remainingPoints(data);
        int spentOnSpell = data.talentsFor(selectedSpell).size();
        Component ptsLabel = Component.translatable("screen.tcmagic.attributes.points", remaining);
        graphics.text(font, ptsLabel, detailLeft + 2, detailTop + 2, remaining > 0 ? PanelTheme.COLOR_CYAN : PanelTheme.COLOR_MUTED, false);
        Component spellProgress = Component.translatable("screen.tcmagic.talents.progress_short", spentOnSpell);
        graphics.text(font, spellProgress, detailRight - 4 - font.width(spellProgress), detailTop + 2, PanelTheme.COLOR_GOLD, false);

        Map<Identifier, SpellTalents> definitions = ClientMagicState.spellTalents();
        SpellTalents track = definitions.get(selectedSpell);
        if (track == null) {
            graphics.centeredText(font, Component.translatable("screen.tcmagic.talents.empty"), detail.centerX(), detail.centerY(), PanelTheme.COLOR_MUTED);
            return;
        }

        PanelLayout.Rect trackRect = layout.talentTrack();
        drawConnectors(graphics, trackRect, track, selectedSpell, data);

        SpellTalents.Option hoveredOption = null;
        TalentProgress.OptionState hoveredState = null;
        int hoveredLevel = 0;
        int levelCount = track.levels().size();
        for (int levelIndex = 0; levelIndex < levelCount; levelIndex++) {
            int levelNumber = levelIndex + 1;
            SpellTalents.Level level = track.levels().get(levelIndex);
            int colCenterX = colCenterX(trackRect, levelCount, levelIndex);
            int numColor = SpellTalents.isKeyNode(levelNumber) ? PanelTheme.COLOR_GOLD : PanelTheme.COLOR_MUTED;
            graphics.centeredText(font, String.valueOf(levelNumber), colCenterX, trackRect.y(), numColor);

            List<SpellTalents.Option> options = level.options();
            int drawnSize = PanelTheme.talentNodeDrawnSize(levelNumber, layout.nodeSize());
            int half = drawnSize / 2;
            for (int optionIndex = 0; optionIndex < options.size(); optionIndex++) {
                SpellTalents.Option option = options.get(optionIndex);
                int nodeCenterY = nodeCenterY(trackRect, options.size(), optionIndex);
                TalentProgress.OptionState state = TalentProgress.stateOf(selectedSpell, levelNumber, option.id(), data, definitions);
                boolean hovered = mouseX >= colCenterX - half && mouseX <= colCenterX + half
                        && mouseY >= nodeCenterY - half && mouseY <= nodeCenterY + half;
                if (hovered) {
                    hoveredOption = option;
                    hoveredState = state;
                    hoveredLevel = levelNumber;
                }
                PanelTheme.drawTalentNode(graphics, colCenterX, nodeCenterY, levelNumber, option, state, hovered, drawnSize);
            }
        }

        PanelTheme.drawDivider(graphics, detailLeft + 2, trackRect.bottom() + 1, detail.width() - 4);

        // Option cards pane: hovered track node overrides next unlockable level
        PanelLayout.Rect cardsRect = layout.talentCards();
        Spell spell = MagicRegistries.SPELLS.get(selectedSpell).map(holder -> holder.value()).orElse(null);
        Player player = Minecraft.getInstance().player;
        AttributeFactors factors = player != null ? MagicAttributes.factorsOf(player) : AttributeFactors.NEUTRAL;
        Optional<WandAffix> affix = player != null ? WandItem.affix(player.getMainHandItem()) : Optional.empty();
        List<Component> pendingTooltip = null;

        if (hoveredOption != null && hoveredState != null) {
            List<PanelLayout.Rect> rects = cardRects(cardsRect, 1, layout.compactCards());
            PanelLayout.Rect cardRect = rects.get(0);
            boolean insufficientPoints = remaining <= 0 && hoveredLevel == spentOnSpell + 1;
            List<StatComparison> comparisons = spell != null
                    ? statComparisons(selectedSpell, spell, hoveredOption, data, factors, definitions, affix)
                    : List.of();
            drawOptionCard(
                    graphics, font, cardRect, layout.compactCards(),
                    selectedSpell, spell, hoveredLevel, hoveredOption, hoveredState,
                    comparisons, insufficientPoints, cardRect.containsPoint(mouseX, mouseY));
            if (layout.compactCards()) {
                pendingTooltip = buildOptionTooltip(selectedSpell, spell, hoveredLevel, hoveredOption, hoveredState, comparisons, insufficientPoints);
            }
        } else {
            int nextLevel = spentOnSpell + 1;
            if (nextLevel > levelCount) {
                drawMaxedCard(graphics, font, cardsRect);
            } else {
                List<SpellTalents.Option> nextOptions = track.level(nextLevel).options();
                List<PanelLayout.Rect> rects = cardRects(cardsRect, nextOptions.size(), layout.compactCards());
                boolean insufficientPoints = remaining <= 0;
                for (int index = 0; index < nextOptions.size(); index++) {
                    SpellTalents.Option option = nextOptions.get(index);
                    PanelLayout.Rect cardRect = rects.get(index);
                    TalentProgress.OptionState state = TalentProgress.stateOf(selectedSpell, nextLevel, option.id(), data, definitions);
                    boolean cardHovered = cardRect.containsPoint(mouseX, mouseY);
                    List<StatComparison> comparisons = spell != null
                            ? statComparisons(selectedSpell, spell, option, data, factors, definitions, affix)
                            : List.of();
                    drawOptionCard(
                            graphics, font, cardRect, layout.compactCards(),
                            selectedSpell, spell, nextLevel, option, state,
                            comparisons, insufficientPoints, cardHovered);
                    if (layout.compactCards() && cardHovered) {
                        pendingTooltip = buildOptionTooltip(selectedSpell, spell, nextLevel, option, state, comparisons, insufficientPoints);
                    }
                }
            }
        }

        if (pendingTooltip != null && !pendingTooltip.isEmpty()) {
            graphics.setTooltipForNextFrame(font, pendingTooltip, Optional.empty(), mouseX, mouseY);
        }

        // Reset footer
        drawResetFooter(graphics, font, detailRight, detailBottom, selectedSpell, spentOnSpell, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick, PanelLayout layout) {
        if (event.button() != 0) {
            return false;
        }
        MagicData data = ClientMagicState.data();
        List<Identifier> learned = data.learnedSpells();
        if (learned.isEmpty()) {
            return false;
        }
        if (listPane.handleClick(event.x(), event.y(), layout, learned)) {
            confirmingResetSpell = null;
            return true;
        }
        Identifier selectedSpell = listPane.selectedSpell(learned);
        if (selectedSpell == null) {
            return false;
        }

        // Reset buttons
        PanelLayout.Rect detail = layout.detail();
        int spentOnSpell = data.talentsFor(selectedSpell).size();
        if (handleResetClick(event.x(), event.y(), detail.right(), detail.bottom(), selectedSpell, spentOnSpell)) {
            return true;
        }
        confirmingResetSpell = null;

        Map<Identifier, SpellTalents> definitions = ClientMagicState.spellTalents();
        SpellTalents track = definitions.get(selectedSpell);
        if (track == null) {
            return false;
        }
        PanelLayout.Rect trackRect = layout.talentTrack();
        int levelCount = track.levels().size();
        for (int levelIndex = 0; levelIndex < levelCount; levelIndex++) {
            int levelNumber = levelIndex + 1;
            int colCenterX = colCenterX(trackRect, levelCount, levelIndex);
            List<SpellTalents.Option> options = track.levels().get(levelIndex).options();
            int half = PanelTheme.talentNodeDrawnSize(levelNumber, layout.nodeSize()) / 2;
            for (int optionIndex = 0; optionIndex < options.size(); optionIndex++) {
                SpellTalents.Option option = options.get(optionIndex);
                int nodeCenterY = nodeCenterY(trackRect, options.size(), optionIndex);
                TalentProgress.OptionState state = TalentProgress.stateOf(selectedSpell, levelNumber, option.id(), data, definitions);
                if (event.x() >= colCenterX - half && event.x() <= colCenterX + half
                        && event.y() >= nodeCenterY - half && event.y() <= nodeCenterY + half) {
                    if (state == TalentProgress.OptionState.AVAILABLE) {
                        ClientPacketDistributor.sendToServer(new UnlockSpellTalentPayload(selectedSpell, levelNumber, option.id()));
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F));
                    }
                    return true;
                }
            }
        }

        int nextLevel = spentOnSpell + 1;
        if (nextLevel <= levelCount) {
            List<SpellTalents.Option> nextOptions = track.level(nextLevel).options();
            List<PanelLayout.Rect> rects = cardRects(layout.talentCards(), nextOptions.size(), layout.compactCards());
            for (int index = 0; index < nextOptions.size(); index++) {
                if (rects.get(index).containsPoint(event.x(), event.y())) {
                    SpellTalents.Option option = nextOptions.get(index);
                    TalentProgress.OptionState state = TalentProgress.stateOf(selectedSpell, nextLevel, option.id(), data, definitions);
                    if (state == TalentProgress.OptionState.AVAILABLE) {
                        ClientPacketDistributor.sendToServer(new UnlockSpellTalentPayload(selectedSpell, nextLevel, option.id()));
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F));
                    }
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY, PanelLayout layout) {
        return listPane.handleScroll(scrollY, layout, ClientMagicState.data().learnedSpells());
    }

    @Override
    public void onDeactivated() {
        confirmingResetSpell = null;
    }

    /** Computes before -> after stat displays for one talent option under current talents and attributes. */
    public static List<StatComparison> statComparisons(
            Identifier spellId,
            Spell spell,
            SpellTalents.Option option,
            MagicData data,
            AttributeFactors factors,
            Map<Identifier, SpellTalents> definitions) {
        return statComparisons(spellId, spell, option, data, factors, definitions, Optional.empty());
    }

    /** Computes before -> after stat displays including an optional main-hand wand affix. */
    public static List<StatComparison> statComparisons(
            Identifier spellId,
            Spell spell,
            SpellTalents.Option option,
            MagicData data,
            AttributeFactors factors,
            Map<Identifier, SpellTalents> definitions,
            Optional<WandAffix> affix) {
        if (option.stats().isEmpty()) {
            return List.of();
        }
        SpellTalents track = definitions.get(spellId);
        int optionLevel = findOptionLevel(track, option.id());
        List<StatModifier> beforeModifiers = new ArrayList<>();
        if (track != null) {
            List<String> chosen = data.talentsFor(spellId);
            int limit = Math.min(chosen.size(), track.levels().size());
            for (int index = 0; index < limit; index++) {
                int levelNumber = index + 1;
                if (levelNumber == optionLevel) {
                    continue;
                }
                track.option(levelNumber, chosen.get(index))
                        .ifPresent(selected -> beforeModifiers.addAll(selected.stats()));
            }
        }
        List<StatModifier> afterModifiers = new ArrayList<>(beforeModifiers.size() + option.stats().size());
        afterModifiers.addAll(beforeModifiers);
        afterModifiers.addAll(option.stats());

        if (affix.isPresent()) {
            Set<Identifier> baseTags = TalentProgress.effectiveTags(data, spellId, spell, definitions);
            if (affix.get().appliesTo(baseTags)) {
                beforeModifiers.addAll(affix.get().modifiers());
            }
            Set<Identifier> afterTags = new java.util.LinkedHashSet<>(baseTags);
            afterTags.addAll(option.tags());
            if (affix.get().appliesTo(afterTags)) {
                afterModifiers.addAll(affix.get().modifiers());
            }
        }

        SpellValues base = MagicCore.SPELL_CONFIG.values(spellId, spell);
        SpellValues beforeValues = base.resolve(beforeModifiers, factors);
        SpellValues afterValues = base.resolve(afterModifiers, factors);

        Map<Identifier, SpellStat> touchedStats = new LinkedHashMap<>();
        for (StatModifier modifier : option.stats()) {
            if (base.declares(modifier.stat())) {
                touchedStats.putIfAbsent(modifier.stat(), resolveStat(spell, modifier.stat()));
            }
        }
        List<StatComparison> comparisons = new ArrayList<>(touchedStats.size());
        for (SpellStat stat : touchedStats.values()) {
            String beforeText = ClientMagicState.formatStatValue(stat, beforeValues.get(stat));
            String afterText = ClientMagicState.formatStatValue(stat, afterValues.get(stat));
            comparisons.add(new StatComparison(stat, beforeText, afterText));
        }
        return List.copyOf(comparisons);
    }

    public static Component formatStatComparison(StatComparison comparison) {
        SpellStat stat = comparison.stat();
        Component beforeComp = formatStatUnitValue(stat, comparison.beforeText());
        Component afterComp = formatStatUnitValue(stat, comparison.afterText());
        return Component.translatable(stat.translationKey())
                .append(" ")
                .append(beforeComp)
                .append(" → ")
                .append(afterComp);
    }

    /** Formats one {@link StatModifier} into a player-facing line, matching {@link Spell} stat units. */
    public static Component formatStatModifier(@Nullable Spell spell, StatModifier modifier) {
        SpellStat stat = resolveStat(spell, modifier.stat());
        MutableComponent statName = Component.translatable(stat.translationKey());
        if (Math.abs(modifier.add()) > 1e-9) {
            boolean percentStat = stat.format() == SpellStat.Format.PERCENT;
            double amount = percentStat && !stat.id().equals(SpellStat.POWER.id())
                    ? modifier.add() * 100.0
                    : modifier.add();
            String sign = amount >= 0.0 ? "+" : "-";
            String number = sign + ClientMagicState.formatNumber(Math.abs(amount));
            Component valueText = switch (stat.format()) {
                case SECONDS -> Component.translatable("screen.tcmagic.unit.seconds", number);
                case BLOCKS -> Component.translatable("screen.tcmagic.unit.blocks", number);
                case PERCENT -> Component.translatable("screen.tcmagic.unit.percent", number);
                case COUNT -> Component.translatable("screen.tcmagic.unit.count", number);
                case NUMBER -> Component.literal(number);
            };
            return statName.append(" ").append(valueText);
        }
        double pct = modifier.multiply() * 100.0;
        String sign = pct >= 0.0 ? "+" : "-";
        String pctText = sign + ClientMagicState.formatNumber(Math.abs(pct));
        return statName.append(" ").append(Component.translatable("screen.tcmagic.unit.percent", pctText));
    }

    /** Builds the pure description and tag lines for a talent option (used in UI and unit tests). */
    public static List<Component> optionEffectLines(Identifier spellId, @Nullable Spell spell, SpellTalents.Option option) {
        List<Component> lines = new ArrayList<>();
        for (StatModifier modifier : option.stats()) {
            lines.add(formatStatModifier(spell, modifier));
        }
        if (option.perk().isPresent()) {
            lines.add(Component.translatable(option.descriptionKey(spellId)));
        }
        if (!option.tags().isEmpty()) {
            MutableComponent joined = Component.empty();
            List<Identifier> ordered = SpellTags.ordered(Set.copyOf(option.tags()));
            for (int index = 0; index < ordered.size(); index++) {
                Identifier tagId = ordered.get(index);
                if (index > 0) {
                    joined.append("、");
                }
                joined.append("+").append(Component.translatable("spell_tag." + tagId.getNamespace() + "." + tagId.getPath()));
            }
            lines.add(Component.translatable("screen.tcmagic.talents.tags_added", joined));
        }
        return List.copyOf(lines);
    }

    private static SpellStat resolveStat(@Nullable Spell spell, Identifier statId) {
        if (spell != null) {
            for (SpellStat declared : spell.defaults().stats().keySet()) {
                if (declared.id().equals(statId)) {
                    return declared;
                }
            }
        }
        for (SpellStat known : List.of(
                SpellStat.COOLDOWN, SpellStat.RANGE, SpellStat.DURATION, SpellStat.POWER,
                SpellStat.RADIUS, SpellStat.PROJECTILE_SPEED, SpellStat.DRAG_SPEED,
                SpellStat.HIT_RADIUS, SpellStat.BOUNCES, SpellStat.BOUNCE_DECAY,
                SpellStat.FIRE_INTERVAL, SpellStat.HEAL_RATIO, SpellStat.DIG_SPEED,
                SpellStat.IMPACT_DAMAGE, SpellStat.WET_RADIUS, SpellStat.MIN_REPAIR, SpellStat.PULSE_INTERVAL)) {
            if (known.id().equals(statId)) {
                return known;
            }
        }
        return new SpellStat(statId, SpellStat.Scaling.NONE, SpellStat.Format.NUMBER);
    }

    private static int findOptionLevel(@Nullable SpellTalents track, String optionId) {
        if (track == null) {
            return -1;
        }
        for (int index = 0; index < track.levels().size(); index++) {
            if (track.levels().get(index).option(optionId).isPresent()) {
                return index + 1;
            }
        }
        return -1;
    }

    private static Component formatStatUnitValue(SpellStat stat, String number) {
        return switch (stat.format()) {
            case SECONDS -> Component.translatable("screen.tcmagic.unit.seconds", number);
            case BLOCKS -> Component.translatable("screen.tcmagic.unit.blocks", number);
            case PERCENT -> Component.translatable("screen.tcmagic.unit.percent", number);
            case COUNT -> Component.translatable("screen.tcmagic.unit.count", number);
            case NUMBER -> Component.literal(number);
        };
    }

    private static void drawConnectors(
            GuiGraphicsExtractor graphics,
            PanelLayout.Rect trackRect,
            SpellTalents track,
            Identifier spellId,
            MagicData data) {
        List<String> chosen = data.talentsFor(spellId);
        int levelCount = track.levels().size();
        for (int levelIndex = 0; levelIndex < levelCount; levelIndex++) {
            if (track.levels().get(levelIndex).options().size() == 2) {
                int x = colCenterX(trackRect, levelCount, levelIndex);
                int topY = nodeCenterY(trackRect, 2, 0);
                int bottomY = nodeCenterY(trackRect, 2, 1);
                graphics.verticalLine(x, topY, bottomY, 0xFF2B3550);
            }
        }
        for (int levelIndex = 0; levelIndex < levelCount - 1; levelIndex++) {
            SpellTalents.Level leftLevel = track.levels().get(levelIndex);
            SpellTalents.Level rightLevel = track.levels().get(levelIndex + 1);
            int x1 = colCenterX(trackRect, levelCount, levelIndex);
            int x2 = colCenterX(trackRect, levelCount, levelIndex + 1);
            int midX = (x1 + x2) / 2;
            int yLeft = levelIndex < chosen.size()
                    ? nodeCenterY(trackRect, leftLevel.options().size(), selectedIndex(leftLevel, chosen.get(levelIndex)))
                    : nodeCenterY(trackRect, 1, 0);
            int yRight = levelIndex + 1 < chosen.size()
                    ? nodeCenterY(trackRect, rightLevel.options().size(), selectedIndex(rightLevel, chosen.get(levelIndex + 1)))
                    : nodeCenterY(trackRect, 1, 0);
            int color = levelIndex + 1 < chosen.size() ? 0xFFC9A24A : 0xFF34405E;
            graphics.horizontalLine(x1, midX, yLeft, color);
            if (yLeft != yRight) {
                graphics.verticalLine(midX, Math.min(yLeft, yRight), Math.max(yLeft, yRight), color);
            }
            graphics.horizontalLine(midX, x2, yRight, color);
        }
    }

    private static int selectedIndex(SpellTalents.Level level, String optionId) {
        for (int index = 0; index < level.options().size(); index++) {
            if (level.options().get(index).id().equals(optionId)) {
                return index;
            }
        }
        return 0;
    }

    private static int colCenterX(PanelLayout.Rect trackRect, int levelCount, int levelIndex) {
        int colW = trackRect.width() / Math.max(1, levelCount);
        int trackLeft = trackRect.x() + (trackRect.width() - colW * levelCount) / 2;
        return trackLeft + levelIndex * colW + colW / 2;
    }

    private static int nodeCenterY(PanelLayout.Rect trackRect, int optionCount, int optionIndex) {
        int topPad = 11;
        int usableH = Math.max(24, trackRect.height() - topPad);
        if (optionCount == 1) {
            return trackRect.y() + topPad + usableH / 2;
        }
        return trackRect.y() + topPad + (optionIndex == 0 ? usableH / 4 : usableH * 3 / 4);
    }

    private static List<PanelLayout.Rect> cardRects(PanelLayout.Rect cardsRect, int count, boolean compact) {
        int cardH = compact ? cardsRect.height() : Math.min(126, cardsRect.height());
        int cardY = cardsRect.y() + Math.max(0, (cardsRect.height() - cardH) / 2);
        if (count <= 1) {
            int singleW = Math.min(cardsRect.width(), compact ? 190 : 256);
            int singleX = cardsRect.x() + (cardsRect.width() - singleW) / 2;
            return List.of(new PanelLayout.Rect(singleX, cardY, singleW, cardH));
        }
        int gap = compact ? 6 : 8;
        int cardW = (cardsRect.width() - gap) / 2;
        return List.of(
                new PanelLayout.Rect(cardsRect.x(), cardY, cardW, cardH),
                new PanelLayout.Rect(cardsRect.x() + cardW + gap, cardY, cardW, cardH));
    }

    private static void drawMaxedCard(GuiGraphicsExtractor graphics, Font font, PanelLayout.Rect cardsRect) {
        int w = Math.min(cardsRect.width(), 270);
        int h = Math.min(cardsRect.height(), 76);
        int x = cardsRect.x() + (cardsRect.width() - w) / 2;
        int y = cardsRect.y() + Math.max(0, (cardsRect.height() - h) / 2);
        PanelTheme.drawCard(graphics, x, y, w, h, false, false);
        graphics.centeredText(font, Component.translatable("screen.tcmagic.talents.maxed_title"), x + w / 2, y + 18, PanelTheme.COLOR_GOLD);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 12.0F, y + 36.0F);
        graphics.pose().scale(0.88F, 0.88F);
        graphics.textWithWordWrap(font, Component.translatable("screen.tcmagic.talents.maxed_desc"), 0, 0, Math.round((w - 24) / 0.88F), PanelTheme.COLOR_MUTED, false);
        graphics.pose().popMatrix();
    }

    private static void drawOptionCard(
            GuiGraphicsExtractor graphics,
            Font font,
            PanelLayout.Rect rect,
            boolean compact,
            Identifier spellId,
            @Nullable Spell spell,
            int levelNumber,
            SpellTalents.Option option,
            TalentProgress.OptionState state,
            List<StatComparison> comparisons,
            boolean insufficientPoints,
            boolean cardHovered) {
        boolean lockedLook = state == TalentProgress.OptionState.UNAVAILABLE || state == TalentProgress.OptionState.EXCLUDED;
        PanelTheme.drawCard(graphics, rect.x(), rect.y(), rect.width(), rect.height(), cardHovered && state == TalentProgress.OptionState.AVAILABLE, lockedLook);

        Component title = option.perk().isPresent()
                ? Component.translatable(option.nameKey(spellId))
                : Component.translatable("screen.tcmagic.talents.stat_option", levelNumber);
        int titleColor = switch (state) {
            case SELECTED -> PanelTheme.COLOR_GOLD;
            case AVAILABLE -> PanelTheme.COLOR_CYAN;
            case EXCLUDED -> PanelTheme.COLOR_EXCLUDED;
            case UNAVAILABLE -> insufficientPoints ? 0xFFB8C0D6 : PanelTheme.COLOR_MUTED;
        };
        Identifier iconTex = TalentIcons.resolveOptionTexture(option);
        int x = rect.x();
        int y = rect.y();
        int w = rect.width();
        int h = rect.height();
        int footerY = y + h - 13;

        if (compact) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, iconTex, x + 5, y + 5, 0, 0, 16, 16, 16, 16);
            PanelTheme.drawFittedText(graphics, font, title, x + 24, y + 8, w - 29, titleColor, true);
            int curY = y + 25;
            for (StatComparison comparison : comparisons) {
                if (curY + 10 > footerY - 2) {
                    break;
                }
                PanelTheme.drawFittedText(graphics, font, formatStatComparison(comparison), x + 6, curY, w - 12, PanelTheme.COLOR_TEXT, false);
                curY += 11;
            }
            if (comparisons.isEmpty() && option.perk().isPresent() && curY + 10 <= footerY - 2) {
                PanelTheme.drawFittedText(graphics, font, Component.translatable(option.descriptionKey(spellId)), x + 6, curY, w - 12, PanelTheme.COLOR_TEXT, false);
            }
            drawCardFooter(graphics, font, x, footerY, w, state, insufficientPoints);
            return;
        }

        PanelTheme.IconFrameKind frameKind = switch (state) {
            case SELECTED -> PanelTheme.IconFrameKind.SELECTED;
            case AVAILABLE -> PanelTheme.IconFrameKind.NORMAL;
            case UNAVAILABLE, EXCLUDED -> PanelTheme.IconFrameKind.LOCKED;
        };
        PanelTheme.drawIconFrame(graphics, x + 6, y + 6, frameKind);
        graphics.blit(RenderPipelines.GUI_TEXTURED, iconTex, x + 9, y + 9, 0, 0, 16, 16, 16, 16);

        Component tierLabel = Component.translatable("screen.tcmagic.talents.level_tag", levelNumber);
        PanelTheme.drawFittedText(graphics, font, title, x + 32, y + 7, w - 38, titleColor, true);
        graphics.text(font, tierLabel, x + 32, y + 18, SpellTalents.isKeyNode(levelNumber) ? PanelTheme.COLOR_GOLD : PanelTheme.COLOR_MUTED, false);

        int curY = y + 32;
        for (StatComparison comparison : comparisons) {
            if (curY + 10 > footerY - 2) {
                break;
            }
            PanelTheme.drawFittedText(graphics, font, formatStatComparison(comparison), x + 7, curY, w - 14, PanelTheme.COLOR_CYAN, false);
            curY += 11;
        }
        if (option.perk().isPresent() && curY + 10 <= footerY - 2) {
            Component desc = Component.translatable(option.descriptionKey(spellId));
            float scale = 0.85F;
            int wrapW = Math.max(40, Math.round((w - 14) / scale));
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + 7.0F, curY);
            graphics.pose().scale(scale, scale);
            graphics.textWithWordWrap(font, desc, 0, 0, wrapW, PanelTheme.COLOR_TEXT, false);
            graphics.pose().popMatrix();
            int lines = Math.max(1, font.split(desc, wrapW).size());
            curY += Math.round(lines * 9 * scale) + 3;
        }
        if (!option.tags().isEmpty() && curY + 12 <= footerY - 2) {
            int tagX = x + 7;
            for (Identifier tagId : SpellTags.ordered(Set.copyOf(option.tags()))) {
                Component tagLabel = Component.translatable("spell_tag." + tagId.getNamespace() + "." + tagId.getPath());
                int pillW = Math.max(26, 15 + Math.round(font.width(tagLabel) * 0.8F) + 4);
                if (tagX + pillW > x + w - 6) {
                    break;
                }
                PanelTheme.drawTagPlate(graphics, tagX, curY, pillW);
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        TalentIcons.tagTexture(tagId),
                        tagX + 3, curY + 1,
                        0, 0,
                        9, 9,
                        16, 16,
                        16, 16);
                graphics.pose().pushMatrix();
                graphics.pose().translate(tagX + 13.0F, curY + 2.0F);
                graphics.pose().scale(0.8F, 0.8F);
                graphics.text(font, tagLabel, 0, 0, PanelTheme.COLOR_GREEN, false);
                graphics.pose().popMatrix();
                tagX += pillW + 3;
            }
        }
        drawCardFooter(graphics, font, x, footerY, w, state, insufficientPoints);
    }

    private static void drawCardFooter(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int footerY,
            int width,
            TalentProgress.OptionState state,
            boolean insufficientPoints) {
        Component footer;
        int color;
        if (state == TalentProgress.OptionState.AVAILABLE) {
            footer = Component.translatable("screen.tcmagic.talents.click_card_hint");
            color = PanelTheme.COLOR_GREEN;
        } else if (insufficientPoints && state == TalentProgress.OptionState.UNAVAILABLE) {
            footer = Component.translatable("screen.tcmagic.talents.no_points");
            color = 0xFFFF8888;
        } else if (state == TalentProgress.OptionState.SELECTED) {
            footer = Component.translatable("screen.tcmagic.talents.status.allocated");
            color = PanelTheme.COLOR_GOLD;
        } else if (state == TalentProgress.OptionState.EXCLUDED) {
            footer = Component.translatable("screen.tcmagic.talents.status.excluded");
            color = PanelTheme.COLOR_EXCLUDED;
        } else {
            footer = Component.translatable("screen.tcmagic.talents.status.unavailable");
            color = PanelTheme.COLOR_MUTED;
        }
        PanelTheme.drawFittedText(graphics, font, footer, x + 7, footerY, width - 14, color, false);
    }

    private static List<Component> buildOptionTooltip(
            Identifier spellId,
            @Nullable Spell spell,
            int levelNumber,
            SpellTalents.Option option,
            TalentProgress.OptionState state,
            List<StatComparison> comparisons,
            boolean insufficientPoints) {
        List<Component> lines = new ArrayList<>();
        Component title = option.perk().isPresent()
                ? Component.translatable(option.nameKey(spellId))
                : Component.translatable("screen.tcmagic.talents.stat_option", levelNumber);
        lines.add(title.copy().withStyle(ChatFormatting.GOLD));
        for (StatComparison comparison : comparisons) {
            lines.add(formatStatComparison(comparison).copy().withStyle(ChatFormatting.AQUA));
        }
        if (option.perk().isPresent()) {
            lines.add(Component.translatable(option.descriptionKey(spellId)));
        }
        if (!option.tags().isEmpty()) {
            MutableComponent joined = Component.empty();
            List<Identifier> ordered = SpellTags.ordered(Set.copyOf(option.tags()));
            for (int index = 0; index < ordered.size(); index++) {
                Identifier tagId = ordered.get(index);
                if (index > 0) {
                    joined.append("、");
                }
                joined.append("+").append(Component.translatable("spell_tag." + tagId.getNamespace() + "." + tagId.getPath()));
            }
            lines.add(Component.translatable("screen.tcmagic.talents.tags_added", joined).withStyle(ChatFormatting.GREEN));
        }
        if (insufficientPoints && state == TalentProgress.OptionState.UNAVAILABLE) {
            lines.add(Component.translatable("screen.tcmagic.talents.no_points").withStyle(ChatFormatting.RED));
        } else {
            String statusKey = switch (state) {
                case SELECTED -> "screen.tcmagic.talents.status.allocated";
                case AVAILABLE -> "screen.tcmagic.talents.status.available";
                case EXCLUDED -> "screen.tcmagic.talents.status.excluded";
                case UNAVAILABLE -> "screen.tcmagic.talents.status.unavailable";
            };
            lines.add(Component.translatable(statusKey).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private void drawResetFooter(
            GuiGraphicsExtractor graphics,
            Font font,
            int bodyRight,
            int bodyBottom,
            Identifier selectedSpell,
            int spentOnSpell,
            int mouseX,
            int mouseY) {
        int btnY = bodyBottom - BTN_H;
        int xpCost = Math.max(0, MagicCore.SPELL_CONFIG.resetXpLevels());
        boolean enabled = spentOnSpell > 0;
        if (confirmingResetSpell != null && confirmingResetSpell.equals(selectedSpell)) {
            int cancelX = bodyRight - CANCEL_W;
            int confirmX = cancelX - 4 - CONFIRM_W;
            boolean hoverConfirm = mouseX >= confirmX && mouseX < confirmX + CONFIRM_W && mouseY >= btnY && mouseY < btnY + BTN_H;
            boolean hoverCancel = mouseX >= cancelX && mouseX < cancelX + CANCEL_W && mouseY >= btnY && mouseY < btnY + BTN_H;
            PanelTheme.drawButton(graphics, confirmX, btnY, CONFIRM_W, BTN_H,
                    hoverConfirm ? PanelTheme.ButtonState.HOVERED : PanelTheme.ButtonState.IDLE, 0xFFFFB0B0);
            PanelTheme.drawFittedCenteredText(graphics, font, Component.translatable("screen.tcmagic.talents.reset_confirm"),
                    confirmX + CONFIRM_W / 2, btnY + 4, CONFIRM_W - 6, 0xFFFFD0D0);

            PanelTheme.drawButton(graphics, cancelX, btnY, CANCEL_W, BTN_H,
                    hoverCancel ? PanelTheme.ButtonState.HOVERED : PanelTheme.ButtonState.IDLE, -1);
            PanelTheme.drawFittedCenteredText(graphics, font, Component.translatable("screen.tcmagic.talents.reset_cancel"),
                    cancelX + CANCEL_W / 2, btnY + 4, CANCEL_W - 6, PanelTheme.COLOR_TEXT);
            if (xpCost > 0) {
                Component costText = Component.translatable("screen.tcmagic.talents.reset_cost", xpCost);
                graphics.text(font, costText, confirmX - 6 - font.width(costText), btnY + 4, PanelTheme.COLOR_GOLD, false);
            }
            return;
        }

        int resetX = bodyRight - RESET_W;
        boolean hovered = enabled && mouseX >= resetX && mouseX < resetX + RESET_W && mouseY >= btnY && mouseY < btnY + BTN_H;
        PanelTheme.drawButton(graphics, resetX, btnY, RESET_W, BTN_H,
                hovered ? PanelTheme.ButtonState.HOVERED : PanelTheme.ButtonState.IDLE,
                enabled ? -1 : 0x88666677);
        PanelTheme.drawFittedCenteredText(graphics, font, Component.translatable("screen.tcmagic.talents.reset"),
                resetX + RESET_W / 2, btnY + 4, RESET_W - 6,
                enabled ? PanelTheme.COLOR_TEXT : PanelTheme.COLOR_MUTED);
        if (xpCost > 0) {
            Component costText = Component.translatable("screen.tcmagic.talents.reset_cost", xpCost);
            graphics.text(font, costText, resetX - 6 - font.width(costText), btnY + 4,
                    enabled ? PanelTheme.COLOR_MUTED : 0xFF565E73, false);
        }
    }

    private boolean handleResetClick(double mouseX, double mouseY, int bodyRight, int bodyBottom, Identifier selectedSpell, int spentOnSpell) {
        int btnY = bodyBottom - BTN_H;
        if (mouseY < btnY || mouseY >= btnY + BTN_H) {
            return false;
        }
        if (confirmingResetSpell != null && confirmingResetSpell.equals(selectedSpell)) {
            int cancelX = bodyRight - CANCEL_W;
            int confirmX = cancelX - 4 - CONFIRM_W;
            if (mouseX >= confirmX && mouseX < confirmX + CONFIRM_W) {
                ClientPacketDistributor.sendToServer(new ResetSpellTalentsPayload(selectedSpell));
                confirmingResetSpell = null;
                PanelTheme.playClick();
                return true;
            }
            if (mouseX >= cancelX && mouseX < cancelX + CANCEL_W) {
                confirmingResetSpell = null;
                PanelTheme.playClick();
                return true;
            }
            return false;
        }
        if (spentOnSpell <= 0) {
            return false;
        }
        int resetX = bodyRight - RESET_W;
        if (mouseX >= resetX && mouseX < resetX + RESET_W) {
            confirmingResetSpell = selectedSpell;
            PanelTheme.playClick();
            return true;
        }
        return false;
    }
}
