"""Paints the 16x16 spell icons used by the HUD, spell wheel and spell book.

Usage: python art/ui_textures.py [preview.png]
"""
import sys
from pathlib import Path
from PIL import Image

ICONS_DIR = Path(__file__).resolve().parent.parent / "src/main/resources/assets/tcmagic/textures/gui/spell"
CLEAR = (0, 0, 0, 0)


def rgba(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def paint_grid(rows, palette):
    image = Image.new("RGBA", (16, 16), CLEAR)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                image.putpixel((x, y), rgba(palette[ch]))
    return image


SPELLS = {
    "lumos": (
        [
            ".......OO.......",
            ".......YY.......",
            "....O..WW..O....",
            ".....Y.WW.Y.....",
            "..O...YWWY...O..",
            "...Y.YWLLWY.Y...",
            "....YWLWWLWY....",
            "OYYWWLWWWWLWWYYO",
            "OYYWWLWWWWLWWYYO",
            "....YWLWWLWY....",
            "...Y.YWLLWY.Y...",
            "..O...YWWY...O..",
            ".....Y.WW.Y.....",
            "....O..WW..O....",
            ".......YY.......",
            ".......OO.......",
        ],
        {"O": "#7A520B", "Y": "#FFB938", "L": "#FFE985", "W": "#FFFDF2"},
    ),
    "wingardium_leviosa": (
        [
            "..........OOOO..",
            ".........OWWWLO.",
            "........OWWLLWLO",
            ".......OWWLLWWLO",
            "......OWWLLWWLO.",
            "..S..OWWLLWWLO..",
            "....OWWLLWWLO.S.",
            "...OWWLLWWLO....",
            "..OWWLLWWLO.....",
            "..OWWLWWLO......",
            ".OOWWLLO........",
            ".O.OOLO.........",
            "O..S............",
            "..SSS.....S.....",
            "...S.....SSS....",
            "..........S.....",
        ],
        {"O": "#3B286E", "L": "#BCA6FF", "W": "#F6F3FF", "S": "#DFD4FF"},
    ),
    "expelliarmus": (
        [
            ".............OO.",
            "............OBBO",
            "...........OBBBO",
            "....S.....OBBBO.",
            "...SS....OBBBO..",
            "..SSS...OGGGO...",
            ".SSSS..OGGGO....",
            "SSWWSSOOYGO.....",
            ".SSWWYOOYO......",
            "..SSWYYYY.......",
            "...SSOOYYS......",
            "..OBROOOSS......",
            ".OBBO..SS.......",
            "OBBO...S........",
            "OOO.............",
            "................",
        ],
        {"O": "#4A160B", "B": "#E2E7EE", "G": "#A8B3C2", "Y": "#FF8833", "W": "#FFF4D0", "S": "#FF5628", "R": "#9C4F2B"},
    ),
    "stupefy": (
        [
            "........OOO.....",
            ".......ORWRO....",
            "......ORWWRO....",
            ".....ORWWRO.....",
            "....ORWWRO......",
            "...ORWWROOO.....",
            "..ORWWWWWWRO....",
            "..OORRRWWRO.....",
            ".....ORWRO......",
            "....ORWRO.......",
            "...ORWRO...S....",
            "..ORWRO...SSS...",
            "..ORRO.....S....",
            ".ORRO...........",
            ".OOO..S.........",
            ".....SSS........",
        ],
        {"O": "#4D090E", "R": "#E52B34", "W": "#FFE8E8", "S": "#FF6A6E"},
    ),
    "protego": (
        [
            "....OOOOOOOO....",
            "...OBBBBBBBBO...",
            "..OBWWCCCCBBBO..",
            "..OBWCCCCCCBBO..",
            "..OBWCCCCCCBBO..",
            "..OBCCCCCCCCBO..",
            "..OBCCWWWWCCBO..",
            "..OBCCWCCWCCBO..",
            "...OBCCCCCCBO...",
            "...OBCCCCCCBO...",
            "....OBCCCCBO....",
            "....OBCCCCBO....",
            ".....OBCCBO.....",
            "......OBBO......",
            ".......OO.......",
            "................",
        ],
        {"O": "#123A63", "B": "#3694DB", "C": "#84DAFF", "W": "#ECFBFF"},
    ),
    "accio": (
        [
            ".......OOOOO....",
            ".....OOGLLLGO...",
            "....OGGLWWWLGGO.",
            "...OGLWOOOOLGGGO",
            "..OGGWO...OOGGGO",
            "..OGWO....OGLLGO",
            ".OGGWO....OGGGGO",
            ".OGWOO..SSOOOOO.",
            ".OGWOO.SSWSS....",
            ".OGGWO..SSS.....",
            "..OGGWO..S......",
            "..OGGLWOOO..S...",
            "...OGGLLLGGSSS..",
            "....OOGGGGLWLO..",
            "......OOOOOOO...",
            "................",
        ],
        {"O": "#0E4226", "G": "#28AB66", "L": "#6FE5A2", "W": "#ECFFF4", "S": "#A8FFD0"},
    ),
}


def main():
    ICONS_DIR.mkdir(parents=True, exist_ok=True)
    images = []
    for name, (rows, palette) in SPELLS.items():
        image = paint_grid(rows, palette)
        image.save(ICONS_DIR / f"{name}.png")
        images.append(image)
        print(f"wrote gui/spell/{name}.png")
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (len(images) * 180, 180), (32, 39, 49, 255))
        for index, image in enumerate(images):
            sheet.alpha_composite(image.resize((160, 160), Image.NEAREST), (index * 180 + 10, 10))
        sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()
