package tc.magiccraft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import net.minecraft.client.ClientBootstrap;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.CommonHooks;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.core.MagicItems;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.item.WandItem;

public class TcMagicTest {
    private static boolean componentsBound;

    public static synchronized void ensureDefaultComponentsBound() {
        if (componentsBound) {
            return;
        }
        componentsBound = true;
        HolderLookup.Provider vanilla = VanillaRegistries.createLookup();
        CommonHooks.markComponentClassAsValid(
                HolderSet.emptyNamed(vanilla.lookupOrThrow(Registries.DAMAGE_TYPE), DamageTypeTags.IS_FIRE).getClass());
        HolderLookup.Provider withFallbackTags = HolderLookup.Provider.create(
                vanilla.listRegistries().map(TcMagicTest::withFallbackTags));
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
                .build(withFallbackTags)
                .forEach(DataComponentInitializers.PendingComponents::apply);
    }

    public static List<ItemStack> creativeTabItems() {
        ensureDefaultComponentsBound();
        CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(
                FeatureFlags.DEFAULT_FLAGS,
                false,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        CreativeModeTab tab = WizardingItems.TAB.get();
        tab.buildContents(params);
        return List.copyOf(tab.getDisplayItems());
    }

    public static JsonObject loadLanguage(String code) throws IOException {
        String path = "/assets/tcmagic/lang/" + code + ".json";
        try (InputStream stream = TcMagicTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "missing language file " + path);
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    @Test
    void idUsesModNamespace() {
        Identifier id = TcMagic.id("wand");

        assertEquals("tcmagic", id.getNamespace());
        assertEquals("wand", id.getPath());
    }

    @Test
    void creativeTabHas91ItemsWithNamesAndItemModels() throws IOException {
        ClientBootstrap.bootstrap();
        List<ItemStack> items = creativeTabItems();
        assertEquals(91, items.size(), "creative tab should contain exactly 91 items");

        Set<net.minecraft.world.item.Item> affixItems = WizardingItems.AFFIX_WANDS.stream()
                .map(holder -> holder.get())
                .collect(java.util.stream.Collectors.toSet());
        long tieredWands = items.stream()
                .filter(stack -> stack.getItem() instanceof WandItem && !affixItems.contains(stack.getItem()))
                .count();
        long affixWands = items.stream()
                .filter(stack -> affixItems.contains(stack.getItem()))
                .count();
        long blanks = items.stream().filter(stack -> WizardingItems.STAFF_BLANKS.stream().anyMatch(b -> stack.is(b.get()))).count();
        long materials = items.stream().filter(stack -> WizardingItems.MATERIALS.stream().anyMatch(m -> stack.is(m.get()))).count();
        long utilityAndInsight = items.stream().filter(stack ->
                stack.is(WizardingItems.ESSENCE_OF_DITTANY.get())
                        || stack.is(WizardingItems.SCREAMING_MANDRAKE.get())
                        || stack.is(WizardingItems.TROLL_BAIT.get())
                        || stack.is(WizardingItems.ECLIPSE_OFFERING.get())
                        || stack.is(MagicItems.ARCANE_INSIGHT.get())).count();
        long altar = items.stream().filter(stack -> stack.is(WizardingItems.ECLIPSE_ALTAR.get())).count();
        long plantSeeds = items.stream().filter(stack -> WizardingItems.PLANT_SEEDS.stream().anyMatch(s -> stack.is(s.get()))).count();
        long spawnEggs = items.stream().filter(stack -> WizardingItems.SPAWN_EGGS.stream().anyMatch(e -> stack.is(e.get()))).count();
        long spellBooks = items.stream().filter(stack -> stack.is(MagicItems.SPELL_BOOK.get())).count();
        long modSpellCount = MagicRegistries.SPELLS.keySet().stream().filter(id -> id.getNamespace().equals(TcMagic.MODID)).count();

        assertEquals(30L, tieredWands);
        assertEquals(6L, affixWands);
        assertEquals(4L, blanks);
        assertEquals(10L, materials);
        assertEquals(5L, utilityAndInsight);
        assertEquals(1L, altar);
        assertEquals(4L, plantSeeds);
        assertEquals(5L, spawnEggs);
        assertEquals(26L, spellBooks);
        assertEquals(26L, modSpellCount);

        JsonObject english = loadLanguage("en_us");
        JsonObject chinese = loadLanguage("zh_cn");
        Set<Identifier> verifiedModels = new HashSet<>();

        for (ItemStack stack : items) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            assertTrue(english.has(stack.getItem().getDescriptionId()), "en_us missing " + stack.getItem().getDescriptionId());
            assertTrue(chinese.has(stack.getItem().getDescriptionId()), "zh_cn missing " + stack.getItem().getDescriptionId());
            assertComponentTranslated(stack.getHoverName(), english, "en_us", itemId);
            assertComponentTranslated(stack.getHoverName(), chinese, "zh_cn", itemId);

            if (verifiedModels.add(itemId)) {
                String modelPath = "/assets/" + itemId.getNamespace() + "/items/" + itemId.getPath() + ".json";
                try (InputStream stream = TcMagicTest.class.getResourceAsStream(modelPath)) {
                    assertNotNull(stream, "missing item model definition " + modelPath);
                    try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                        JsonElement json = JsonParser.parseReader(reader);
                        DataResult<ClientItem> parsed = ClientItem.CODEC.parse(JsonOps.INSTANCE, json);
                        assertTrue(parsed.isSuccess(), () -> itemId + ": " + parsed.error().map(DataResult.Error::message).orElse(""));
                    }
                }
            }
        }
    }

    private static void assertComponentTranslated(Component component, JsonObject lang, String code, Identifier itemId) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            assertTrue(lang.has(key), code + " missing translation key " + key + " for " + itemId);
            assertFalse(lang.get(key).getAsString().isBlank(), code + " blank translation for " + key);
            for (Object arg : translatable.getArgs()) {
                if (arg instanceof Component sub) {
                    assertComponentTranslated(sub, lang, code, itemId);
                }
            }
        }
        for (Component sibling : component.getSiblings()) {
            assertComponentTranslated(sibling, lang, code, itemId);
        }
    }

    private static <T> HolderLookup.RegistryLookup<T> withFallbackTags(HolderLookup.RegistryLookup<T> parent) {
        return new HolderLookup.RegistryLookup.Delegate<>() {
            @Override
            public HolderLookup.RegistryLookup<T> parent() {
                return parent;
            }

            @Override
            public Optional<HolderSet.Named<T>> get(TagKey<T> id) {
                return parent.get(id).or(() -> Optional.of(HolderSet.emptyNamed(parent, id)));
            }
        };
    }
}
