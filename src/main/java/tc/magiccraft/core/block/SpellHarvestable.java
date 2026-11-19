package tc.magiccraft.core.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Implemented by blocks that a cutting or gathering spell can harvest without breaking them, the
 * way shears harvest a plant by hand.
 */
public interface SpellHarvestable {
    /**
     * Harvests this block on behalf of {@code caster}.
     *
     * @param directToInventory whether the yield goes straight into the caster's inventory
     * @return whether anything was harvested
     */
    boolean harvestBySpell(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer caster, boolean directToInventory);
}
