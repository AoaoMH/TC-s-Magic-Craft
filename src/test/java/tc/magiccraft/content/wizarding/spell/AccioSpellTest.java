package tc.magiccraft.content.wizarding.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import net.minecraft.world.phys.Vec3;

class AccioSpellTest {
    @ParameterizedTest
    @CsvSource({
            "16, 0.5, 0, 12",
            "-3, -2, 4, 5",
            "0, 6, 0, 8",
            "0.5, 0, -0.5, 5",
    })
    void launchedItemArrivesAtTheOffset(double x, double y, double z, int ticks) {
        Vec3 offset = new Vec3(x, y, z);

        Vec3 position = fly(AccioSpell.launchVelocity(offset, ticks), ticks);

        assertEquals(offset.x, position.x, 1.0E-9);
        assertEquals(offset.y, position.y, 1.0E-9);
        assertEquals(offset.z, position.z, 1.0E-9);
    }

    /** Free flight of an item entity, in the order its tick does things: gravity, move, drag. */
    private static Vec3 fly(Vec3 velocity, int ticks) {
        Vec3 position = Vec3.ZERO;
        for (int tick = 0; tick < ticks; tick++) {
            velocity = velocity.add(0.0, -AccioSpell.ITEM_GRAVITY, 0.0);
            position = position.add(velocity);
            velocity = velocity.scale(AccioSpell.ITEM_DRAG);
        }
        return position;
    }
}
