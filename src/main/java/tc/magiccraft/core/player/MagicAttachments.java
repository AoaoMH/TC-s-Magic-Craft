package tc.magiccraft.core.player;

import java.util.function.Supplier;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.effect.SpellMarks;

public final class MagicAttachments {
    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TcMagic.MODID);

    /** Saved with the player, kept through death, and synced only to the owning player's client. */
    public static final Supplier<AttachmentType<MagicData>> MAGIC_DATA = TYPES.register("magic_data",
            () -> AttachmentType.builder(() -> MagicData.EMPTY)
                    .serialize(MagicData.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, MagicData.STREAM_CODEC)
                    .build());

    /** Transient marks applied to entities by spells; intentionally not serialized. */
    public static final Supplier<AttachmentType<SpellMarks>> SPELL_MARKS = TYPES.register("spell_marks",
            () -> AttachmentType.builder(SpellMarks::new).build());

    private MagicAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        TYPES.register(modEventBus);
    }
}
