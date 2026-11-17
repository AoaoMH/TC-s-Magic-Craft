package tc.magiccraft;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;

class TcMagicTest {
    @Test
    void idUsesModNamespace() {
        Identifier id = TcMagic.id("wand");

        assertEquals("tcmagic", id.getNamespace());
        assertEquals("wand", id.getPath());
    }
}
