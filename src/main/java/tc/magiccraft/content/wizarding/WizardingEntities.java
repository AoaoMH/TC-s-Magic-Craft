package tc.magiccraft.content.wizarding;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.creature.BossProjectileEntity;
import tc.magiccraft.content.wizarding.creature.CornishPixieEntity;
import tc.magiccraft.content.wizarding.creature.DementorEntity;
import tc.magiccraft.content.wizarding.creature.NifflerEntity;
import tc.magiccraft.content.wizarding.creature.TrollEntity;
import tc.magiccraft.content.wizarding.creature.UmbralArchmageEntity;
import tc.magiccraft.content.wizarding.item.ScreamingMandrakeEntity;

/** Entities belonging to the wizarding content pack. */
public final class WizardingEntities {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(TcMagic.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<ScreamingMandrakeEntity>> SCREAMING_MANDRAKE =
            ENTITIES.registerEntityType(
                    "screaming_mandrake",
                    ScreamingMandrakeEntity::new,
                    MobCategory.MISC,
                    builder -> builder.sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10));

    public static final DeferredHolder<EntityType<?>, EntityType<CornishPixieEntity>> CORNISH_PIXIE =
            ENTITIES.registerEntityType(
                    "cornish_pixie",
                    CornishPixieEntity::new,
                    MobCategory.MONSTER,
                    builder -> builder.sized(0.5F, 0.6F).clientTrackingRange(8).notInPeaceful());

    public static final DeferredHolder<EntityType<?>, EntityType<NifflerEntity>> NIFFLER =
            ENTITIES.registerEntityType(
                    "niffler",
                    NifflerEntity::new,
                    MobCategory.CREATURE,
                    builder -> builder.sized(0.6F, 0.5F).clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<DementorEntity>> DEMENTOR =
            ENTITIES.registerEntityType(
                    "dementor",
                    DementorEntity::new,
                    MobCategory.MONSTER,
                    builder -> builder.sized(0.7F, 2.4F).clientTrackingRange(8).notInPeaceful());

    public static final DeferredHolder<EntityType<?>, EntityType<BossProjectileEntity>> BOSS_PROJECTILE =
            ENTITIES.registerEntityType(
                    "boss_projectile",
                    BossProjectileEntity::new,
                    MobCategory.MISC,
                    builder -> builder.sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(10));

    public static final DeferredHolder<EntityType<?>, EntityType<TrollEntity>> TROLL =
            ENTITIES.registerEntityType(
                    "troll",
                    TrollEntity::new,
                    MobCategory.MONSTER,
                    builder -> builder.sized(1.8F, 3.6F).clientTrackingRange(10).notInPeaceful());

    public static final DeferredHolder<EntityType<?>, EntityType<UmbralArchmageEntity>> UMBRAL_ARCHMAGE =
            ENTITIES.registerEntityType(
                    "umbral_archmage",
                    UmbralArchmageEntity::new,
                    MobCategory.MONSTER,
                    builder -> builder.sized(0.7F, 2.2F).clientTrackingRange(10).notInPeaceful());

    private WizardingEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        modEventBus.addListener(WizardingEntities::registerAttributes);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(CORNISH_PIXIE.get(), CornishPixieEntity.createAttributes().build());
        event.put(NIFFLER.get(), NifflerEntity.createAttributes().build());
        event.put(DEMENTOR.get(), DementorEntity.createAttributes().build());
        event.put(TROLL.get(), TrollEntity.createAttributes().build());
        event.put(UMBRAL_ARCHMAGE.get(), UmbralArchmageEntity.createAttributes().build());
    }
}
