package tc.magiccraft.core.item;

import java.util.List;
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Registered wand core definition supplying innate basic-attack behavior, optional element tag,
 * main-hand attribute bonuses, and model tint colors.
 */
public record WandCore(
        WandBasicAttack basicAttack,
        List<AttributeBonus> attributeBonuses,
        int trimColor,
        int glowColor,
        Optional<Identifier> element) {
    public WandCore {
        attributeBonuses = List.copyOf(attributeBonuses);
    }

    public WandCore(
            WandBasicAttack basicAttack,
            List<AttributeBonus> attributeBonuses,
            int trimColor,
            int glowColor) {
        this(basicAttack, attributeBonuses, trimColor, glowColor, Optional.empty());
    }

    /** Main-hand attribute bonus granted while wielding any wand with this core. */
    public record AttributeBonus(
            Holder<Attribute> attribute,
            double amount,
            AttributeModifier.Operation operation) {
    }
}
