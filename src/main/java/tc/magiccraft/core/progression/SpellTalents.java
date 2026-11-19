package tc.magiccraft.core.progression;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.StatModifier;

/**
 * Ten-level talent track for a single spell, loaded from datapacks and synced to clients.
 */
public record SpellTalents(List<Level> levels) {
    public static final int LEVEL_COUNT = 10;

    public static final Codec<SpellTalents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Level.CODEC.listOf().fieldOf("levels").forGetter(SpellTalents::levels))
            .apply(instance, SpellTalents::new));

    public static final StreamCodec<ByteBuf, SpellTalents> STREAM_CODEC = Level.STREAM_CODEC
            .apply(ByteBufCodecs.list())
            .map(SpellTalents::new, SpellTalents::levels);

    public SpellTalents {
        levels = List.copyOf(levels);
    }

    public Level level(int oneBasedLevel) {
        return levels.get(oneBasedLevel - 1);
    }

    public Optional<Option> option(int oneBasedLevel, String optionId) {
        if (oneBasedLevel < 1 || oneBasedLevel > levels.size()) {
            return Optional.empty();
        }
        return level(oneBasedLevel).option(optionId);
    }

    public static int expectedOptions(int oneBasedLevel) {
        return oneBasedLevel == 2 || oneBasedLevel == 5 || oneBasedLevel == 8 ? 1 : 2;
    }

    public static boolean isKeyNode(int oneBasedLevel) {
        return oneBasedLevel == 3 || oneBasedLevel == 6 || oneBasedLevel == 10;
    }

    public static DataResult<SpellTalents> parseAndValidate(JsonElement json, Spell spell) {
        return parseAndValidate(json, spell.defaults()::declares, spell.perks()::contains, SpellTags::exists);
    }

    /**
     * Parses and validates a talent definition using custom existence predicates so unit tests can
     * check validation rules directly.
     */
    public static DataResult<SpellTalents> parseAndValidate(
            JsonElement json,
            Predicate<Identifier> statDeclared,
            Predicate<Identifier> perkDeclared,
            Predicate<Identifier> tagRegistered) {
        DataResult<SpellTalents> parsed = CODEC.parse(JsonOps.INSTANCE, json);
        if (parsed.error().isPresent()) {
            return DataResult.error(() -> parsed.error().get().message());
        }
        return parsed.getOrThrow().validate(statDeclared, perkDeclared, tagRegistered);
    }

    public DataResult<SpellTalents> validate(Spell spell) {
        return validate(spell.defaults()::declares, spell.perks()::contains, SpellTags::exists);
    }

    public DataResult<SpellTalents> validate(
            Predicate<Identifier> statDeclared,
            Predicate<Identifier> perkDeclared,
            Predicate<Identifier> tagRegistered) {
        if (levels.size() != LEVEL_COUNT) {
            return DataResult.error(() -> "Spell talents must declare exactly " + LEVEL_COUNT + " levels, got " + levels.size());
        }
        Set<String> seenOptionIds = new HashSet<>();
        for (int index = 0; index < levels.size(); index++) {
            int levelNumber = index + 1;
            Level level = levels.get(index);
            int expected = expectedOptions(levelNumber);
            if (level.options().size() != expected) {
                return DataResult.error(() -> "Level " + levelNumber + " must declare exactly "
                        + expected + " option(s), got " + level.options().size());
            }
            for (Option option : level.options()) {
                if (option.id().isBlank()) {
                    return DataResult.error(() -> "Level " + levelNumber + " contains a blank option id");
                }
                if (!seenOptionIds.add(option.id())) {
                    return DataResult.error(() -> "Duplicate talent option id: " + option.id());
                }
                DataResult<SpellTalents> optionError = validateOption(levelNumber, option, statDeclared, perkDeclared, tagRegistered);
                if (optionError != null) {
                    return optionError;
                }
            }
        }
        return DataResult.success(this);
    }

    private DataResult<SpellTalents> validateOption(
            int levelNumber,
            Option option,
            Predicate<Identifier> statDeclared,
            Predicate<Identifier> perkDeclared,
            Predicate<Identifier> tagRegistered) {
        for (StatModifier modifier : option.stats()) {
            if (!Double.isFinite(modifier.add()) || !Double.isFinite(modifier.multiply())) {
                return DataResult.error(() -> "Option " + option.id() + " at level " + levelNumber + " has non-finite stat modifier");
            }
            if (!statDeclared.test(modifier.stat())) {
                return DataResult.error(() -> "Option " + option.id() + " references undeclared stat " + modifier.stat());
            }
        }
        if (option.perk().isPresent() && !perkDeclared.test(option.perk().get())) {
            return DataResult.error(() -> "Option " + option.id() + " references undeclared perk " + option.perk().get());
        }
        for (Identifier tag : option.tags()) {
            if (!tagRegistered.test(tag)) {
                return DataResult.error(() -> "Option " + option.id() + " references unknown tag " + tag);
            }
        }
        return null;
    }

    public record Level(List<Option> options) {
        public static final Codec<Level> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Option.CODEC.listOf().fieldOf("options").forGetter(Level::options))
                .apply(instance, Level::new));

        public static final StreamCodec<ByteBuf, Level> STREAM_CODEC = Option.STREAM_CODEC
                .apply(ByteBufCodecs.list())
                .map(Level::new, Level::options);

        public Level {
            options = List.copyOf(options);
        }

        public Optional<Option> option(String optionId) {
            return options.stream().filter(option -> option.id().equals(optionId)).findFirst();
        }
    }

    public record Option(
            String id,
            List<StatModifier> stats,
            Optional<Identifier> perk,
            List<Identifier> tags,
            Optional<Identifier> icon) {
        public Option(
                String id,
                List<StatModifier> stats,
                Optional<Identifier> perk,
                List<Identifier> tags) {
            this(id, stats, perk, tags, Optional.empty());
        }

        public static final Codec<Option> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("id").forGetter(Option::id),
                StatModifier.CODEC.listOf().optionalFieldOf("stats", List.of()).forGetter(Option::stats),
                Identifier.CODEC.optionalFieldOf("perk").forGetter(Option::perk),
                Identifier.CODEC.listOf().optionalFieldOf("tags", List.of()).forGetter(Option::tags),
                Identifier.CODEC.optionalFieldOf("icon").forGetter(Option::icon))
                .apply(instance, Option::new));

        public static final StreamCodec<ByteBuf, Option> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Option::id,
                StatModifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Option::stats,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), Option::perk,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Option::tags,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), Option::icon,
                Option::new);

        public Option {
            stats = List.copyOf(stats);
            tags = List.copyOf(tags);
        }

        public String nameKey(Identifier spellId) {
            return "talent." + spellId.getNamespace() + "." + spellId.getPath() + "." + id;
        }

        public String descriptionKey(Identifier spellId) {
            return nameKey(spellId) + ".desc";
        }
    }
}
