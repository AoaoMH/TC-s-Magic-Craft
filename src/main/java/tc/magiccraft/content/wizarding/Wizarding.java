package tc.magiccraft.content.wizarding;

import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import tc.magiccraft.content.wizarding.creature.WizardingCreatureConfig;
import tc.magiccraft.core.MagicCore;

/** Wires up the wizarding-world content pack. */
public final class Wizarding {
    private Wizarding() {
    }

    public static void register(IEventBus modEventBus) {
        WizardingCreatureConfig.define(MagicCore.SPELL_CONFIG);
        WandCores.register(modEventBus);
        WizardingBlocks.register(modEventBus);
        WizardingEntities.register(modEventBus);
        WizardingItems.register(modEventBus);
        WizardingSpells.register(modEventBus);
        modEventBus.addListener(Wizarding::registerSpawnPlacements);
    }

    private static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                WizardingEntities.CORNISH_PIXIE.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                WizardingEntities.DEMENTOR.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                WizardingEntities.NIFFLER.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
