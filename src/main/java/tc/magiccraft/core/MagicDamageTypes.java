package tc.magiccraft.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import tc.magiccraft.TcMagic;

/** Custom data-driven damage types shared by spells and wand basic attacks. */
public final class MagicDamageTypes {
    public static final ResourceKey<DamageType> SPELL = key("spell");
    public static final ResourceKey<DamageType> SPELL_FIRE = key("spell_fire");

    private MagicDamageTypes() {
    }

    /** Whether {@code source} originates from one of this mod's spell or basic-attack damage types. */
    public static boolean isSpellDamage(DamageSource source) {
        return source.is(SPELL) || source.is(SPELL_FIRE);
    }

    private static ResourceKey<DamageType> key(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, TcMagic.id(path));
    }
}
