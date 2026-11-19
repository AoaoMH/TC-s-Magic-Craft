"""Generates data-driven loot tables, worldgen features, biome modifiers, and global loot modifiers.

Usage: python art/world_data.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "src/main/resources/data"
TCMAGIC = DATA / "tcmagic"


def block_state_condition(block_id, properties):
    return {
        "condition": "minecraft:block_state_property",
        "block": block_id,
        "properties": properties,
    }


def inverted(term):
    return {
        "condition": "minecraft:inverted",
        "term": term,
    }


def uniform_count(min_count, max_count):
    return {
        "function": "minecraft:set_count",
        "add": False,
        "count": {
            "type": "minecraft:uniform",
            "min": float(min_count),
            "max": float(max_count),
        },
    }


def exact_count(count):
    return {
        "function": "minecraft:set_count",
        "add": False,
        "count": float(count),
    }


def set_wand_core(core_id):
    return {
        "function": "minecraft:set_components",
        "components": {
            "tcmagic:wand_core": core_id,
        },
    }


def simple_drop_table(block_id, item_id):
    return {
        "type": "minecraft:block",
        "functions": [{"function": "minecraft:explosion_decay"}],
        "pools": [
            {
                "rolls": 1.0,
                "bonus_rolls": 0.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": item_id}],
            }
        ],
        "random_sequence": f"tcmagic:blocks/{block_id.split(':')[1]}",
    }


def looting_function(min_bonus=0.0, max_bonus=1.0):
    return {
        "function": "minecraft:enchanted_count_increase",
        "enchantment": "minecraft:looting",
        "count": {"type": "minecraft:uniform", "min": float(min_bonus), "max": float(max_bonus)},
    }


def entity_entry(item_id, min_count=1, max_count=1, looting=False, chance=None, extra_functions=()):
    functions = []
    if min_count != 1 or max_count != 1:
        functions.append(exact_count(min_count) if min_count == max_count else uniform_count(min_count, max_count))
    if looting:
        functions.append(looting_function())
    functions.extend(extra_functions)
    entry = {"type": "minecraft:item", "name": item_id}
    if functions:
        entry["functions"] = functions
    pool = {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [entry]}
    if chance is not None:
        pool["conditions"] = [{"condition": "minecraft:random_chance", "chance": float(chance)}]
    return pool


def niffler_dig_loot_table():
    rows = [
        ("minecraft:iron_nugget", 2, 4, 20),
        ("minecraft:gold_nugget", 2, 3, 15),
        ("minecraft:raw_copper", 1, 2, 15),
        ("tcmagic:moonstone", 1, 1, 14),
        ("minecraft:lapis_lazuli", 1, 3, 12),
        ("minecraft:amethyst_shard", 1, 2, 10),
        ("minecraft:emerald", 1, 1, 8),
        ("tcmagic:mandrake_seedling", 1, 1, 4),
        ("minecraft:diamond", 1, 1, 2),
    ]
    entries = []
    for item_id, lo, hi, weight in rows:
        entry = {"type": "minecraft:item", "name": item_id, "weight": weight}
        if lo != 1 or hi != 1:
            entry["functions"] = [uniform_count(lo, hi)]
        entries.append(entry)
    return {
        "type": "minecraft:gift",
        "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": entries}],
        "random_sequence": "tcmagic:gameplay/niffler_dig",
    }


def mandrake_loot_table():
    mature = block_state_condition("tcmagic:mandrake", {"age": "3"})
    return {
        "type": "minecraft:block",
        "functions": [{"function": "minecraft:explosion_decay"}],
        "pools": [
            {
                "rolls": 1.0,
                "bonus_rolls": 0.0,
                "conditions": [inverted(mature)],
                "entries": [{"type": "minecraft:item", "name": "tcmagic:mandrake_seedling"}],
            },
            {
                "rolls": 1.0,
                "bonus_rolls": 0.0,
                "conditions": [mature],
                "entries": [
                    {
                        "type": "minecraft:item",
                        "name": "tcmagic:mandrake_root",
                        "functions": [uniform_count(1, 2)],
                    }
                ],
            },
            {
                "rolls": 1.0,
                "bonus_rolls": 0.0,
                "conditions": [mature],
                "entries": [
                    {
                        "type": "minecraft:item",
                        "name": "tcmagic:mandrake_seedling",
                        "functions": [uniform_count(1, 2)],
                    }
                ],
            },
        ],
        "random_sequence": "tcmagic:blocks/mandrake",
    }


def build_files():
    files = {}
    files[TCMAGIC / "loot_table/blocks/mandrake.json"] = mandrake_loot_table()
    files[TCMAGIC / "loot_table/blocks/dittany.json"] = simple_drop_table("tcmagic:dittany", "tcmagic:dittany")
    files[TCMAGIC / "loot_table/blocks/venomous_tentacula.json"] = simple_drop_table(
        "tcmagic:venomous_tentacula", "tcmagic:tentacula_seeds"
    )
    files[TCMAGIC / "loot_table/blocks/moondew.json"] = simple_drop_table("tcmagic:moondew", "tcmagic:moondew")
    files[TCMAGIC / "loot_table/blocks/eclipse_altar.json"] = simple_drop_table(
        "tcmagic:eclipse_altar", "tcmagic:eclipse_altar"
    )
    files[TCMAGIC / "loot_table/gameplay/niffler_dig.json"] = niffler_dig_loot_table()
    files[TCMAGIC / "loot_table/entities/cornish_pixie.json"] = {
        "type": "minecraft:entity",
        "pools": [entity_entry("tcmagic:pixie_wing", 0, 1, looting=True)],
        "random_sequence": "tcmagic:entities/cornish_pixie",
    }
    files[TCMAGIC / "loot_table/entities/dementor.json"] = {
        "type": "minecraft:entity",
        "pools": [entity_entry("tcmagic:dementor_shroud", 1, 2, looting=True)],
        "random_sequence": "tcmagic:entities/dementor",
    }
    files[TCMAGIC / "loot_table/entities/troll.json"] = {
        "type": "minecraft:entity",
        "pools": [
            entity_entry("tcmagic:troll_tusk", 2, 3),
            entity_entry("tcmagic:troll_whisker", 1, 1, chance=0.5),
            entity_entry("tcmagic:arcane_insight", 1, 1),
            entity_entry(
                "tcmagic:trollbone_staff",
                1,
                1,
                chance=0.2,
                extra_functions=[set_wand_core("tcmagic:troll_whisker")],
            ),
        ],
        "random_sequence": "tcmagic:entities/troll",
    }
    files[TCMAGIC / "loot_table/entities/umbral_archmage.json"] = {
        "type": "minecraft:entity",
        "pools": [
            entity_entry("tcmagic:eclipse_core", 1, 1),
            entity_entry("tcmagic:arcane_insight", 2, 2),
            entity_entry("tcmagic:dementor_shroud", 4, 6),
            entity_entry(
                "tcmagic:eclipse_staff",
                1,
                1,
                chance=0.25,
                extra_functions=[set_wand_core("tcmagic:thestral_tail_hair")],
            ),
        ],
        "random_sequence": "tcmagic:entities/umbral_archmage",
    }
    add_natural_spawns(files)
    add_wild_plants(files)
    add_chest_injections(files)
    return files


def add_natural_spawns(files):
    spawns = [
        (
            "spawn_cornish_pixie",
            [
                "minecraft:forest",
                "minecraft:birch_forest",
                "minecraft:old_growth_birch_forest",
                "minecraft:dark_forest",
                "minecraft:flower_forest",
            ],
            "tcmagic:cornish_pixie",
            40,
            3,
            5,
        ),
        (
            "spawn_niffler",
            [
                "minecraft:plains",
                "minecraft:sunflower_plains",
                "minecraft:meadow",
                "minecraft:savanna",
                "minecraft:savanna_plateau",
            ],
            "tcmagic:niffler",
            6,
            1,
            2,
        ),
        (
            "spawn_dementor",
            [
                "minecraft:snowy_taiga",
                "minecraft:frozen_peaks",
                "minecraft:jagged_peaks",
                "minecraft:snowy_slopes",
                "minecraft:swamp",
                "minecraft:mangrove_swamp",
                "minecraft:dark_forest",
            ],
            "tcmagic:dementor",
            8,
            1,
            1,
        ),
    ]
    for name, biomes, entity_id, weight, min_count, max_count in spawns:
        files[TCMAGIC / f"neoforge/biome_modifier/{name}.json"] = {
            "type": "neoforge:add_spawns",
            "biomes": biomes,
            "spawners": [
                {
                    "type": entity_id,
                    "weight": weight,
                    "minCount": min_count,
                    "maxCount": max_count,
                }
            ],
        }


def surface_plant_placement(rarity_chance, tries):
    return [
        {"type": "minecraft:rarity_filter", "chance": rarity_chance},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"},
        {"type": "minecraft:biome"},
        {"type": "minecraft:count", "count": tries},
        {
            "type": "minecraft:random_offset",
            "xz_spread": {"type": "minecraft:trapezoid", "min": -4, "max": 4, "plateau": 0},
            "y_spread": {"type": "minecraft:trapezoid", "min": -2, "max": 2, "plateau": 0},
        },
        {
            "type": "minecraft:block_predicate_filter",
            "predicate": {"type": "minecraft:matching_blocks", "blocks": ["minecraft:air"]},
        },
    ]


def cave_and_surface_plant_placement(attempts):
    return [
        {"type": "minecraft:count", "count": attempts},
        {"type": "minecraft:in_square"},
        {
            "type": "minecraft:height_range",
            "height": {
                "type": "minecraft:uniform",
                "min_inclusive": {"absolute": -48},
                "max_inclusive": {"absolute": 96},
            },
        },
        {
            "type": "minecraft:environment_scan",
            "direction_of_search": "down",
            "max_steps": 12,
            "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": ["minecraft:air"]},
            "target_condition": {"type": "minecraft:solid"},
        },
        {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1},
        {"type": "minecraft:biome"},
        {
            "type": "minecraft:block_predicate_filter",
            "predicate": {"type": "minecraft:matching_blocks", "blocks": ["minecraft:air"]},
        },
    ]


def add_wild_plants(files):
    plants = [
        (
            "wild_mandrake",
            "tcmagic:mandrake",
            {"age": "3", "wild": "true"},
            ["minecraft:swamp", "minecraft:mangrove_swamp", "minecraft:dark_forest", "minecraft:lush_caves"],
            cave_and_surface_plant_placement(24),
        ),
        (
            "wild_dittany",
            "tcmagic:dittany",
            {"age": "2"},
            [
                "minecraft:meadow",
                "minecraft:forest",
                "minecraft:flower_forest",
                "minecraft:cherry_grove",
                "minecraft:birch_forest",
            ],
            surface_plant_placement(5, 8),
        ),
        (
            "wild_venomous_tentacula",
            "tcmagic:venomous_tentacula",
            {"age": "2"},
            ["minecraft:jungle", "minecraft:sparse_jungle", "minecraft:bamboo_jungle"],
            surface_plant_placement(4, 6),
        ),
        (
            "wild_moondew",
            "tcmagic:moondew",
            {"open": "false", "harvested_tonight": "false"},
            [
                "minecraft:plains",
                "minecraft:meadow",
                "minecraft:taiga",
                "minecraft:old_growth_pine_taiga",
                "minecraft:snowy_plains",
            ],
            surface_plant_placement(5, 8),
        ),
    ]
    for name, block_id, properties, biomes, placement in plants:
        files[TCMAGIC / f"worldgen/configured_feature/{name}.json"] = {
            "type": "minecraft:simple_block",
            "config": {
                "to_place": {
                    "type": "minecraft:simple_state_provider",
                    "state": {
                        "Name": block_id,
                        "Properties": properties,
                    },
                }
            },
        }
        files[TCMAGIC / f"worldgen/placed_feature/{name}.json"] = {
            "feature": f"tcmagic:{name}",
            "placement": placement,
        }
        files[TCMAGIC / f"neoforge/biome_modifier/add_{name}.json"] = {
            "type": "neoforge:add_features",
            "biomes": biomes,
            "features": [f"tcmagic:{name}"],
            "step": "vegetal_decoration",
        }


def chest_pool(item_id, min_count, max_count, chance, core_id=None):
    functions = []
    if min_count != 1 or max_count != 1:
        functions.append(uniform_count(min_count, max_count))
    if core_id is not None:
        functions.append(set_wand_core(core_id))
    entry = {"type": "minecraft:item", "name": item_id}
    if functions:
        entry["functions"] = functions
    return {
        "rolls": 1.0,
        "bonus_rolls": 0.0,
        "conditions": [{"condition": "minecraft:random_chance", "chance": float(chance)}],
        "entries": [entry],
    }


def add_chest_injections(files):
    injections = [
        (
            "chests/abandoned_mineshaft",
            "chest_abandoned_mineshaft",
            [
                chest_pool("tcmagic:prospector_staff", 1, 1, 0.05),
                chest_pool("tcmagic:moonstone", 1, 2, 0.20),
                chest_pool("tcmagic:mandrake_seedling", 1, 3, 0.20),
            ],
        ),
        (
            "chests/simple_dungeon",
            "chest_simple_dungeon",
            [
                chest_pool("tcmagic:moonstone", 1, 2, 0.25),
                chest_pool("tcmagic:arcane_insight", 1, 1, 0.03),
            ],
        ),
        (
            "chests/nether_bridge",
            "chest_nether_bridge",
            [
                chest_pool("tcmagic:ember_staff", 1, 1, 0.06, core_id="tcmagic:phoenix_feather"),
            ],
        ),
        (
            "chests/bastion_treasure",
            "chest_bastion_treasure",
            [
                chest_pool("tcmagic:ember_staff", 1, 1, 0.15, core_id="tcmagic:phoenix_feather"),
                chest_pool("tcmagic:arcane_insight", 1, 1, 0.08),
            ],
        ),
        (
            "chests/igloo_chest",
            "chest_igloo_chest",
            [
                chest_pool("tcmagic:frostwhisper_staff", 1, 1, 0.25, core_id="tcmagic:unicorn_hair"),
            ],
        ),
        (
            "chests/ancient_city",
            "chest_ancient_city",
            [
                chest_pool("tcmagic:frostwhisper_staff", 1, 1, 0.08, core_id="tcmagic:unicorn_hair"),
                chest_pool("tcmagic:arcane_insight", 1, 1, 0.08),
            ],
        ),
        (
            "chests/jungle_temple",
            "chest_jungle_temple",
            [
                chest_pool("tcmagic:tentacula_seeds", 1, 3, 0.50),
            ],
        ),
        (
            "chests/stronghold_library",
            "chest_stronghold_library",
            [
                chest_pool("tcmagic:arcane_insight", 1, 1, 0.10),
            ],
        ),
        (
            "chests/end_city_treasure",
            "chest_end_city_treasure",
            [
                chest_pool("tcmagic:elder_wand", 1, 1, 0.03, core_id="tcmagic:thestral_tail_hair"),
                chest_pool("tcmagic:arcane_insight", 1, 1, 0.10),
            ],
        ),
        (
            "chests/village/village_plains_house",
            "chest_village_plains_house",
            [
                chest_pool("tcmagic:dittany", 1, 2, 0.20),
                chest_pool("tcmagic:moondew", 1, 2, 0.20),
            ],
        ),
        (
            "chests/village/village_taiga_house",
            "chest_village_taiga_house",
            [
                chest_pool("tcmagic:dittany", 1, 2, 0.20),
                chest_pool("tcmagic:moondew", 1, 2, 0.20),
            ],
        ),
    ]
    for table_path, modifier_name, pools in injections:
        files[TCMAGIC / f"loot_table/{table_path}.json"] = {
            "type": "minecraft:chest",
            "pools": pools,
            "random_sequence": f"tcmagic:{table_path}",
        }
        files[TCMAGIC / f"loot_modifiers/{modifier_name}.json"] = {
            "type": "neoforge:add_table",
            "conditions": [
                {
                    "condition": "neoforge:loot_table_id",
                    "loot_table_id": f"minecraft:{table_path}",
                }
            ],
            "table": f"tcmagic:{table_path}",
        }


def write_if_changed(path, payload):
    path.parent.mkdir(parents=True, exist_ok=True)
    content = json.dumps(payload, indent=2) + "\n"
    if path.exists() and path.read_text(encoding="utf-8") == content:
        return False
    path.write_text(content, encoding="utf-8", newline="\n")
    return True


def main():
    for path, payload in sorted(build_files().items()):
        if write_if_changed(path, payload):
            print(f"wrote {path.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
