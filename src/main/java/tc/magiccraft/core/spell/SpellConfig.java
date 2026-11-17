package tc.magiccraft.core.spell;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config holding the tunable numbers of every spell that was {@link #define defined}.
 * Spells without an entry, and all spells while the config is not loaded, use their defaults.
 */
public final class SpellConfig {
    private final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
    private final Map<Identifier, Entry> entries = new HashMap<>();
    private ModConfigSpec spec;

    public void define(Identifier id, SpellValues defaults) {
        if (spec != null) {
            throw new IllegalStateException("Spell config is already built; define " + id + " earlier");
        }
        List<String> path = List.of("spells", id.getNamespace(), id.getPath());
        builder.push(path);
        entries.put(id, new Entry(
                builder.comment("Cooldown in seconds.")
                        .defineInRange("cooldown_seconds", SpellValues.toSeconds(defaults.cooldownTicks()), 0.0, 3600.0),
                builder.comment("Cast distance in blocks.")
                        .defineInRange("range", defaults.range(), 0.0, 128.0),
                builder.comment("Effect duration, or the longest channel time, in seconds.")
                        .defineInRange("duration_seconds", SpellValues.toSeconds(defaults.durationTicks()), 0.0, 3600.0),
                builder.comment("Proficiency granted per successful cast.")
                        .defineInRange("proficiency", defaults.proficiency(), 0, 100000)));
        builder.pop(path.size());
    }

    public ModConfigSpec build() {
        spec = builder.build();
        return spec;
    }

    public SpellValues values(Identifier id, Spell spell) {
        Entry entry = entries.get(id);
        if (entry == null || spec == null || !spec.isLoaded()) {
            return spell.defaults();
        }
        return SpellValues.ofSeconds(entry.cooldownSeconds.get(), entry.range.get(), entry.durationSeconds.get(), entry.proficiency.get());
    }

    public Entry entry(Identifier id) {
        return entries.get(id);
    }

    public record Entry(
            ModConfigSpec.DoubleValue cooldownSeconds,
            ModConfigSpec.DoubleValue range,
            ModConfigSpec.DoubleValue durationSeconds,
            ModConfigSpec.IntValue proficiency) {
    }
}
