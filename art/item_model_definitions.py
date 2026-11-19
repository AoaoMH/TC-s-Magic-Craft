"""Writes the item model definitions that pick colours from data components.

Usage: python art/item_model_definitions.py

Wands and staffs, one file per tier: the tint colours come from the wand core component (tint 0 is
the trim ring, tint 1 the crystals, runes and glowing tip) and the lit or unlit model from the lit
component. Items without a core, or with a core this pack does not know, fall back to plain colours.

Spell book: one flat model whose emblem layer (tint 1) is coloured by the spell it teaches.
"""
import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WAND_TIERS = {
    "novice_wand": "novice_wand",
    "apprentice_staff": "apprentice_staff",
    "runed_staff": "runed_staff",
    "umbral_staff": "umbral_staff",
    "archmage_staff": "archmage_staff",
    "prospector_staff": "prospector_staff",
    "ember_staff": "ember_staff",
    "frostwhisper_staff": "frostwhisper_staff",
    "trollbone_staff": "trollbone_staff",
    "eclipse_staff": "eclipse_staff",
    "elder_wand": "elder_wand",
}
STAFF_BLANKS = {
    "apprentice_staff_blank": "apprentice_staff",
    "runed_staff_blank": "runed_staff",
    "umbral_staff_blank": "umbral_staff",
    "archmage_staff_blank": "archmage_staff",
}
BLANK_TINTS = (0x7A7F88, 0xA6ACB6)
CORES = {
    "tcmagic:phoenix_feather": (0xC8322E, 0xFFAA2A),
    "tcmagic:unicorn_hair": (0xD9DEE8, 0x7CE8FF),
    "tcmagic:dragon_heartstring": (0x6B3FA0, 0xD55CFF),
    "tcmagic:thestral_tail_hair": (0x9CA7B8, 0xE2ECFF),
    "tcmagic:thunderbird_tail_feather": (0xD49B27, 0xFFE36E),
    "tcmagic:troll_whisker": (0x7A5C32, 0xC99B4E),
}
NO_CORE = (0x8A8F98, 0x9FE2FF)
SPELLS = {
    "tcmagic:lumos": 0xFFE27A,
    "tcmagic:wingardium_leviosa": 0xB9A7FF,
    "tcmagic:expelliarmus": 0xFF7A3D,
    "tcmagic:stupefy": 0xE0282E,
    "tcmagic:protego": 0x7FD4FF,
    "tcmagic:accio": 0x6FE0A0,
    "tcmagic:incendio": 0xFF6B2B,
    "tcmagic:glacius": 0x8BE9FF,
    "tcmagic:bombarda": 0xFF4326,
    "tcmagic:diffindo": 0xCBE2EC,
    "tcmagic:depulso": 0x5C9EFF,
    "tcmagic:episkey": 0xF78BA5,
    "tcmagic:arresto_momentum": 0x9EF5DF,
    "tcmagic:apparate": 0x8C5EFF,
    "tcmagic:defodio": 0xC68B4B,
    "tcmagic:aguamenti": 0x35B6FF,
    "tcmagic:herbivicus": 0x67DA5B,
    "tcmagic:reparo": 0xE6C25A,
    "tcmagic:chain_lightning": 0x42F2FF,
    "tcmagic:arcane_missiles": 0xBD6BFF,
    "tcmagic:life_drain": 0xBA2649,
    "tcmagic:swiftness": 0x6EF7C8,
    "tcmagic:stone_skin": 0x9E978B,
    "tcmagic:ore_sense": 0xFFD24C,
    "tcmagic:smelt": 0xF27D35,
    "tcmagic:conjure_stone": 0x899CAE,
}
NO_SPELL = 0x9A9A9A
UNTINTED = 0xFFFFFF
PLAIN_ITEMS = [
    "arcane_insight",
    "moondew_drop",
    "dittany_leaf",
    "mandrake_root",
    "tentacula_leaf",
    "pixie_wing",
    "moonstone",
    "dementor_shroud",
    "troll_tusk",
    "troll_whisker",
    "eclipse_core",
    "essence_of_dittany",
    "screaming_mandrake",
    "mandrake_seedling",
    "dittany",
    "tentacula_seeds",
    "moondew",
    "cornish_pixie_spawn_egg",
    "niffler_spawn_egg",
    "dementor_spawn_egg",
    "troll_bait",
    "eclipse_offering",
    "eclipse_altar",
    "troll_spawn_egg",
    "umbral_archmage_spawn_egg",
]
OUTPUT = ROOT / "src/main/resources/assets/tcmagic/items"
CONTENT_DIR = ROOT / "src/main/java/tc/magiccraft/content"


def tint(color):
    return {"type": "minecraft:constant", "value": color}


def by_component(component, cases, fallback):
    return {
        "model": {
            "type": "minecraft:select",
            "property": "minecraft:component",
            "component": component,
            "cases": [{"when": value, "model": model} for value, model in cases.items()],
            "fallback": fallback,
        }
    }


def wand(model_name, trim, glow):
    return {
        "type": "minecraft:condition",
        "property": "minecraft:has_component",
        "component": "tcmagic:lit",
        "on_false": {"type": "minecraft:model", "model": f"tcmagic:item/{model_name}", "tints": [tint(trim), tint(glow)]},
        "on_true": {"type": "minecraft:model", "model": f"tcmagic:item/{model_name}_lit", "tints": [tint(trim), tint(glow)]},
    }


def spell_book(emblem):
    return {"type": "minecraft:model", "model": "tcmagic:item/spell_book", "tints": [tint(UNTINTED), tint(emblem)]}


def staff_blank(model_name):
    return {"model": {"type": "minecraft:model", "model": f"tcmagic:item/{model_name}", "tints": [tint(BLANK_TINTS[0]), tint(BLANK_TINTS[1])]}}


def plain_item(item_name):
    return {"model": {"type": "minecraft:model", "model": f"tcmagic:item/{item_name}"}}


def write(name, definition):
    (OUTPUT / f"{name}.json").write_text(json.dumps(definition, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"wrote {name}.json")


def discover_registered_spells():
    found = []
    for path in sorted(CONTENT_DIR.rglob("*Spells.java")):
        text = path.read_text(encoding="utf-8")
        for match in re.finditer(r'\badd\(\s*"([a-z0-9_]+)"', text):
            spell_id = f"tcmagic:{match.group(1)}"
            if spell_id not in found:
                found.append(spell_id)
    return found


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--all-spells", action="store_true", help="Emit all configured spell book cases regardless of Java registration.")
    args = parser.parse_args()

    for item_name, model_name in WAND_TIERS.items():
        write(item_name, by_component("tcmagic:wand_core", {core: wand(model_name, *colors) for core, colors in CORES.items()}, wand(model_name, *NO_CORE)))

    for item_name, model_name in STAFF_BLANKS.items():
        write(item_name, staff_blank(model_name))

    active_spell_ids = list(SPELLS) if args.all_spells else discover_registered_spells()
    missing = [spell_id for spell_id in active_spell_ids if spell_id not in SPELLS]
    if missing:
        raise SystemExit(f"Missing spell book emblem colours for: {', '.join(missing)}")
    active_spells = {spell_id: SPELLS[spell_id] for spell_id in active_spell_ids}
    write("spell_book", by_component("tcmagic:spell", {spell: spell_book(color) for spell, color in active_spells.items()}, spell_book(NO_SPELL)))
    for item_name in PLAIN_ITEMS:
        write(item_name, plain_item(item_name))


if __name__ == "__main__":
    main()
