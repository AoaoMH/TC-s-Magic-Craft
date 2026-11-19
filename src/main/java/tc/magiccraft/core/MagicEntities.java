package tc.magiccraft.core;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.entity.MagicDecoy;
import tc.magiccraft.core.entity.SpellBolt;

public final class MagicEntities {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(TcMagic.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<SpellBolt>> SPELL_BOLT = ENTITIES.registerEntityType(
            "spell_bolt", SpellBolt::new, MobCategory.MISC,
            builder -> builder.sized(0.25F, 0.25F).noSave().noSummon().clientTrackingRange(6).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<MagicDecoy>> MAGIC_DECOY = ENTITIES.registerEntityType(
            "magic_decoy", MagicDecoy::new, MobCategory.MISC,
            builder -> builder.sized(0.6F, 1.8F).noSave().noSummon().clientTrackingRange(8).updateInterval(2));

    private MagicEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        modEventBus.addListener((EntityAttributeCreationEvent event) ->
                event.put(MAGIC_DECOY.get(), MagicDecoy.createAttributes().build()));
    }
}
