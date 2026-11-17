package tc.magiccraft.core;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.entity.SpellBolt;

public final class MagicEntities {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(TcMagic.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<SpellBolt>> SPELL_BOLT = ENTITIES.registerEntityType(
            "spell_bolt", SpellBolt::new, MobCategory.MISC,
            builder -> builder.sized(0.25F, 0.25F).noSave().noSummon().clientTrackingRange(6).updateInterval(1));

    private MagicEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
    }
}
