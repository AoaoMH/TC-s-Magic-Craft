"""Builds the mod's Blockbench models through the Blockbench MCP plugin.

Usage: python art/blockbench/build.py <name ...|creatures|blocks|staffs|all> [--sheets <folder>]

Blockbench must be running with the MCP plugin and no open project. For every model this writes
the .bbmodel source under art/, the exported model and texture into the mod's resources, the
generated Java part tree and animations for creatures, and four previews under art/preview/.
"""
import argparse
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))

from bbkit import ASSETS, Blockbench, rgba  # noqa: E402
from creatures import CREATURES, SHIELD_COLORS  # noqa: E402


def build_creature(bb, name):
    model = CREATURES[name]()
    report = model.build(bb)
    if name == "umbral_archmage":
        write_shield_variants(model)
    return report


def write_shield_variants(model):
    """The orbiting shards are painted grey; each shield element gets a recoloured copy of the texture."""
    base = Image.open(ASSETS / "textures/entity/umbral_archmage.png").convert("RGBA")
    x0, y0, width, height = model.net("shard_a")
    for element, color in SHIELD_COLORS.items():
        red, green, blue, _ = rgba(color)
        variant = base.copy()
        for y in range(y0, y0 + height):
            for x in range(x0, x0 + width):
                r, g, b, a = variant.getpixel((x, y))
                if a:
                    variant.putpixel((x, y), (r * red // 255 + (255 - r) // 6, g * green // 255 + (255 - g) // 6, b * blue // 255 + (255 - b) // 6, a))
        variant.save(ASSETS / f"textures/entity/umbral_archmage_{element}.png")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("names", nargs="+")
    parser.add_argument("--sheets", type=Path, help="Also write each model's 2x2 preview sheet into this folder.")
    args = parser.parse_args()
    builders = {name: build_creature for name in CREATURES}
    groups = {"creatures": list(CREATURES)}
    try:
        from blocks import BLOCKS, build_block
        builders.update({name: build_block for name in BLOCKS})
        groups["blocks"] = list(BLOCKS)
    except ImportError:
        pass
    try:
        from staffs import STAFFS, build_staff
        builders.update({name: build_staff for name in STAFFS})
        groups["staffs"] = list(STAFFS)
    except ImportError:
        pass
    names = []
    for name in args.names:
        names.extend(builders if name == "all" else groups.get(name, [name]))
    with Blockbench() as bb:
        for name in names:
            try:
                report = builders[name](bb, name)
            except Exception:
                if bb.js("(()=>({open: ModelProject.all.length}))()")["open"]:
                    bb.close_project()
                raise
            sheets = report.pop("sheets", None) or {name: report.pop("sheet")}
            if args.sheets:
                args.sheets.mkdir(parents=True, exist_ok=True)
                for output, sheet in sheets.items():
                    sheet.convert("RGB").resize((768, 768), Image.NEAREST).save(args.sheets / f"{output}.png")
            print(name, report)


if __name__ == "__main__":
    main()
