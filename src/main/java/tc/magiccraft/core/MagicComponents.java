package tc.magiccraft.core;

import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;

public final class MagicComponents {
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TcMagic.MODID);

    /**
     * Present on a wand whose tip is lit. Item model definitions switch on it, and because it lives
     * on the stack it reaches other players with the normal equipment sync.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> LIT = COMPONENTS.registerComponentType(
            "lit", builder -> builder.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).ignoreSwapAnimation());

    /**
     * Which core a wand was made with. Determines innate basic-attack behavior, main-hand core
     * attribute bonuses, and model tint colors.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> WAND_CORE = COMPONENTS.registerComponentType(
            "wand_core", builder -> builder.persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC));

    /** The spell a spell book teaches. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> SPELL = COMPONENTS.registerComponentType(
            "spell", builder -> builder.persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC));

    /** Game time tick at which temporary unbreakability from Reparo's Preserve perk expires. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> PRESERVE_UNTIL = COMPONENTS.registerComponentType(
            "preserve_until", builder -> builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    private MagicComponents() {
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }
}
