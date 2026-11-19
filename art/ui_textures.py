"""Paints or imports the 16x16 spell and attribute icons used by the HUD, wheel and panel.

When ``art/ui-source/attribute_icons.png`` or ``art/ui-source/spell_icons.png`` exists (with a
pure magenta ``#FF00FF`` background), the sheet cells are cropped and resized to 16x16 while
preserving icon colors. Otherwise the built-in pixel-art grids are written directly.

Usage: python art/ui_textures.py [preview.png]
"""
import sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SOURCE_DIR = ROOT / "art/ui-source"
ICONS_DIR = ROOT / "src/main/resources/assets/tcmagic/textures/gui/spell"
ATTR_DIR = ROOT / "src/main/resources/assets/tcmagic/textures/gui/attribute"
CLEAR = (0, 0, 0, 0)

NEW_SPELL_SHEET_ORDER = [
    "incendio", "glacius", "bombarda", "diffindo", "depulso",
    "episkey", "arresto_momentum", "apparate", "defodio", "aguamenti",
    "herbivicus", "reparo", "chain_lightning", "arcane_missiles", "life_drain",
    "swiftness", "stone_skin", "ore_sense", "smelt", "conjure_stone",
]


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
    "basic_attack": (
        [
            "................",
            "...........OOO..",
            "..........OCWWO.",
            ".........OCWWWO.",
            "........OCCWWCO.",
            ".......OCCCCOO..",
            "..S...OCCCCO....",
            ".SSS.OCCCCO.....",
            "..S.OBCCBO..S...",
            "...OBBBBO..SSS..",
            "..OBBBOO....S...",
            ".OBBBO..........",
            ".OBBO...........",
            "OBBO............",
            "OOO.............",
            "................",
        ],
        {"O": "#182848", "B": "#7A5B3A", "C": "#5CE1FF", "W": "#F0FDFF", "S": "#9CF0FF"},
    ),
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
    "incendio": (
        [
            ".......OO.......",
            "......ORRO......",
            ".....ORWWRO.....",
            "....ORYWWYRO....",
            "...ORYWWWWYRO...",
            "..OROYWWWWYORO..",
            "..OROYWWWWYORO..",
            ".OROOYWWWWYOORO.",
            ".OROOYYYYYYOORO.",
            ".ORROYYYYYYORRO.",
            "..ORROYYYYORRO..",
            "..ORRRYYYYRRRO..",
            "...ORRRRRRRRO...",
            "....ORRRRRRO....",
            ".....OOOOOO.....",
            "................",
        ],
        {"O": "#4A1205", "R": "#D94014", "Y": "#FFAE2B", "W": "#FFF5B8"},
    ),
    "glacius": (
        [
            ".......OO.......",
            "......OCCO......",
            "....O.OWWO.O....",
            "...OCBOWWOBCO...",
            "..OCB.OWWO.BCO..",
            "....CCOWWOCC....",
            ".OOCCWWWWWWCCOO.",
            "OCWWWWWWWWWWWWCO",
            "OCWWWWWWWWWWWWCO",
            ".OOCCWWWWWWCCOO.",
            "....CCOWWOCC....",
            "..OCB.OWWO.BCO..",
            "...OCBOWWOBCO...",
            "....O.OWWO.O....",
            "......OCCO......",
            ".......OO.......",
        ],
        {"O": "#0F3F5C", "B": "#2A84B8", "C": "#7EE8FF", "W": "#F0FCFF"},
    ),
    "bombarda": (
        [
            ".......OO.......",
            "..O...ORRO...O..",
            "..OR..ORRO..RO..",
            "...OR.OWWO.RO...",
            "....ORWWWWRO....",
            "..OOOYWWWWYOOO..",
            ".ORRYYWWWWYYRRO.",
            ".ORWWYYYYYYWWRO.",
            ".ORWWYYYYYYWWRO.",
            ".ORRYYWWWWYYRRO.",
            "..OOOYWWWWYOOO..",
            "....ORWWWWRO....",
            "...OR.OWWO.RO...",
            "..OR..ORRO..RO..",
            "..O...ORRO...O..",
            ".......OO.......",
        ],
        {"O": "#3F0D09", "R": "#D92B1C", "Y": "#FF9924", "W": "#FFF5CC"},
    ),
    "diffindo": (
        [
            ".............OOO",
            "............OWWO",
            "...........OWWBO",
            "..........OWWBO.",
            ".........OWWBO..",
            "........OWWBO...",
            ".......OWWBO....",
            "......OWWBO.....",
            ".....OWWBO......",
            "....OWWBO.......",
            "...OWWBO........",
            "..OWWBO.........",
            ".OWWBO..........",
            "OWWBO...........",
            "OBBO............",
            "OOO.............",
        ],
        {"O": "#1D2C3A", "B": "#7CA1B8", "W": "#EEF8FF"},
    ),
    "depulso": (
        [
            ".......OO.......",
            "......OBBO......",
            ".....OBCCBO.....",
            "....OBCWCCBO....",
            "...OBCW..WCBO...",
            "..OBCW.OO.WCBO..",
            ".OBCW.OBBO.WCBO.",
            "OBCW.OBWWBO.WCBO",
            "OBCW.OBWWBO.WCBO",
            ".OBCW.OBBO.WCBO.",
            "..OBCW.OO.WCBO..",
            "...OBCW..WCBO...",
            "....OBCWCCBO....",
            ".....OBCCBO.....",
            "......OBBO......",
            ".......OO.......",
        ],
        {"O": "#112D59", "B": "#367AE0", "C": "#7DC4FF", "W": "#EFF8FF"},
    ),
    "chain_lightning": (
        [
            ".........OOO....",
            "........OCWCO...",
            ".......OCWWCO...",
            "......OCWWCO....",
            ".....OCWWCO.....",
            "....OCWWCOOOO...",
            "...OCWWWWWWCO...",
            "...OOOCCWWCO....",
            "......OCWCO.OO..",
            ".....OCWCO.OCWO.",
            "....OCWCO..OCWO.",
            "...OCWCO..OCWCO.",
            "...OCCO..OCWCO..",
            "........OCWCO...",
            ".......OCCO.....",
            ".......OOO......",
        ],
        {"O": "#0A3A4A", "C": "#33DCFF", "W": "#EEFCFF"},
    ),
    "arcane_missiles": (
        [
            "..........OOOO..",
            ".........OPWWPO.",
            "....OOO..OPWWPO.",
            "...OPWPO..OPPO..",
            "...OPWPO...OO...",
            "....OOO.OOO.....",
            "..OO...OPWWPO...",
            ".OPWPO.OPWWPO...",
            ".OPWPO..OPPO.OO.",
            "..OOO....OO.OPWO",
            ".....OOO....OPWO",
            "....OPWPO....OO.",
            "....OPWPO.......",
            ".....OOO........",
            "................",
            "................",
        ],
        {"O": "#3B1359", "P": "#B45CFF", "W": "#F7E8FF"},
    ),
    "life_drain": (
        [
            "................",
            "..OOOO....OOOO..",
            ".ORWWRO..ORWWRO.",
            "ORWWWWROORWWWWRO",
            "ORWWLLRWRRLLWWRO",
            "ORWLLLLRRLLLLWRO",
            "ORWLLLLLLLLLLWRO",
            ".ORLLLLLLLLLLRO.",
            "..ORLLLLLLLLRO..",
            "...ORLLLLLLRO...",
            "....ORLLLLRO....",
            ".....ORLLRO.....",
            "......ORRO......",
            ".......OO.......",
            "................",
            "................",
        ],
        {"O": "#3D0614", "R": "#BA1E42", "L": "#E84B6E", "W": "#FFD4DE"},
    ),
    "episkey": (
        [
            "................",
            "......OOOO......",
            ".....OPWWPO.....",
            ".....OPWWPO.....",
            "..OOOOPWWPOOOO..",
            ".OPWWWWWWWWWWPO.",
            ".OPWWWWWWWWWWPO.",
            ".OPWWWWWWWWWWPO.",
            "..OOOOPWWPOOOO..",
            ".....OPWWPO.....",
            ".....OPWWPO.....",
            ".....OPWWPO.....",
            "......OOOO......",
            "................",
            "................",
            "................",
        ],
        {"O": "#4D1125", "P": "#EA688C", "W": "#FFE8EF"},
    ),
    "arresto_momentum": (
        [
            "..........OOOO..",
            "........OOMWWMO.",
            ".......OMWWWWMO.",
            "......OMWWMMWMO.",
            ".....OMWMO..OOO.",
            "....OMWMO.......",
            "...OMWMO..OOO...",
            "..OMWMO..OMWMO..",
            "..OMWO..OMWMO...",
            "...OO..OMWMO....",
            "......OMWMO.....",
            ".....OMWMO......",
            "....OMWMO.......",
            "....OMMO........",
            "....OOO.........",
            "................",
        ],
        {"O": "#124A40", "M": "#57D8BA", "W": "#ECFFFA"},
    ),
    "apparate": (
        [
            ".......OO.......",
            ".....OOVVOO.....",
            "...OOVVWWVVOO...",
            "..OVVWW..WWVVO..",
            ".OVVW.O..O.WVVO.",
            ".OVW.OVWWVO.WVO.",
            "OVW..OVWWVO..WVO",
            "OVW..OVWWVO..WVO",
            ".OVW..OOOO..WVO.",
            ".OVVW......WVVO.",
            "..OVVWW..WWVVO..",
            "...OOVVWWVVOO...",
            ".....OOVVOO.....",
            ".......OO.......",
            "................",
            "................",
        ],
        {"O": "#221048", "V": "#8B57FF", "W": "#EFE5FF"},
    ),
    "reparo": (
        [
            "................",
            "..OOOOOOOOOOOO..",
            ".OGYYYYYYYYYYGO.",
            ".OGYYWWWWWWYYGO.",
            "..OOOGGYYGGOOO..",
            ".....OGYYGO.....",
            ".....OGYYGO.....",
            "....OGYYYYGO....",
            "...OGYYYYYYGO...",
            "..OGYYYYYYYYGO..",
            ".OGYYYYYYYYYYGO.",
            ".OOOOOOOOOOOOOO.",
            "................",
            "................",
            "................",
            "................",
        ],
        {"O": "#47330A", "G": "#C79A2B", "Y": "#F5D26B", "W": "#FFF9D9"},
    ),
    "swiftness": (
        [
            "................",
            "....OOOOO.......",
            "..OOGWWWWGO.....",
            ".OGWWGGGGWWGO...",
            "......OOOGWWGO..",
            "..OOOOO..OGWGO..",
            ".OGWWWWGOOGWGO..",
            "......OGWWGGO...",
            "....OOOGGGO.....",
            "...OGWWWWGGO....",
            "..OGGGO..OGGO...",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        {"O": "#0E4B3A", "G": "#4FE8B7", "W": "#E9FFF8"},
    ),
    "stone_skin": (
        [
            "................",
            "..OOOOOOOOOOOO..",
            ".OSSLLLLLLLLSSO.",
            ".OSLLWWWWWWLLSO.",
            ".OSLWSSSSSSWLSO.",
            ".OSLWSDDDDSWLSO.",
            ".OSLWSDDDDSWLSO.",
            "..OSLWSDDSWLSO..",
            "...OSLWSSWLSO...",
            "....OSLWWLSO....",
            ".....OSLLSO.....",
            "......OSSO......",
            ".......OO.......",
            "................",
            "................",
            "................",
        ],
        {"O": "#2E2A24", "D": "#6E675D", "S": "#9E978B", "L": "#C9C3B8", "W": "#F2EFE9"},
    ),
    "defodio": (
        [
            "......OOOOOO....",
            "....OOGGGGGGO...",
            "...OGGGWWGGGGO..",
            "...OGGOWWOOOGGO.",
            "....OO.OBO..OGO.",
            ".......OBO...OO.",
            "......OBO.......",
            ".....OBO..OOOO..",
            "....OBO..OSSSSO.",
            "...OBO..OSLLSSSO",
            "..OBO...OSLDSSSO",
            "..OO....OSDDSSSO",
            "........OSSSSSSO",
            ".........OOOOOO.",
            "................",
            "................",
        ],
        {"O": "#22242A", "G": "#9BA4B5", "W": "#E4ECFA", "B": "#8A5B2E", "S": "#7D7972", "L": "#B2ACA2", "D": "#4A4640"},
    ),
    "aguamenti": (
        [
            "................",
            ".......OO.......",
            "......OBBO......",
            ".....OBWWBO.....",
            "....OBWWBBBO....",
            "....OBWBBBBO....",
            "...OBBBBBBBO....",
            "...OBBBBBBBBO...",
            "...OBBDDDDDBO...",
            "....OBDDDDBO....",
            ".O...OOOOOO...O.",
            ".BO..........OB.",
            "..OO..OOOO..OO..",
            ".....OBBBBO.....",
            "......OOOO......",
            "................",
        ],
        {"O": "#0E335C", "B": "#3BA9FF", "D": "#1F74C9", "W": "#D9F6FF"},
    ),
    "herbivicus": (
        [
            "..W.............",
            ".....OOOO.......",
            "....OGLLGO...W..",
            "...OGLLLLGO.....",
            "...OGGGDGGO.OOOO",
            "....OOOOOGOGLLGO",
            "..W.....OGOGLGGO",
            "........OGOOOGO.",
            ".......OGGO.OO..",
            ".......OGGO.....",
            "......OGGGO.....",
            "......OGGGO..W..",
            "...OOOOSSSOOO...",
            "..OSSSSSSSSSSO..",
            "..OOOOOOOOOOOO..",
            "................",
        ],
        {"O": "#19471A", "G": "#46B849", "L": "#8DF276", "D": "#2E7D32", "S": "#704E31", "W": "#FFF494"},
    ),
    "ore_sense": (
        [
            "................",
            "....OOOOOOOO....",
            "..OOTTTTTTTTOO..",
            ".OTTTWWTTWWTTTO.",
            "OTTWWTCCCCWTWWTO",
            ".OTTTTCWCTTTTTO.",
            "..OOTTTTTTTTOO..",
            "....OOOOOOOO....",
            "................",
            ".....OOOOOO.....",
            "...OOGGGGGGOO...",
            "..OGGCCGGCCGG...",
            "..OGCWCGCCCGG...",
            "...OGGGGGGGGO...",
            "....OOOOOOOO....",
            "................",
        ],
        {"O": "#0C3838", "T": "#2CB8AD", "W": "#E6FFFC", "C": "#7AFCEB", "G": "#6B7075"},
    ),
    "smelt": (
        [
            "................",
            "....OOOOOOOO....",
            "...OGYYYYYYGO...",
            "..OGYYWWWWYYGO..",
            "..OGYYYYGGGGGO..",
            "..OGGGGGGGGGGO..",
            "...OOOOOOOOOO...",
            ".......OO.......",
            "......ORRO......",
            "....OORYYRO.....",
            "...ORRYWWYRO....",
            "...ORYWWWWRO....",
            "...ORRYWWYRO....",
            "....OORRRROO....",
            "......OOOO......",
            "................",
        ],
        {"O": "#3D1308", "G": "#E86E25", "Y": "#FFB938", "W": "#FFF3B0", "R": "#E03A1B"},
    ),
    "conjure_stone": (
        [
            ".........OOOOOO.",
            "........OSLLLLSO",
            "........OSLSSDSO",
            "........OSSSSDSO",
            ".....OOOOOODDDDO",
            "....OSLLLLSOOOO.",
            "....OSLSSDSO....",
            "....OSSSSDSO....",
            ".OOOOOODDDDO....",
            "OSLLLLSOOOO.....",
            "OSLSSDSO........",
            "OSSSSDSO........",
            "OSSDDDDO........",
            ".OOOOOO.........",
            "................",
            "................",
        ],
        {"O": "#22262E", "L": "#C2CAD6", "S": "#8C94A3", "D": "#5B616E"},
    ),
}

ATTRIBUTES = {
    "spell_power": (
        [
            ".......OO.......",
            ".......YY.......",
            "......OWWO......",
            "......OYWO......",
            ".....OYYWYO.....",
            "....OYYWWYYO....",
            ".OOOYWWWWWWYOOO.",
            "OYYWWWWWWWWWWYYO",
            "OYYWWWWWWWWWWYYO",
            ".OOOYWWWWWWYOOO.",
            "....OYYWWYYO....",
            ".....OYYWYO.....",
            "......OYWO......",
            "......OWWO......",
            ".......YY.......",
            ".......OO.......",
        ],
        {"O": "#5C2A06", "Y": "#FFA726", "W": "#FFF2AE"},
    ),
    "cooldown_reduction": (
        [
            "..OOOOOOOOOOOO..",
            "..OGGGGGGGGGGO..",
            "...OCCCCCCCCO...",
            "...OCWWWWWWCO...",
            "....OCWWWWCO....",
            ".....OCCWCO.....",
            "......OCCO......",
            ".......OO.......",
            "......OCCO......",
            ".....OCWWCO.....",
            "....OCWWWWCO....",
            "...OCWCCCCWCO...",
            "...OCCCCCCCCO...",
            "..OGGGGGGGGGGO..",
            "..OOOOOOOOOOOO..",
            "................",
        ],
        {"O": "#102838", "G": "#C9A24A", "C": "#43C6E8", "W": "#D9FAFF"},
    ),
    "cast_range": (
        [
            "................",
            "........OOOOOOO.",
            ".......OBWWWWWBO",
            "........OOBWWWBO",
            ".........OBWWWBO",
            "........OBWBWWBO",
            ".......OBWBOOBO.",
            "......OBWBO..O..",
            ".....OBWBO......",
            "....OBWBO.......",
            "...OBBBO........",
            "...OOO..........",
            ".OO.............",
            ".BO.............",
            "..O.............",
            "................",
        ],
        {"O": "#163052", "B": "#66B2FF", "W": "#EBF7FF"},
    ),
    "effect_duration": (
        [
            "................",
            "....OOOOOOOO....",
            "..OOVVVVVVVVOO..",
            ".OVVWWWWWWVVVVO.",
            ".OVWVVOOOOVVWWVO",
            "OVWVO....OOVWWO.",
            "OVWO......OVVVO.",
            "OVWO.......OOO..",
            "OVWO....OOOO....",
            "OVWVO..OVWWVO...",
            ".OVWVVOVWWVO....",
            ".OVVWWWWVVO.....",
            "..OOVVVVOO......",
            "....OOOO........",
            "................",
            "................",
        ],
        {"O": "#241242", "V": "#9366E8", "W": "#EDE3FF"},
    ),
    "effect_area": (
        [
            "................",
            "....OOOOOOOO....",
            "..OOGGGGGGGGOO..",
            ".OGGLLLLLLLLGGO.",
            ".OGLGGGOOGGGLGO.",
            "OGLGGOOOOOOGGLGO",
            "OGLGOGWWWWGOGLGO",
            "OGLGOWWWWWOGLGO.",
            "OGLGOGWWWWGOGLGO",
            "OGLGGOOOOOOGGLGO",
            ".OGLGGGOOGGGLGO.",
            ".OGGLLLLLLLLGGO.",
            "..OOGGGGGGGGOO..",
            "....OOOOOOOO....",
            "................",
            "................",
        ],
        {"O": "#123D1B", "G": "#46C45B", "L": "#96F288", "W": "#E8FFE6"},
    ),
    "crit_chance": (
        [
            "................",
            ".......OO.......",
            "......ORRO......",
            ".....ORWWRO.....",
            "....ORWWLLRO....",
            "...ORWWLLLLRO...",
            "..ORWWLLLLLLRO..",
            "..ORWLLLLLLLRO..",
            "...ORLLLLLLRO...",
            "....ORLLLLRO....",
            ".....ORLLRO.....",
            "......ORRO......",
            ".......OO.......",
            "................",
            "................",
            "................",
        ],
        {"O": "#4A0A1C", "R": "#E03860", "L": "#FF7A98", "W": "#FFF0F4"},
    ),
}


TALENT_DIR = ROOT / "src/main/resources/assets/tcmagic/textures/gui/talent"


def _paint_framed_glyph(inner_rows, palette, frame_kind):
    image = Image.new("RGBA", (16, 16), CLEAR)
    if frame_kind == "function":
        outer = rgba("#181A22")
        trim = rgba("#C9A24A")
        trim_hi = rgba("#F4D88A")
        fill = rgba("#222836")
        for y in range(16):
            for x in range(16):
                if x in (0, 15) or y in (0, 15):
                    image.putpixel((x, y), outer)
                elif x in (1, 14) or y in (1, 14):
                    is_corner = (x in (1, 2, 13, 14) and y in (1, 2, 13, 14))
                    image.putpixel((x, y), trim_hi if is_corner else trim)
                else:
                    image.putpixel((x, y), fill)
    else:  # element: octagonal gem bezel
        outer = rgba("#14121D")
        trim = rgba("#6B7FA3")
        trim_hi = rgba("#B7CEEE")
        fill = rgba("#191A26")
        for y in range(16):
            for x in range(16):
                dx = min(x, 15 - x)
                dy = min(y, 15 - y)
                man = dx + dy
                if man < 2:
                    continue
                if man == 2 or (dx == 0 and dy >= 2) or (dy == 0 and dx >= 2):
                    image.putpixel((x, y), outer)
                elif man == 3 or (dx == 1 and dy >= 2) or (dy == 1 and dx >= 2):
                    image.putpixel((x, y), trim_hi if (x + y < 12) else trim)
                else:
                    image.putpixel((x, y), fill)
    for gy, row in enumerate(inner_rows):
        for gx, ch in enumerate(row):
            if ch != ".":
                image.putpixel((gx + 3, gy + 3), rgba(palette[ch]))
    return image


TALENT_FRAMED = {
    "combat": (
        "function",
        [
            ".W......W.",
            "WW.....WW.",
            ".WW...WW..",
            "..WW.WW...",
            "...WWW....",
            "..OGGGO...",
            ".GG.O.GG..",
            "GG..O..GG.",
            "..........",
            "..........",
        ],
        {"W": "#EBF2FF", "G": "#E0B44C", "O": "#7A5218"},
    ),
    "control": (
        "function",
        [
            "..OOOOOO..",
            ".OVVVVVVO.",
            "OVV....VVO",
            "OV..WW..VO",
            "OV.WWWW.VO",
            "OV.WWWW.VO",
            "OV..WW..VO",
            "OVV....VVO",
            ".OVVVVVVO.",
            "..OOOOOO..",
        ],
        {"O": "#2F154F", "V": "#A866FF", "W": "#F0DEFF"},
    ),
    "utility": (
        "function",
        [
            "....CC....",
            ".C.CCCC.C.",
            ".CCCCCCCC.",
            "..CCWWCC..",
            "CCCWWWWCCC",
            "CCCWWWWCCC",
            "..CCWWCC..",
            ".CCCCCCCC.",
            ".C.CCCC.C.",
            "....CC....",
        ],
        {"C": "#5EC4B6", "W": "#E8FFF9"},
    ),
    "defense": (
        "function",
        [
            ".BBBBBBBB.",
            "BWWWWWWWWB",
            "BWBBBBBBWB",
            "BWBWWWWBWB",
            "BWBWWWWBWB",
            "BWBBBBBBWB",
            ".BWBBBBWB.",
            "..BWWWWB..",
            "...BBBB...",
            "....BB....",
        ],
        {"B": "#4E8FE8", "W": "#E8F4FF"},
    ),
    "mobility": (
        "function",
        [
            "......CCC.",
            "....CCWWWC",
            "..CCWWWWC.",
            ".CWWWWCC..",
            "CWWWCC....",
            "..CCCWW...",
            "....CCWWWC",
            "..CCWWWWC.",
            "CWWWWCC...",
            "..........",
        ],
        {"C": "#4EE3B6", "W": "#ECFFFA"},
    ),
    "healing": (
        "function",
        [
            "...PPPP...",
            "...PWWP...",
            "...PWWP...",
            "PPPPWWPPPP",
            "PWWWWWWWWP",
            "PWWWWWWWWP",
            "PPPPWWPPPP",
            "...PWWP...",
            "...PWWP...",
            "...PPPP...",
        ],
        {"P": "#EB6B8E", "W": "#FFEBF0"},
    ),
    "gathering": (
        "function",
        [
            "..CCCCCC..",
            ".CCWWWWCC.",
            "CC..WW..CC",
            "....WW....",
            "....BB....",
            "....BB....",
            "....BB....",
            "....BB....",
            "....BB....",
            "..........",
        ],
        {"C": "#62D6C5", "W": "#E8FFFC", "B": "#9E6A3B"},
    ),
    "environment": (
        "function",
        [
            "....GG....",
            "...GLLG...",
            "..GLLGGG..",
            "...GGGG...",
            "....GG....",
            ".DDDDDDDD.",
            "DDDDDDDDDD",
            "BBBBBBBBBB",
            "BBBBBBBBBB",
            "..........",
        ],
        {"G": "#46B849", "L": "#96F288", "D": "#5CD15E", "B": "#875C34"},
    ),
    "fire": (
        "element",
        [
            "....RR....",
            "...RYYR...",
            "..RYYWYR..",
            ".RRYYWYYR.",
            "RRYWWWWYYR",
            "RYYWWWWYYR",
            "RYYYYYYYYR",
            ".RRRRRRRR.",
            "..RRRRRR..",
            "..........",
        ],
        {"R": "#E64A19", "Y": "#FFB733", "W": "#FFF8CC"},
    ),
    "ice": (
        "element",
        [
            "....CC....",
            ".C..WW..C.",
            "..CWWWWC..",
            "CCWWWWWWCC",
            "..CWWWWC..",
            "CCWWWWWWCC",
            "..CWWWWC..",
            ".C..WW..C.",
            "....CC....",
            "..........",
        ],
        {"C": "#5CE1FF", "W": "#F0FCFF"},
    ),
    "lightning": (
        "element",
        [
            ".....CCC..",
            "....CWWC..",
            "...CWWC...",
            "..CWWWWCC.",
            ".CWWWWWWC.",
            "....CWWC..",
            "...CWWC...",
            "..CWWC....",
            ".CCC......",
            "..........",
        ],
        {"C": "#33DCFF", "W": "#FFFCE0"},
    ),
    "water": (
        "element",
        [
            "....BB....",
            "...BWWB...",
            "..BWWWWB..",
            "..BWWBBB..",
            ".BWWBBBBB.",
            ".BWWBBBBB.",
            ".BBBBBBBB.",
            "..BBBBBB..",
            "...BBBB...",
            "..........",
        ],
        {"B": "#2B9BFF", "W": "#DDF6FF"},
    ),
    "earth": (
        "element",
        [
            "...BBBB...",
            "..BLLLLB..",
            ".BLWWWWLB.",
            "BLLLBBLLLB",
            "BBBBBBBBBB",
            "BBDDDDDDBB",
            "BDDDDDDDDB",
            ".BDDDDDDB.",
            "..BBBBBB..",
            "..........",
        ],
        {"B": "#8F6B43", "L": "#C99F6B", "W": "#F0D8B4", "D": "#5C4328"},
    ),
    "nature": (
        "element",
        [
            ".....GGGG.",
            "...GGLLLG.",
            "..GLLWWGG.",
            "..GLLGG...",
            ".GG.GG....",
            "GLLGGG....",
            "GLWWG.GG..",
            ".GGGG.....",
            "...GG.....",
            "..........",
        ],
        {"G": "#3FB549", "L": "#96F27E", "W": "#EEFFE6"},
    ),
    "arcane": (
        "element",
        [
            "....PP....",
            "..PPWWPP..",
            ".PWW..WWP.",
            "PW..WW..WP",
            "PW.WWWW.WP",
            "PW..WW..WP",
            ".PWW..WWP.",
            "..PPWWPP..",
            "....PP....",
            "..........",
        ],
        {"P": "#B45CFF", "W": "#F6E6FF"},
    ),
    "light": (
        "element",
        [
            "....YY....",
            ".Y..WW..Y.",
            "..YWWWWY..",
            "YYWWWWWWYY",
            "WWWWWWWWWW",
            "YYWWWWWWYY",
            "..YWWWWY..",
            ".Y..WW..Y.",
            "....YY....",
            "..........",
        ],
        {"Y": "#FFC93D", "W": "#FFFDF0"},
    ),
    "shadow": (
        "element",
        [
            "...PPPP...",
            "..PWWWWP..",
            ".PWW..PPP.",
            ".PW....PP.",
            ".PW.......",
            ".PW....PP.",
            ".PWW..PPP.",
            "..PWWWWP..",
            "...PPPP...",
            "..........",
        ],
        {"P": "#9A275A", "W": "#E6B8FF"},
    ),
}

TALENT_DIRECT = {
    "area_spread": (
        [
            "OO............OO",
            "OYO..........OYO",
            ".OYO...OO...OYO.",
            "..OY..OYYO..YO..",
            "...O.OYYYYO.O...",
            "....OYYWWYYO....",
            "..OOYYWWWWYYOO..",
            ".OYYWWWWWWWWYYO.",
            ".OYYWWWWWWWWYYO.",
            "..OOYYWWWWYYOO..",
            "....OYYWWYYO....",
            "...O.OYYYYO.O...",
            "..OY..OYYO..YO..",
            ".OYO...OO...OYO.",
            "OYO..........OYO",
            "OO............OO",
        ],
        {"O": "#4A1806", "Y": "#FF9829", "W": "#FFF5C2"},
    ),
    "chain_bounce": (
        [
            "................",
            ".OOOO......OOOO.",
            ".OCCO......OCCO.",
            ".OCCO..OO..OCCO.",
            "..OO..OCCO..OO..",
            ".....OCWWCO.....",
            "....OCC..CCO....",
            "...OCC....CCO...",
            "..OCC......CCO..",
            "..OO........OO..",
            ".OOOO......OOOO.",
            ".OCCO......OCCO.",
            ".OCCO......OCCO.",
            ".OOOO......OOOO.",
            "................",
            "................",
        ],
        {"O": "#0A3648", "C": "#40E0FF", "W": "#F0FDFF"},
    ),
    "pierce": (
        [
            "................",
            ".......OO.......",
            "......OBBO......",
            ".....OB..BO.....",
            "....OB.OO.BO....",
            ".OO.OB.WW.BO.OO.",
            "OCCOOB.WW.BOOCCC",
            "OWWWWWW..WWWWWWC",
            "OWWWWWW..WWWWWWC",
            "OCCOOB.WW.BOOCCC",
            ".OO.OB.WW.BO.OO.",
            "....OB.OO.BO....",
            ".....OB..BO.....",
            "......OBBO......",
            ".......OO.......",
            "................",
        ],
        {"O": "#122938", "C": "#64DAFF", "W": "#F0FAFF", "B": "#6D7C94"},
    ),
    "split_multi": (
        [
            "..........OOOO..",
            ".........OPWWPO.",
            "..........OOOO..",
            ".....OOO........",
            "....OPWPO..OOOO.",
            ".OOOO.OO..OPWWPO",
            "OPWWPO.....OOOO.",
            "OPWWPO..........",
            ".OOOO.....OOOO..",
            "....OPWPOOPWWPO.",
            ".....OOO..OOOO..",
            "................",
            "..........OOOO..",
            ".........OPWWPO.",
            "..........OOOO..",
            "................",
        ],
        {"O": "#33124F", "P": "#C26BFF", "W": "#F9EEFF"},
    ),
    "knockback": (
        [
            "................",
            "........OOOO....",
            ".......OBWWBO...",
            "......OBWWWWBO..",
            ".OOO..OBWWWWBO..",
            "OBBBO..OBWWBO...",
            "OWWWBO..OBBO....",
            "OWWWWBO..OO.....",
            "OWWWWBO..OO.....",
            "OWWWBO..OBBO....",
            "OBBBO..OBWWBO...",
            ".OOO..OBWWWWBO..",
            "......OBWWWWBO..",
            ".......OBWWBO...",
            "........OOOO....",
            "................",
        ],
        {"O": "#122C52", "B": "#4FA2FF", "W": "#EEF8FF"},
    ),
    "root": (
        [
            "................",
            "...OO......OO...",
            "..OGGO....OGGO..",
            "..OGGGO..OGGGO..",
            "...OGGGOOGGGO...",
            "....OGGGGGGO....",
            "..OOOGGLLGGOOO..",
            ".OGGGGLLLLGGGGO.",
            "..OOOGGLLGGOOO..",
            "....OGGGGGGO....",
            "...OGGGOOGGGO...",
            "..OGGGO..OGGGO..",
            "..OGGO....OGGO..",
            "...OO......OO...",
            "................",
            "................",
        ],
        {"O": "#153816", "G": "#3EA844", "L": "#96F075"},
    ),
    "stun": (
        [
            "................",
            ".......OO.......",
            "......OYYO......",
            "....OOYWWYOO....",
            "..OYYWWWWWWYYO..",
            ".OYYWWWWWWWWYYO.",
            "..OOYWWWWWWYOO..",
            "....OYYWWYYO....",
            ".OO..OYYYYO..OO.",
            "OYYO...OO...OYYO",
            ".OO..........OO.",
            "..OYYO....OYYO..",
            "...OO......OO...",
            "................",
            "................",
            "................",
        ],
        {"O": "#4A3008", "Y": "#FFD038", "W": "#FFFCE0"},
    ),
    "bleed_dot": (
        [
            ".......OO.......",
            "......ORRO......",
            ".....ORWWRO.....",
            "....ORRWWLRO....",
            "...ORRRLLLRRO...",
            "..ORRRRLLRRRRO..",
            "..ORRRRRRRRRRO..",
            "..ORRRRRRRRRRO..",
            "...ORRRRRRRRO...",
            "....ORRRRRRO....",
            ".....OOOOOO.....",
            "..OO........OO..",
            ".ORRO......ORRO.",
            "..OO........OO..",
            "................",
            "................",
        ],
        {"O": "#3B060D", "R": "#D92338", "L": "#FF6B7C", "W": "#FFE6EA"},
    ),
    "drain": (
        [
            "................",
            ".OOOO......OOOO.",
            "ORWWRO....OPWWPO",
            "ORLLROOOOOOPVVPO",
            ".ORROVVVVVVOPPO.",
            "..OOOVWWWWVOOO..",
            "....OVWWWWVO....",
            "...ORVVWWVVPO...",
            "..ORRVVWWVVPPO..",
            "..ORROVVVVOPPO..",
            "...OO..OO..OO...",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        {"O": "#330820", "R": "#D6294F", "L": "#FF7594", "P": "#9D3BDB", "V": "#C77DFF", "W": "#FFE8F5"},
    ),
    "vulnerable_mark": (
        [
            ".......OO.......",
            ".....OORROO.....",
            "...OORWWWWROO...",
            "..ORWWOOOOOWRO..",
            ".ORWOO.OO.OOWRO.",
            ".ORWO.ORRO.OWRO.",
            "ORWO.ORWWRO.OWRO",
            "ORWO.ORWWRO.OWRO",
            ".ORWO.ORRO.OWRO.",
            ".ORWOO.OO.OOWRO.",
            "..ORWWOOOOOWRO..",
            "...OORWWWWROO...",
            ".....OORROO.....",
            ".......OO.......",
            "................",
            "................",
        ],
        {"O": "#3D0A0A", "R": "#EB3B3B", "W": "#FFF0D6"},
    ),
    "shield_absorb": (
        [
            "................",
            "..OOOOOOOOOOOO..",
            ".OCBBBBBBBBBBCO.",
            ".OBWWWWWWWWWWBO.",
            ".OBWCCCCCCCCWBO.",
            ".OBWCWWWWWWCWBO.",
            ".OBWCWWYYWWCWBO.",
            "..OBWCYYYYCWBO..",
            "...OBWCCCCWBO...",
            "....OBWWWWBO....",
            ".....OBBBBO.....",
            "......OCCO......",
            ".......OO.......",
            "................",
            "................",
            "................",
        ],
        {"O": "#102E4A", "B": "#367BE0", "C": "#7CD8FF", "W": "#EEF9FF", "Y": "#FFE066"},
    ),
    "auto_trigger": (
        [
            "................",
            "....OOOOOOOO....",
            "..OOCWWWWWWCOO..",
            ".OCWCCCCCCCCWCO.",
            ".OCWCOOOOOOCWCO.",
            "OCWCO..OO..OCWCO",
            "OCWCO.OYYO.OCWCO",
            "OCWCO.OWWO.OCWCO",
            "OCWCO.OYYO.OCWCO",
            "OCWCO..OO..OCWCO",
            ".OCWCOOOOOOCWCO.",
            ".OCWCCCCCCCCWCO.",
            "..OOCWWWWWWCOO..",
            "....OOOOOOOO....",
            "................",
            "................",
        ],
        {"O": "#103242", "C": "#4EE0FF", "W": "#EEFCFF", "Y": "#FFD447"},
    ),
    "ally_share": (
        [
            "................",
            "..OOOO....OOOO..",
            ".OGWWGO..OGWWGO.",
            ".OGGGGO..OGGGGO.",
            "..OOOO....OOOO..",
            ".OGGGGO..OGGGGO.",
            "OGGGGGGGGGGGGGGO",
            "OGGGWWWWWWWWGGGO",
            "OGGGGYYYYYYGGGGO",
            "OGGGGOOOOOOGGGGO",
            ".OOOO......OOOO.",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        {"O": "#153D24", "G": "#46C46B", "W": "#E8FFF0", "Y": "#FFE066"},
    ),
    "direct_pickup": (
        [
            ".......OO.......",
            "......OCCO......",
            ".....OCWWCO.....",
            ".......WW.......",
            "....OOOOOOOO....",
            "...OBBBBBBBBO...",
            "..OBBYYYYYYBBO..",
            "..OBBBBBBBBBBO..",
            ".OBBBBBBBBBBBBO.",
            ".OBBBBBBBBBBBBO.",
            ".OBBDDDDDDDDBBO.",
            "..OBDDDDDDDDBO..",
            "...OOOOOOOOOO...",
            "................",
            "................",
            "................",
        ],
        {"O": "#2E1C0E", "B": "#9E6A38", "D": "#6E4722", "Y": "#F2C44E", "C": "#5CE1FF", "W": "#EEFCFF"},
    ),
    "drop_bonus": (
        [
            "................",
            ".......OO.......",
            "......OGGO......",
            ".....OGWWGO.....",
            "....OGGLLGGO....",
            "...OGGLLLLGGO...",
            "..OGGLLLLLLGGO..",
            "..OGGLLLLLLGGO..",
            "...OGGLLLLGGO...",
            "....OGGLLGGO....",
            ".....OGGGGO.OO..",
            "......OGGO.OYYO.",
            ".......OO.OYYYYO",
            "...........OYYO.",
            "............OO..",
            "................",
        ],
        {"O": "#113B22", "G": "#28A65B", "L": "#78F09B", "W": "#EBFFF2", "Y": "#FFE047"},
    ),
    "stat_cooldown": ATTRIBUTES["cooldown_reduction"],
    "stat_range": ATTRIBUTES["cast_range"],
    "stat_duration": ATTRIBUTES["effect_duration"],
    "stat_power": ATTRIBUTES["spell_power"],
    "stat_radius": ATTRIBUTES["effect_area"],
    "stat_special": (
        [
            "................",
            ".......OO.......",
            "......OYYO......",
            ".....OYWWYO.....",
            "....OYWPPWYO....",
            "...OYWPPPPWYO...",
            "..OYWPPPPPPWYO..",
            ".OYWPPPWWPPPWYO.",
            ".OYWPPPWWPPPWYO.",
            "..OYWPPPPPPWYO..",
            "...OYWPPPPWYO...",
            "....OYWPPWYO....",
            ".....OYWWYO.....",
            "......OYYO......",
            ".......OO.......",
            "................",
        ],
        {"O": "#2E154A", "Y": "#F0BD4D", "P": "#B566FF", "W": "#FFF5FF"},
    ),
}


def is_magenta(rgb):
    r, g, b = rgb[:3]
    return r >= 180 and b >= 180 and g <= 90 and (min(r, b) - g) >= 80


def strip_magenta(img):
    rgba_img = img.convert("RGBA")
    px = rgba_img.load()
    w, h = rgba_img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a < 128 or is_magenta((r, g, b)):
                px[x, y] = CLEAR
    return rgba_img


def extract_sheet_cells(src_path, cols, rows):
    if not src_path.exists():
        return None
    cleaned = strip_magenta(Image.open(src_path))
    bbox = cleaned.getbbox()
    if not bbox:
        return None
    sheet = cleaned.crop(bbox)
    sw, sh = sheet.size
    cells = []
    for row in range(rows):
        y0 = row * sh // rows
        y1 = (row + 1) * sh // rows
        for col in range(cols):
            x0 = col * sw // cols
            x1 = (col + 1) * sw // cols
            cell = sheet.crop((x0, y0, x1, y1))
            cell_box = cell.getbbox()
            if cell_box:
                cell = cell.crop(cell_box)
            cw, ch = cell.size
            scale = min(16.0 / max(1, cw), 16.0 / max(1, ch))
            nw = max(1, min(16, round(cw * scale)))
            nh = max(1, min(16, round(ch * scale)))
            resized = cell.resize((nw, nh), Image.NEAREST)
            canvas = Image.new("RGBA", (16, 16), CLEAR)
            canvas.alpha_composite(resized, ((16 - nw) // 2, (16 - nh) // 2))
            cells.append(canvas)
    return cells


def generate_all(preview_path=None):
    ICONS_DIR.mkdir(parents=True, exist_ok=True)
    ATTR_DIR.mkdir(parents=True, exist_ok=True)
    TALENT_DIR.mkdir(parents=True, exist_ok=True)
    imported_spells = extract_sheet_cells(SOURCE_DIR / "spell_icons.png", 5, 4)
    imported_spell_map = (
        dict(zip(NEW_SPELL_SHEET_ORDER, imported_spells))
        if imported_spells and len(imported_spells) == len(NEW_SPELL_SHEET_ORDER)
        else {}
    )
    imported_attrs = extract_sheet_cells(SOURCE_DIR / "attribute_icons.png", 6, 1)
    attr_names = list(ATTRIBUTES.keys())
    imported_attr_map = (
        dict(zip(attr_names, imported_attrs))
        if imported_attrs and len(imported_attrs) == len(attr_names)
        else {}
    )

    images = []
    for name, (rows, palette) in SPELLS.items():
        image = imported_spell_map.get(name) or paint_grid(rows, palette)
        mode = "imported" if name in imported_spell_map else "pixel"
        image.save(ICONS_DIR / f"{name}.png")
        images.append(image)
        print(f"wrote gui/spell/{name}.png ({mode})")
    for name, (rows, palette) in ATTRIBUTES.items():
        image = imported_attr_map.get(name) or paint_grid(rows, palette)
        mode = "imported" if name in imported_attr_map else "pixel"
        image.save(ATTR_DIR / f"{name}.png")
        print(f"wrote gui/attribute/{name}.png ({mode})")
    for name, (frame_kind, inner_rows, palette) in TALENT_FRAMED.items():
        image = _paint_framed_glyph(inner_rows, palette, frame_kind)
        image.save(TALENT_DIR / f"{name}.png")
        print(f"wrote gui/talent/{name}.png ({frame_kind})")
    for name, (rows, palette) in TALENT_DIRECT.items():
        image = paint_grid(rows, palette)
        image.save(TALENT_DIR / f"{name}.png")
        print(f"wrote gui/talent/{name}.png (pixel)")
    if preview_path:
        sheet = Image.new("RGBA", (len(images) * 180, 180), (32, 39, 49, 255))
        for index, image in enumerate(images):
            sheet.alpha_composite(image.resize((160, 160), Image.NEAREST), (index * 180 + 10, 10))
        sheet.save(preview_path)


def main():
    generate_all(sys.argv[1] if len(sys.argv) > 1 else None)


if __name__ == "__main__":
    main()
