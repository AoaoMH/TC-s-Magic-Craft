"""Generates crafting and smithing recipes for wands, cores, and spell books.

Usage: python art/recipes.py [--prune-legacy]
"""
import argparse
import json
from pathlib import Path

OUTPUT = Path(__file__).resolve().parent.parent / "src/main/resources/data/tcmagic/recipe"

WANDS = [
    "novice_wand",
    "apprentice_staff",
    "runed_staff",
    "umbral_staff",
    "archmage_staff",
    "prospector_staff",
    "ember_staff",
    "frostwhisper_staff",
    "trollbone_staff",
    "eclipse_staff",
    "elder_wand",
]

NOVICE_CRAFTABLE_CORES = [
    ("phoenix_feather", "minecraft:feather"),
    ("unicorn_hair", "minecraft:string"),
    ("dragon_heartstring", "minecraft:leather"),
    ("thestral_tail_hair", "minecraft:phantom_membrane"),
    ("thunderbird_tail_feather", "minecraft:lightning_rod"),
]
CORES = NOVICE_CRAFTABLE_CORES + [
    ("troll_whisker", "tcmagic:troll_whisker"),
]

STAFF_BLANKS = [
    ("apprentice_staff_blank", "minecraft:amethyst_shard", "tcmagic:moondew_drop", "tcmagic:moondew_drop", "minecraft:stick", "minecraft:stick"),
    ("runed_staff_blank", "tcmagic:moonstone", "tcmagic:pixie_wing", "tcmagic:pixie_wing", "minecraft:stick", "minecraft:gold_ingot"),
    ("umbral_staff_blank", "minecraft:diamond", "tcmagic:dementor_shroud", "tcmagic:tentacula_leaf", "minecraft:blaze_rod", "tcmagic:troll_tusk"),
    ("archmage_staff_blank", "tcmagic:eclipse_core", "tcmagic:moonstone", "tcmagic:moonstone", "minecraft:blaze_rod", "minecraft:netherite_ingot"),
]

UPGRADES = [
    ("novice_wand", None, "tcmagic:apprentice_staff_blank", "apprentice_staff"),
    ("apprentice_staff", None, "tcmagic:runed_staff_blank", "runed_staff"),
    ("runed_staff", None, "tcmagic:umbral_staff_blank", "umbral_staff"),
    ("umbral_staff", None, "tcmagic:archmage_staff_blank", "archmage_staff"),
]

SPELL_BOOKS = [
    ("lumos", "minecraft:glowstone_dust"),
    ("wingardium_leviosa", "minecraft:feather"),
    ("expelliarmus", "minecraft:iron_sword"),
    ("stupefy", "minecraft:redstone"),
    ("protego", "minecraft:shield"),
    ("accio", "minecraft:string"),
    ("incendio", "minecraft:flint_and_steel"),
    ("glacius", "minecraft:snowball"),
    ("bombarda", "minecraft:gunpowder"),
    ("diffindo", "minecraft:shears"),
    ("depulso", "minecraft:piston"),
    ("episkey", "minecraft:glistering_melon_slice"),
    ("arresto_momentum", "minecraft:hay_block"),
    ("apparate", "minecraft:ender_pearl"),
    ("defodio", "minecraft:iron_pickaxe"),
    ("aguamenti", "minecraft:water_bucket"),
    ("herbivicus", "minecraft:bone_block"),
    ("reparo", "minecraft:anvil"),
    ("chain_lightning", "minecraft:lightning_rod"),
    ("arcane_missiles", "minecraft:amethyst_shard"),
    ("life_drain", "minecraft:fermented_spider_eye"),
    ("swiftness", "minecraft:sugar"),
    ("stone_skin", "minecraft:obsidian"),
    ("ore_sense", "minecraft:compass"),
    ("smelt", "minecraft:furnace"),
    ("conjure_stone", "minecraft:stone_bricks"),
]

MANAGED_PREFIXES = ("novice_wand_", "upgrade_", "recore_", "spell_book_")
MANAGED_EXACT = {
    "essence_of_dittany.json",
    "screaming_mandrake.json",
    "troll_bait.json",
    "eclipse_offering.json",
    "eclipse_altar.json",
    "apprentice_staff_blank.json",
    "runed_staff_blank.json",
    "umbral_staff_blank.json",
    "archmage_staff_blank.json",
}
LEGACY_PREFIXES = ("holly_wand_", "vine_wand_", "hawthorn_wand_")


def build_recipes():
    recipes = {}
    for core, material in NOVICE_CRAFTABLE_CORES:
        recipes[f"novice_wand_{core}.json"] = {
            "type": "minecraft:crafting_shaped",
            "category": "equipment",
            "pattern": [
                "  C",
                " S ",
                "S  ",
            ],
            "key": {
                "C": material,
                "S": "minecraft:stick",
            },
            "result": {
                "id": "tcmagic:novice_wand",
                "components": {
                    "tcmagic:wand_core": f"tcmagic:{core}",
                },
            },
        }

    for blank_id, head, ornament_a, ornament_b, shaft, tail in STAFF_BLANKS:
        recipes[f"{blank_id}.json"] = {
            "type": "minecraft:crafting_shaped",
            "category": "misc",
            "pattern": [
                " AT",
                " SB",
                "E  ",
            ],
            "key": {
                "T": head,
                "A": ornament_a,
                "B": ornament_b,
                "S": shaft,
                "E": tail,
            },
            "result": {
                "id": f"tcmagic:{blank_id}",
            },
        }

    for base_wand, template, addition, result_wand in UPGRADES:
        recipe = {
            "type": "minecraft:smithing_transform",
            "base": f"tcmagic:{base_wand}",
            "addition": addition,
            "result": {
                "id": f"tcmagic:{result_wand}",
            },
        }
        if template is not None:
            recipe["template"] = template
        recipes[f"upgrade_{result_wand}.json"] = recipe

    for wand in WANDS:
        for core, material in CORES:
            recipes[f"recore_{wand}_{core}.json"] = {
                "type": "minecraft:smithing_transform",
                "base": f"tcmagic:{wand}",
                "addition": material,
                "result": {
                    "id": f"tcmagic:{wand}",
                    "components": {
                        "tcmagic:wand_core": f"tcmagic:{core}",
                    },
                },
            }

    for spell, material in SPELL_BOOKS:
        recipes[f"spell_book_{spell}.json"] = {
            "type": "minecraft:crafting_shapeless",
            "category": "misc",
            "ingredients": [
                "minecraft:book",
                material,
            ],
            "result": {
                "id": "tcmagic:spell_book",
                "components": {
                    "tcmagic:spell": f"tcmagic:{spell}",
                },
            },
        }

    recipes["essence_of_dittany.json"] = {
        "type": "minecraft:crafting_shapeless",
        "category": "misc",
        "ingredients": [
            "tcmagic:dittany_leaf",
            "tcmagic:dittany_leaf",
            "tcmagic:moondew_drop",
            "minecraft:glass_bottle",
        ],
        "result": {
            "id": "tcmagic:essence_of_dittany",
        },
    }

    recipes["screaming_mandrake.json"] = {
        "type": "minecraft:crafting_shapeless",
        "category": "misc",
        "ingredients": [
            "tcmagic:mandrake_root",
            "minecraft:flower_pot",
        ],
        "result": {
            "id": "tcmagic:screaming_mandrake",
        },
    }

    recipes["troll_bait.json"] = {
        "type": "minecraft:crafting_shapeless",
        "category": "misc",
        "ingredients": [
            "minecraft:rotten_flesh",
            "minecraft:rotten_flesh",
            "minecraft:rotten_flesh",
            "minecraft:bone",
            "tcmagic:mandrake_root",
            "minecraft:pumpkin",
        ],
        "result": {
            "id": "tcmagic:troll_bait",
        },
    }

    recipes["eclipse_offering.json"] = {
        "type": "minecraft:crafting_shapeless",
        "category": "misc",
        "ingredients": [
            "tcmagic:moondew_drop",
            "tcmagic:moondew_drop",
            "tcmagic:dementor_shroud",
            "tcmagic:pixie_wing",
            "minecraft:amethyst_shard",
        ],
        "result": {
            "id": "tcmagic:eclipse_offering",
        },
    }

    recipes["eclipse_altar.json"] = {
        "type": "minecraft:crafting_shaped",
        "category": "misc",
        "pattern": [
            "SMS",
            "OTO",
            "OOO",
        ],
        "key": {
            "S": "tcmagic:dementor_shroud",
            "M": "tcmagic:moonstone",
            "O": "minecraft:obsidian",
            "T": "tcmagic:troll_tusk",
        },
        "result": {
            "id": "tcmagic:eclipse_altar",
        },
    }
    return recipes


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--prune-legacy", action="store_true", help="Delete obsolete wood wand recipes.")
    args = parser.parse_args()

    OUTPUT.mkdir(parents=True, exist_ok=True)
    recipes = build_recipes()
    for path in sorted(OUTPUT.glob("*.json")):
        name = path.name
        if (name.startswith(MANAGED_PREFIXES) or name in MANAGED_EXACT) and name not in recipes:
            path.unlink()
        elif args.prune_legacy and name.startswith(LEGACY_PREFIXES):
            path.unlink()

    for name, payload in sorted(recipes.items()):
        content = json.dumps(payload, indent=2) + "\n"
        target = OUTPUT / name
        if target.exists() and target.read_text(encoding="utf-8") == content:
            continue
        target.write_text(content, encoding="utf-8", newline="\n")
        print(f"wrote {name}")


if __name__ == "__main__":
    main()
