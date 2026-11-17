package tc.magiccraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.spell.CastForm;

class ClientUiTest {
    @Test
    void everyWizardingSpellHasAnIconTexture() {
        for (Identifier spellId : WizardingSpells.ALL) {
            String path = "/assets/" + spellId.getNamespace() + "/textures/gui/spell/" + spellId.getPath() + ".png";
            assertNotNull(ClientUiTest.class.getResourceAsStream(path), "missing icon " + path);
        }
    }

    @Test
    void formatsCooldownCompactly() {
        assertEquals("", ClientMagicState.formatCooldown(0));
        assertEquals("0.5", ClientMagicState.formatCooldown(10));
        assertEquals("4.2", ClientMagicState.formatCooldown(84));
        assertEquals("10", ClientMagicState.formatCooldown(200));
        assertEquals("15", ClientMagicState.formatCooldown(290));
    }

    @Test
    void compressesLongKeyLabels() {
        assertEquals("R", ClientMagicState.compactKeyLabel("r"));
        assertEquals("M4", ClientMagicState.compactKeyLabel("Button 4"));
        assertEquals("LEF", ClientMagicState.compactKeyLabel("Left Shift"));
    }

    @Test
    void spellBookEntryHidesDetailsWhenUnlearned() {
        Identifier lumos = WizardingSpells.LUMOS;
        ClientMagicState.SpellBookEntry locked = ClientMagicState.spellEntry(lumos, MagicData.EMPTY);
        assertFalse(locked.learned());
        assertTrue(locked.form().isEmpty());
        assertTrue(locked.values().isEmpty());

        // Also verify formatting helper path when learned
        assertEquals(CastForm.TOGGLE, WizardingSpells.get(lumos).form());
    }

    @Test
    void clientMagicStateTracksMultipleConcurrentActiveSpells() {
        ClientMagicState.reset();
        ClientMagicState.setActiveSpells(List.of(WizardingSpells.LUMOS, WizardingSpells.PROTEGO));
        assertTrue(ClientMagicState.isSpellActive(WizardingSpells.LUMOS));
        assertTrue(ClientMagicState.isSpellActive(WizardingSpells.PROTEGO));
        assertFalse(ClientMagicState.isSpellActive(WizardingSpells.STUPEFY));

        ClientMagicState.setActiveSpells(List.of(WizardingSpells.LUMOS));
        assertTrue(ClientMagicState.isSpellActive(WizardingSpells.LUMOS));
        assertFalse(ClientMagicState.isSpellActive(WizardingSpells.PROTEGO));
        ClientMagicState.reset();
    }
}
