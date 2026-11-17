package tc.magiccraft.gametest;

import java.util.Map;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.spell.CastForm;

final class SmokeGameTests {
    private SmokeGameTests() {
    }

    static void register() {
        TcMagicGameTests.test("smoke/mod_is_loaded", helper -> {
            if (!ModList.get().isLoaded(TcMagic.MODID)) {
                helper.fail("tcmagic is not loaded", BlockPos.ZERO);
            }
            helper.succeed();
        });
        TcMagicGameTests.test("registry/spells_are_found_by_id_with_their_form", helper -> {
            Map<Identifier, CastForm> expected = Map.of(
                    TestSpells.SELF_A, CastForm.SELF,
                    TestSpells.TOGGLE, CastForm.TOGGLE,
                    TestSpells.CHANNEL, CastForm.CHANNEL,
                    TestSpells.BOLT, CastForm.PROJECTILE,
                    TestSpells.RAY, CastForm.RAY);
            expected.forEach((id, form) -> {
                Optional<CastForm> registered = MagicRegistries.SPELLS.get(id).map(holder -> holder.value().form());
                helper.assertValueEqual(registered, Optional.of(form), "form of " + id);
            });
            helper.assertTrue(MagicRegistries.SPELLS.get(TcMagicGameTests.id("no_such_spell")).isEmpty(), "an unknown id finds no spell");
            helper.succeed();
        });
        TcMagicGameTests.test("smoke/world_is_editable", helper -> {
            helper.setBlock(BlockPos.ZERO, Blocks.STONE);
            helper.assertBlockPresent(Blocks.STONE, BlockPos.ZERO);
            helper.succeed();
        });
    }
}
