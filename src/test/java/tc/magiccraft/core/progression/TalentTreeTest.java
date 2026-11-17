package tc.magiccraft.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;

class TalentTreeTest {
    private static final Set<Identifier> KNOWN_ATTRIBUTES = Set.of(
            TcMagic.id("spell_power"),
            TcMagic.id("cooldown_reduction"),
            TcMagic.id("cast_range"),
            TcMagic.id("proficiency_gain"));

    @Test
    void defaultTalentTreeHasFifteenToTwentyNodesAndCoversAllAttributes() throws IOException {
        try (InputStream stream = TalentTreeTest.class.getResourceAsStream("/data/tcmagic/talent_trees/default.json")) {
            assertTrue(stream != null, "missing default.json");
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                DataResult<TalentTree> parsed = TalentTree.parseAndValidate(json, KNOWN_ATTRIBUTES::contains);
                assertTrue(parsed.isSuccess(), () -> parsed.error().map(DataResult.Error::message).orElse(""));

                TalentTree tree = parsed.getOrThrow();
                assertTrue(tree.nodes().size() >= 15 && tree.nodes().size() <= 20,
                        "expected 15..20 nodes, got " + tree.nodes().size());

                Set<Identifier> coveredAttributes = new HashSet<>();
                for (TalentNode node : tree.nodes()) {
                    for (TalentNode.ModifierSpec spec : node.modifiers()) {
                        coveredAttributes.add(spec.attribute());
                    }
                }
                assertEquals(KNOWN_ATTRIBUTES, coveredAttributes);

                ByteBuf buf = Unpooled.buffer();
                TalentTree.STREAM_CODEC.encode(buf, tree);
                TalentTree decoded = TalentTree.STREAM_CODEC.decode(buf);
                assertEquals(0, buf.readableBytes());
                assertEquals(tree, decoded);
            }
        }
    }

    @Test
    void documentationExampleJsonLoadsCleanly() throws IOException {
        String doc = Files.readString(Path.of(System.getProperty("tcmagic.projectDir"), "docs", "talent-tree-format.md"));
        Matcher matcher = Pattern.compile("```json\\s*(\\{.*?})\\s*```", Pattern.DOTALL).matcher(doc);
        assertTrue(matcher.find(), "example JSON block missing in docs/talent-tree-format.md");

        JsonElement json = JsonParser.parseString(matcher.group(1));
        DataResult<TalentTree> parsed = TalentTree.parseAndValidate(json, KNOWN_ATTRIBUTES::contains);
        assertTrue(parsed.isSuccess(), () -> parsed.error().map(DataResult.Error::message).orElse(""));
        assertEquals(2, parsed.getOrThrow().nodes().size());
    }

    @Test
    void rejectsInvalidDefinitionsWithoutThrowing() {
        assertRejected("{\"nodes\": []}");
        assertRejected("""
                {"nodes": [
                  {"id": "tcmagic:a", "name": "A", "x": 0, "y": 0, "prerequisites": ["tcmagic:missing"]}
                ]}""");
        assertRejected("""
                {"nodes": [
                  {"id": "tcmagic:dup", "name": "A", "x": 0, "y": 0},
                  {"id": "tcmagic:dup", "name": "B", "x": 10, "y": 0}
                ]}""");
        assertRejected("""
                {"nodes": [
                  {"id": "tcmagic:a", "name": "A", "x": 0, "y": 0, "prerequisites": ["tcmagic:b"]},
                  {"id": "tcmagic:b", "name": "B", "x": 10, "y": 0, "prerequisites": ["tcmagic:a"]}
                ]}""");
        assertRejected("""
                {"nodes": [
                  {"id": "tcmagic:bad_attr", "name": "A", "x": 0, "y": 0, "modifiers": [
                    {"attribute": "tcmagic:unknown", "amount": 0.1}
                  ]}
                ]}""");
    }

    private static void assertRejected(String rawJson) {
        JsonElement json = JsonParser.parseString(rawJson);
        DataResult<TalentTree> result = TalentTree.parseAndValidate(json, KNOWN_ATTRIBUTES::contains);
        assertFalse(result.isSuccess());
    }
}
