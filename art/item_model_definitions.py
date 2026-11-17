"""Writes the item model definitions that pick colours from data components.

Usage: python art/item_model_definitions.py

Wands, one file per wood: the tint colours come from the wand core component (tint 0 is the trim
ring, tint 1 the glowing tip) and the lit or unlit model from the lit component. Wands without a
core, or with a core this pack does not know, fall back to plain colours.

Spell book: one flat model whose emblem layer (tint 1) is coloured by the spell it teaches.
"""
import json
from pathlib import Path

WOODS = ["holly", "vine", "hawthorn"]
CORES = {
    "tcmagic:phoenix_feather": (0xC8322E, 0xFFAA2A),
    "tcmagic:unicorn_hair": (0xD9DEE8, 0x7CE8FF),
    "tcmagic:dragon_heartstring": (0x6B3FA0, 0xD55CFF),
}
NO_CORE = (0x8A8F98, 0x9FE2FF)
SPELLS = {
    "tcmagic:lumos": 0xFFE27A,
    "tcmagic:wingardium_leviosa": 0xB9A7FF,
    "tcmagic:expelliarmus": 0xFF7A3D,
    "tcmagic:stupefy": 0xE0282E,
    "tcmagic:protego": 0x7FD4FF,
    "tcmagic:accio": 0x6FE0A0,
}
NO_SPELL = 0x9A9A9A
UNTINTED = 0xFFFFFF
OUTPUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/tcmagic/items"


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


def wand(wood, trim, glow):
    return {
        "type": "minecraft:condition",
        "property": "minecraft:has_component",
        "component": "tcmagic:lit",
        "on_false": {"type": "minecraft:model", "model": f"tcmagic:item/{wood}_wand", "tints": [tint(trim)]},
        "on_true": {"type": "minecraft:model", "model": f"tcmagic:item/{wood}_wand_lit", "tints": [tint(trim), tint(glow)]},
    }


def spell_book(emblem):
    return {"type": "minecraft:model", "model": "tcmagic:item/spell_book", "tints": [tint(UNTINTED), tint(emblem)]}


def write(name, definition):
    (OUTPUT / f"{name}.json").write_text(json.dumps(definition, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"wrote {name}.json")


for wood in WOODS:
    write(f"{wood}_wand", by_component("tcmagic:wand_core", {core: wand(wood, *colors) for core, colors in CORES.items()}, wand(wood, *NO_CORE)))
write("spell_book", by_component("tcmagic:spell", {spell: spell_book(color) for spell, color in SPELLS.items()}, spell_book(NO_SPELL)))
