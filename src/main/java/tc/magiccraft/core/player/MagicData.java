package tc.magiccraft.core.player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Everything the magic system remembers about one player. Immutable: every change produces a new
 * instance, which is stored with {@link #update} so the attachment is saved and synced as a whole.
 */
public record MagicData(
        List<Identifier> learnedSpells,
        Optional<Identifier> selectedSpell,
        Optional<Identifier> leftSpell,
        List<Optional<Identifier>> hotbarSpells,
        Map<Identifier, Long> cooldownEnds,
        Map<Identifier, Integer> cooldownDurations,
        int level,
        int proficiency,
        Map<Identifier, List<String>> spellTalents,
        Optional<GlobalPos> lightPos,
        int bonusTalentPoints) {
    public static final List<Optional<Identifier>> EMPTY_HOTBAR = Collections.nCopies(SpellSlot.HOTBAR_COUNT, Optional.empty());
    public static final MagicData EMPTY = new MagicData(
            List.of(),
            Optional.empty(),
            Optional.empty(),
            EMPTY_HOTBAR,
            Map.of(),
            Map.of(),
            1,
            0,
            Map.of(),
            Optional.empty(),
            0);

    private static final Codec<Optional<Identifier>> OPTIONAL_SPELL_CODEC = Codec.STRING.xmap(
            value -> value.isEmpty() ? Optional.empty() : Optional.of(Identifier.parse(value)),
            spell -> spell.map(Identifier::toString).orElse(""));

    public static final MapCodec<MagicData> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.listOf().optionalFieldOf("learned_spells", List.of()).forGetter(MagicData::learnedSpells),
            Identifier.CODEC.optionalFieldOf("selected_spell").forGetter(MagicData::selectedSpell),
            Identifier.CODEC.optionalFieldOf("left_spell").forGetter(MagicData::leftSpell),
            OPTIONAL_SPELL_CODEC.listOf().optionalFieldOf("hotbar_spells", EMPTY_HOTBAR).forGetter(MagicData::hotbarSpells),
            Codec.unboundedMap(Identifier.CODEC, Codec.LONG).optionalFieldOf("cooldown_ends", Map.of()).forGetter(MagicData::cooldownEnds),
            Codec.unboundedMap(Identifier.CODEC, Codec.INT).optionalFieldOf("cooldown_durations", Map.of()).forGetter(MagicData::cooldownDurations),
            Codec.INT.optionalFieldOf("level", 1).forGetter(MagicData::level),
            Codec.INT.optionalFieldOf("proficiency", 0).forGetter(MagicData::proficiency),
            Codec.unboundedMap(Identifier.CODEC, Codec.STRING.listOf()).optionalFieldOf("spell_talents", Map.of()).forGetter(MagicData::spellTalents),
            GlobalPos.CODEC.optionalFieldOf("light_pos").forGetter(MagicData::lightPos),
            Codec.INT.optionalFieldOf("bonus_talent_points", 0).forGetter(MagicData::bonusTalentPoints))
            .apply(instance, MagicData::new));

    public static final StreamCodec<ByteBuf, MagicData> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), MagicData::learnedSpells,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), MagicData::selectedSpell,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), MagicData::leftSpell,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC).apply(ByteBufCodecs.list()), MagicData::hotbarSpells,
            ByteBufCodecs.<ByteBuf, Identifier, Long, Map<Identifier, Long>>map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_LONG), MagicData::cooldownEnds,
            ByteBufCodecs.<ByteBuf, Identifier, Integer, Map<Identifier, Integer>>map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT), MagicData::cooldownDurations,
            ByteBufCodecs.VAR_INT, MagicData::level,
            ByteBufCodecs.VAR_INT, MagicData::proficiency,
            ByteBufCodecs.<ByteBuf, Identifier, List<String>, Map<Identifier, List<String>>>map(
                    HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())), MagicData::spellTalents,
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC), MagicData::lightPos,
            ByteBufCodecs.VAR_INT, MagicData::bonusTalentPoints,
            MagicData::new);

    public MagicData {
        learnedSpells = List.copyOf(learnedSpells);
        hotbarSpells = normalizeHotbar(hotbarSpells);
        cooldownEnds = Map.copyOf(cooldownEnds);
        cooldownDurations = Map.copyOf(cooldownDurations);
        spellTalents = normalizeSpellTalents(spellTalents);
        bonusTalentPoints = Math.max(0, bonusTalentPoints);
    }

    public MagicData(
            List<Identifier> learnedSpells,
            Optional<Identifier> selectedSpell,
            Optional<Identifier> leftSpell,
            List<Optional<Identifier>> hotbarSpells,
            Map<Identifier, Long> cooldownEnds,
            Map<Identifier, Integer> cooldownDurations,
            int level,
            int proficiency,
            Map<Identifier, List<String>> spellTalents,
            Optional<GlobalPos> lightPos) {
        this(learnedSpells, selectedSpell, leftSpell, hotbarSpells, cooldownEnds, cooldownDurations,
                level, proficiency, spellTalents, lightPos, 0);
    }

    private static List<Optional<Identifier>> normalizeHotbar(List<Optional<Identifier>> raw) {
        List<Optional<Identifier>> slots = new ArrayList<>(SpellSlot.HOTBAR_COUNT);
        for (int index = 0; index < SpellSlot.HOTBAR_COUNT; index++) {
            slots.add(index < raw.size() ? raw.get(index) : Optional.empty());
        }
        return List.copyOf(slots);
    }

    private static Map<Identifier, List<String>> normalizeSpellTalents(Map<Identifier, List<String>> raw) {
        Map<Identifier, List<String>> normalized = new LinkedHashMap<>();
        raw.forEach((spell, options) -> {
            if (options != null && !options.isEmpty()) {
                normalized.put(spell, List.copyOf(options));
            }
        });
        return Collections.unmodifiableMap(normalized);
    }

    public static MagicData of(Player player) {
        return player.getData(MagicAttachments.MAGIC_DATA);
    }

    public static MagicData update(ServerPlayer player, UnaryOperator<MagicData> change) {
        MagicData updated = change.apply(of(player));
        player.setData(MagicAttachments.MAGIC_DATA, updated);
        return updated;
    }

    public boolean hasLearned(Identifier spell) {
        return learnedSpells.contains(spell);
    }

    public boolean isOnCooldown(Identifier spell, long gameTime) {
        return cooldownRemaining(spell, gameTime) > 0;
    }

    public long cooldownRemaining(Identifier spell, long gameTime) {
        return Math.max(0, cooldownEnds.getOrDefault(spell, 0L) - gameTime);
    }

    public float cooldownProgress(Identifier spell, long gameTime) {
        long remaining = cooldownRemaining(spell, gameTime);
        if (remaining <= 0) {
            return 0.0F;
        }
        int duration = cooldownDurations.getOrDefault(spell, 0);
        if (duration <= 0) {
            return 1.0F;
        }
        return Math.clamp((float) remaining / duration, 0.0F, 1.0F);
    }

    public Optional<Identifier> spellIn(SpellSlot slot) {
        return switch (slot) {
            case LEFT -> leftSpell;
            case RIGHT -> selectedSpell;
            case HOTBAR_1, HOTBAR_2, HOTBAR_3, HOTBAR_4, HOTBAR_5 -> hotbarSpells.get(slot.hotbarIndex());
        };
    }

    public List<SpellSlot> slotsFor(Identifier spell) {
        List<SpellSlot> slots = new ArrayList<>();
        for (SpellSlot slot : SpellSlot.values()) {
            if (spellIn(slot).filter(spell::equals).isPresent()) {
                slots.add(slot);
            }
        }
        return List.copyOf(slots);
    }

    public List<String> talentsFor(Identifier spell) {
        return spellTalents.getOrDefault(spell, List.of());
    }

    public int unlockedLevels(Identifier spell) {
        return talentsFor(spell).size();
    }

    public MagicData withLearned(Identifier spell) {
        if (hasLearned(spell)) {
            return this;
        }
        List<Identifier> learned = new ArrayList<>(learnedSpells);
        learned.add(spell);
        List<Optional<Identifier>> hotbar = new ArrayList<>(hotbarSpells);
        Optional<Identifier> wrapped = Optional.of(spell);
        if (!hotbar.contains(wrapped)) {
            int emptyIndex = hotbar.indexOf(Optional.empty());
            if (emptyIndex >= 0) {
                hotbar.set(emptyIndex, wrapped);
            }
        }
        return new MagicData(learned, selectedSpell.or(() -> wrapped), leftSpell, hotbar, cooldownEnds, cooldownDurations, level, proficiency, spellTalents, lightPos, bonusTalentPoints);
    }

    public MagicData withForgotten(Identifier spell) {
        if (!hasLearned(spell)) {
            return this;
        }
        List<Identifier> learned = new ArrayList<>(learnedSpells);
        learned.remove(spell);
        Optional<Identifier> selected = selectedSpell.filter(current -> !current.equals(spell));
        Optional<Identifier> left = leftSpell.filter(current -> !current.equals(spell));
        List<Optional<Identifier>> hotbar = hotbarSpells.stream()
                .map(entry -> entry.filter(current -> !current.equals(spell)))
                .toList();
        Map<Identifier, List<String>> updatedTalents = new LinkedHashMap<>(spellTalents);
        updatedTalents.remove(spell);
        return new MagicData(learned, selected, left, hotbar, cooldownEnds, cooldownDurations, level, proficiency, updatedTalents, lightPos, bonusTalentPoints);
    }

    public MagicData withSelected(Optional<Identifier> spell) {
        return new MagicData(learnedSpells, spell, leftSpell, hotbarSpells, cooldownEnds, cooldownDurations, level, proficiency, spellTalents, lightPos, bonusTalentPoints);
    }

    public MagicData withSlot(SpellSlot slot, Optional<Identifier> spell) {
        return switch (slot) {
            case LEFT -> new MagicData(learnedSpells, selectedSpell, spell, hotbarSpells, cooldownEnds, cooldownDurations, level, proficiency, spellTalents, lightPos, bonusTalentPoints);
            case RIGHT -> withSelected(spell);
            case HOTBAR_1, HOTBAR_2, HOTBAR_3, HOTBAR_4, HOTBAR_5 -> {
                List<Optional<Identifier>> updated = new ArrayList<>(hotbarSpells);
                updated.set(slot.hotbarIndex(), spell);
                yield new MagicData(learnedSpells, selectedSpell, leftSpell, updated, cooldownEnds, cooldownDurations, level, proficiency, spellTalents, lightPos, bonusTalentPoints);
            }
        };
    }

    /** Starts a cooldown and drops entries that have already expired. */
    public MagicData withCooldown(Identifier spell, long endGameTime, long gameTime) {
        Map<Identifier, Long> ends = new HashMap<>();
        Map<Identifier, Integer> durations = new HashMap<>();
        cooldownEnds.forEach((id, end) -> {
            if (end > gameTime) {
                ends.put(id, end);
                Integer existingDuration = cooldownDurations.get(id);
                if (existingDuration != null && existingDuration > 0) {
                    durations.put(id, existingDuration);
                }
            }
        });
        if (endGameTime > gameTime) {
            ends.put(spell, endGameTime);
            durations.put(spell, (int) Math.min(Integer.MAX_VALUE, Math.max(1L, endGameTime - gameTime)));
        } else {
            ends.remove(spell);
            durations.remove(spell);
        }
        return new MagicData(learnedSpells, selectedSpell, leftSpell, hotbarSpells, ends, durations, level, proficiency, spellTalents, lightPos, bonusTalentPoints);
    }

    /** Shortens every active cooldown other than {@code excludedSpell} by {@code reduceTicks}. */
    public MagicData withOtherCooldownsReduced(Identifier excludedSpell, int reduceTicks, long gameTime) {
        if (reduceTicks <= 0 || cooldownEnds.isEmpty()) {
            return this;
        }
        Map<Identifier, Long> ends = new HashMap<>();
        Map<Identifier, Integer> durations = new HashMap<>();
        cooldownEnds.forEach((id, end) -> {
            long updatedEnd = id.equals(excludedSpell) ? end : end - reduceTicks;
            if (updatedEnd > gameTime) {
                ends.put(id, updatedEnd);
                Integer existingDuration = cooldownDurations.get(id);
                if (existingDuration != null && existingDuration > 0) {
                    durations.put(id, existingDuration);
                }
            }
        });
        return new MagicData(learnedSpells, selectedSpell, leftSpell, hotbarSpells, ends, durations, level, proficiency, spellTalents, lightPos, bonusTalentPoints);
    }

    public MagicData withProgress(int newLevel, int newProficiency) {
        return new MagicData(learnedSpells, selectedSpell, leftSpell, hotbarSpells, cooldownEnds, cooldownDurations, newLevel, newProficiency, spellTalents, lightPos, bonusTalentPoints);
    }

    public MagicData withSpellTalents(Map<Identifier, List<String>> newSpellTalents) {
        return new MagicData(learnedSpells, selectedSpell, leftSpell, hotbarSpells, cooldownEnds, cooldownDurations, level, proficiency, newSpellTalents, lightPos, bonusTalentPoints);
    }

    public MagicData withSpellTalents(Identifier spell, List<String> selections) {
        Map<Identifier, List<String>> updated = new LinkedHashMap<>(spellTalents);
        if (selections == null || selections.isEmpty()) {
            updated.remove(spell);
        } else {
            updated.put(spell, List.copyOf(selections));
        }
        return withSpellTalents(updated);
    }

    public MagicData withLightPos(Optional<GlobalPos> pos) {
        return new MagicData(learnedSpells, selectedSpell, leftSpell, hotbarSpells, cooldownEnds, cooldownDurations, level, proficiency, spellTalents, pos, bonusTalentPoints);
    }

    public MagicData withBonusTalentPoints(int newBonusTalentPoints) {
        return new MagicData(learnedSpells, selectedSpell, leftSpell, hotbarSpells, cooldownEnds, cooldownDurations, level, proficiency, spellTalents, lightPos, newBonusTalentPoints);
    }
}
