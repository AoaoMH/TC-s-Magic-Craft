package tc.magiccraft.core.network;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.progression.SpellTalents;

/** Server to client: syncs every validated per-spell talent track currently loaded on the server. */
public record SyncSpellTalentsPayload(Map<Identifier, SpellTalents> talents) implements CustomPacketPayload {
    public static final Type<SyncSpellTalentsPayload> TYPE = new Type<>(TcMagic.id("sync_spell_talents"));
    public static final StreamCodec<ByteBuf, SyncSpellTalentsPayload> STREAM_CODEC = ByteBufCodecs
            .<ByteBuf, Identifier, SpellTalents, Map<Identifier, SpellTalents>>map(
                    LinkedHashMap::new, Identifier.STREAM_CODEC, SpellTalents.STREAM_CODEC)
            .map(SyncSpellTalentsPayload::new, SyncSpellTalentsPayload::talents);

    public SyncSpellTalentsPayload {
        talents = Collections.unmodifiableMap(new LinkedHashMap<>(talents));
    }

    @Override
    public Type<SyncSpellTalentsPayload> type() {
        return TYPE;
    }
}
