"""Paints the flat textures: the spell book (base and tintable emblem) and the status effect icons.

Usage: python art/flat_textures.py [preview.png]

The emblem is greyscale; the item model definition tints it with the colour of the spell.
"""
import sys
from pathlib import Path
from PIL import Image

TEXTURES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/tcmagic/textures"
CLEAR = (0, 0, 0, 0)


def rgba(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def rect(image, color, left, top, right, bottom):
    for y in range(top, bottom + 1):
        for x in range(left, right + 1):
            image.putpixel((x, y), rgba(color))


def outlined(image, cells, fill, edge):
    for x, y in cells:
        inside = all(neighbour in cells for neighbour in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)))
        image.putpixel((x, y), rgba(fill(x, y) if inside else edge))


def spell_book():
    image = Image.new("RGBA", (16, 16), CLEAR)
    rect(image, "#E8DFC4", 4, 14, 13, 15)
    rect(image, "#E8DFC4", 13, 3, 14, 14)
    rect(image, "#BFB392", 14, 13, 14, 15)
    rect(image, "#BFB392", 13, 15, 13, 15)
    rect(image, "#2B1A12", 2, 1, 13, 14)
    rect(image, "#6B3A22", 3, 2, 12, 13)
    rect(image, "#4A2716", 3, 2, 4, 13)
    rect(image, "#8A4F2E", 5, 2, 12, 2)
    rect(image, "#8A4F2E", 5, 3, 5, 13)
    rect(image, "#55301C", 12, 3, 12, 13)
    rect(image, "#55301C", 6, 13, 12, 13)
    return image


def spell_book_emblem():
    image = Image.new("RGBA", (16, 16), CLEAR)
    widths = {5: (8, 9), 6: (7, 10), 7: (6, 11), 8: (6, 11), 9: (7, 10), 10: (8, 9)}
    for y, (left, right) in widths.items():
        for x in range(left, right + 1):
            image.putpixel((x, y), rgba("#FFFFFF" if x + y <= 16 else "#BEBEBE"))
    for x, y in ((6, 4), (11, 4), (6, 11), (11, 11)):
        image.putpixel((x, y), rgba("#D8D8D8"))
    return image


def shielded():
    image = Image.new("RGBA", (18, 18), CLEAR)
    spans = {2: (4, 13), 3: (4, 13), 4: (4, 13), 5: (4, 13), 6: (4, 13), 7: (4, 13), 8: (4, 13), 9: (4, 13),
             10: (5, 12), 11: (5, 12), 12: (6, 11), 13: (6, 11), 14: (7, 10), 15: (8, 9)}
    cells = {(x, y) for y, (left, right) in spans.items() for x in range(left, right + 1)}
    outlined(image, cells, lambda x, y: "#CFEFFF" if x < 9 else "#8FD3FF", "#2F6FA8")
    return image


def stunned():
    image = Image.new("RGBA", (18, 18), CLEAR)
    for cx, cy in ((5, 6), (12, 5), (9, 12)):
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            image.putpixel((cx + dx, cy + dy), rgba("#FFF6A0" if (dx, dy) == (0, 0) else "#FFD23F"))
        for dx, dy in ((2, 0), (-2, 0), (0, 2), (0, -2)):
            image.putpixel((cx + dx, cy + dy), rgba("#E0A800"))
    return image


def arcane_insight():
    image = Image.new("RGBA", (16, 16), CLEAR)
    # Glowing arcane tablet / insight tome with star-gem core
    body = {
        (x, y)
        for y in range(2, 14)
        for x in range(3, 13)
        if not ((x in (3, 12)) and (y in (2, 13)))
    }
    def body_fill(x, y):
        if y == 3 or x == 4:
            return "#5B3FA6"
        if y == 12 or x == 11:
            return "#2A1B54"
        return "#3D2978"
    outlined(image, body, body_fill, "#160E2E")
    # Gold corner rivets
    for x, y in ((4, 3), (11, 3), (4, 12), (11, 12)):
        image.putpixel((x, y), rgba("#E8B94B"))
    # Inner star-crystal sigil
    for x, y in ((7, 5), (8, 5), (6, 6), (9, 6), (5, 7), (10, 7), (5, 8), (10, 8), (6, 9), (9, 9), (7, 10), (8, 10)):
        image.putpixel((x, y), rgba("#D89E32"))
    for x, y in ((7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9)):
        image.putpixel((x, y), rgba("#7BE8FF"))
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        image.putpixel((x, y), rgba("#E8FFFF"))
    # Subtle floating insight sparkles
    for x, y, c in ((2, 2, "#FFE57F"), (13, 4, "#9FE8FF"), (2, 11, "#9FE8FF"), (13, 13, "#FFE57F")):
        image.putpixel((x, y), rgba(c))
    return image


def moondew_drop():
    image = Image.new("RGBA", (16, 16), CLEAR)
    spans = {
        2: (7, 8), 3: (7, 8), 4: (6, 9), 5: (6, 9),
        6: (5, 10), 7: (5, 10), 8: (4, 11), 9: (4, 11),
        10: (4, 11), 11: (5, 10), 12: (5, 10), 13: (6, 9),
    }
    cells = {(x, y) for y, (l, r) in spans.items() for x in range(l, r + 1)}
    def fill(x, y):
        if (x, y) in ((6, 8), (6, 9), (7, 7), (7, 8)):
            return "#E8FAFF"
        if y <= 6 or x <= 6:
            return "#9DE4FF"
        if y >= 11 or x >= 10:
            return "#4BA0D8"
        return "#72C8F5"
    outlined(image, cells, fill, "#1D4D7A")
    image.putpixel((7, 7), rgba("#FFFFFF"))
    image.putpixel((3, 10), rgba("#C6F4FF"))
    image.putpixel((12, 6), rgba("#C6F4FF"))
    return image


def dittany_leaf():
    image = Image.new("RGBA", (16, 16), CLEAR)
    # Diagonal fresh healing herb leaf with three lobes and bright midrib
    cells = set()
    for y in range(2, 14):
        for x in range(2, 14):
            dx = x - 8
            dy = y - 8
            if abs(dx + dy) <= 4 and abs(dx - dy) <= 6 and not (x < 4 and y < 4):
                cells.add((x, y))
    cells |= {(3, 12), (2, 13), (11, 3), (12, 3), (12, 4)}
    def fill(x, y):
        if x + y == 15 or (x == 8 and y == 7):
            return "#B8F28B"
        if x + y < 14:
            return "#5FD468"
        return "#36A84C"
    outlined(image, cells, fill, "#1B5E2D")
    # Dewdrop highlight on leaf
    image.putpixel((6, 6), rgba("#E4FFD9"))
    image.putpixel((9, 5), rgba("#C8FFAE"))
    return image


def mandrake_root():
    image = Image.new("RGBA", (16, 16), CLEAR)
    # Sprout leaves at top
    sprout = {(6, 2), (7, 2), (9, 2), (10, 2), (7, 3), (8, 3), (9, 3)}
    for x, y in sprout:
        image.putpixel((x, y), rgba("#45A847" if y == 2 else "#2D7A36"))
    # Knobby humanoid root body + forked legs
    body = {
        (x, y) for y in range(4, 10) for x in range(5, 11)
        if not ((x in (5, 10)) and (y in (4, 9)))
    }
    arms = {(4, 6), (4, 7), (11, 6), (11, 7), (3, 7), (12, 7)}
    legs = {
        (5, 10), (6, 10), (7, 10), (8, 10), (9, 10), (10, 10),
        (4, 11), (5, 11), (6, 11), (9, 11), (10, 11), (11, 11),
        (4, 12), (5, 12), (10, 12), (11, 12),
        (3, 13), (4, 13), (11, 13), (12, 13),
    }
    cells = body | arms | legs
    def fill(x, y):
        if x <= 6 or y == 5:
            return "#C48E54"
        if x >= 10 or y >= 11:
            return "#8A5B32"
        return "#AA7542"
    outlined(image, cells, fill, "#4A2E17")
    image.putpixel((7, 6), rgba("#3D2410"))
    image.putpixel((9, 6), rgba("#3D2410"))
    return image


def tentacula_leaf():
    image = Image.new("RGBA", (16, 16), CLEAR)
    cells = {
        (x, y)
        for y in range(3, 14)
        for x in range(3, 14)
        if abs(x - y) <= 3 and (x + y) >= 7 and (x + y) <= 23
    }
    # Serrated teeth and tendril tip
    cells |= {(4, 2), (2, 4), (7, 3), (3, 7), (11, 7), (7, 11), (13, 12), (12, 13)}
    def fill(x, y):
        if (x, y) in ((6, 7), (8, 6), (9, 9)):
            return "#9C42D6"
        if x == y:
            return "#52B55A"
        return "#276E41" if (x + y) % 2 == 0 else "#1E5935"
    outlined(image, cells, fill, "#112E1D")
    image.putpixel((6, 7), rgba("#CF73FF"))
    image.putpixel((9, 9), rgba("#CF73FF"))
    return image


def pixie_wing():
    image = Image.new("RGBA", (16, 16), CLEAR)
    upper = {
        (x, y)
        for y in range(2, 9)
        for x in range(4, 14)
        if (x - 4) + (8 - y) <= 9 and (x >= 5 or y >= 4) and not (x >= 12 and y <= 3)
    }
    lower = {
        (x, y)
        for y in range(9, 14)
        for x in range(3, 10)
        if (x - 3) + (y - 9) <= 6
    }
    cells = upper | lower
    def fill(x, y):
        if (x + y) % 3 == 0 and y < 8:
            return "#BFE8FF"
        if y <= 6:
            return "#86CEFF"
        return "#9B7CE8"
    outlined(image, cells, fill, "#3E3480")
    for x, y in ((7, 4), (10, 5), (6, 10)):
        image.putpixel((x, y), rgba("#FFF7B2"))
    return image


def moonstone():
    image = Image.new("RGBA", (16, 16), CLEAR)
    spans = {
        2: (7, 9), 3: (6, 10), 4: (5, 11), 5: (4, 12),
        6: (3, 12), 7: (3, 12), 8: (3, 12), 9: (4, 12),
        10: (4, 11), 11: (5, 10), 12: (6, 9), 13: (7, 8),
    }
    cells = {(x, y) for y, (l, r) in spans.items() for x in range(l, r + 1)}
    def fill(x, y):
        if x <= 7 and y <= 7:
            return "#E4F4FF"
        if x <= 8 and y <= 10:
            return "#A2D4F5"
        if x >= 10 or y >= 11:
            return "#5E86C7"
        return "#7EAEE3"
    outlined(image, cells, fill, "#2B447A")
    image.putpixel((6, 5), rgba("#FFFFFF"))
    image.putpixel((7, 5), rgba("#FFFFFF"))
    image.putpixel((6, 6), rgba("#FFFFFF"))
    return image


def dementor_shroud():
    image = Image.new("RGBA", (16, 16), CLEAR)
    cells = {
        (x, y)
        for y in range(2, 13)
        for x in range(3, 13)
        if not ((x in (3, 12)) and y <= 3)
    }
    # Tattered cloth tails at bottom
    cells -= {(5, 12), (8, 12), (11, 12), (4, 11), (9, 11)}
    cells |= {(3, 13), (6, 13), (7, 13), (10, 13), (12, 13), (3, 14), (7, 14)}
    def fill(x, y):
        if (x == 6 or x == 9) and y in range(4, 11):
            return "#4C5668"
        if y >= 11:
            return "#232936"
        return "#323A4A"
    outlined(image, cells, fill, "#11151E")
    return image


def troll_tusk():
    image = Image.new("RGBA", (16, 16), CLEAR)
    # Curved ivory tusk from thick bottom-left root to sharp top-right tip
    cells = {
        (3, 11), (3, 12), (3, 13),
        (4, 10), (4, 11), (4, 12), (4, 13),
        (5, 9), (5, 10), (5, 11), (5, 12),
        (6, 9), (6, 10), (6, 11),
        (7, 8), (7, 9), (7, 10), (7, 11),
        (8, 7), (8, 8), (8, 9), (8, 10),
        (9, 6), (9, 7), (9, 8), (9, 9),
        (10, 5), (10, 6), (10, 7), (10, 8),
        (11, 4), (11, 5), (11, 6),
        (12, 3), (12, 4), (12, 5),
        (13, 3), (13, 4),
    }
    def fill(x, y):
        if x <= 5 and y >= 11:
            return "#96856C"
        if x + y <= 16:
            return "#FAF2DC"
        return "#DFCFA8"
    outlined(image, cells, fill, "#544736")
    return image


def troll_whisker():
    image = Image.new("RGBA", (16, 16), CLEAR)
    # Three coarse ochre bristles curving upward from a root clasp
    strand1 = {(3, 12), (4, 11), (4, 10), (5, 9), (5, 8), (6, 7), (6, 6), (7, 5), (7, 4), (8, 3)}
    strand2 = {(4, 12), (5, 11), (6, 10), (7, 9), (8, 8), (9, 7), (10, 6), (11, 5), (12, 4)}
    strand3 = {(4, 13), (5, 12), (6, 12), (7, 11), (8, 11), (9, 10), (10, 10), (11, 9), (12, 9), (13, 8)}
    clasp = {(2, 11), (2, 12), (3, 11), (3, 12), (3, 13), (4, 13), (4, 14)}
    for x, y in strand1 | strand2 | strand3:
        image.putpixel((x, y), rgba("#D8AA4E"))
        if x + 1 < 15:
            image.putpixel((x + 1, y), rgba("#8A6222"))
    for x, y in strand1 | strand2 | strand3:
        image.putpixel((x, y), rgba("#F0C86E" if y < 8 else "#CCA046"))
    for x, y in clasp:
        image.putpixel((x, y), rgba("#6B4E2A"))
    return image


def eclipse_core():
    image = Image.new("RGBA", (16, 16), CLEAR)
    # Dark obsidian sphere surrounded by golden eclipse corona
    for y in range(2, 14):
        for x in range(2, 14):
            d2 = (x - 7.5) ** 2 + (y - 7.5) ** 2
            if d2 <= 9.5:
                image.putpixel((x, y), rgba("#140E24" if d2 <= 4.5 else "#2B1D4A"))
            elif d2 <= 18.5:
                if y <= 7 or x <= 7:
                    image.putpixel((x, y), rgba("#FFE37A"))
                else:
                    image.putpixel((x, y), rgba("#D98C2B"))
            elif d2 <= 25.0 and (x + y) % 2 == 0:
                image.putpixel((x, y), rgba("#7852B8"))
    for x, y in ((5, 4), (4, 5), (10, 11), (11, 10)):
        image.putpixel((x, y), rgba("#FFF6CC"))
    return image


def essence_of_dittany():
    image = Image.new("RGBA", (16, 16), CLEAR)
    # Cork + glass bottle neck
    rect(image, "#6E4726", 7, 2, 8, 3)
    rect(image, "#A06B3B", 7, 2, 7, 3)
    rect(image, "#9EC4D8", 6, 4, 9, 5)
    rect(image, "#DDF2FF", 7, 4, 8, 5)
    # Round bottle body
    spans = {
        6: (5, 10), 7: (4, 11), 8: (3, 12), 9: (3, 12),
        10: (3, 12), 11: (3, 12), 12: (4, 11), 13: (5, 10),
    }
    cells = {(x, y) for y, (l, r) in spans.items() for x in range(l, r + 1)}
    def fill(x, y):
        if y == 6 or x == 4 and y in (7, 8):
            return "#C4E6F5"
        if y >= 8:
            if x <= 6 and y <= 10:
                return "#7EF28A"
            if y >= 12 or x >= 11:
                return "#248C46"
            return "#42C963"
        return "#A8D5EB"
    outlined(image, cells, fill, "#38566E")
    # Bright healing glint inside emerald potion
    image.putpixel((6, 9), rgba("#E4FFE8"))
    image.putpixel((6, 10), rgba("#B8FFC6"))
    return image


def mandrake_seedling():
    image = Image.new("RGBA", (16, 16), CLEAR)
    bulb = {(7, 10), (8, 10), (6, 11), (7, 11), (8, 11), (9, 11), (7, 12), (8, 12), (7, 13)}
    outlined(image, bulb, lambda x, y: "#D0A566" if x <= 7 and y <= 11 else "#A3783E", "#5C401C")
    leaves = {
        (7, 8), (8, 8), (7, 9), (8, 9),
        (4, 6), (5, 6), (5, 7), (6, 7), (6, 8),
        (10, 5), (11, 5), (9, 6), (10, 6), (9, 7), (8, 7),
        (7, 4), (7, 5), (8, 5), (7, 6), (8, 6),
    }
    outlined(image, leaves, lambda x, y: "#7CCB5E" if y <= 6 else "#499B3D", "#1E4A1B")
    return image


def dittany():
    image = Image.new("RGBA", (16, 16), CLEAR)
    bush = {
        (x, y)
        for y in range(6, 14)
        for x in range(3, 13)
        if (x - 7.5) ** 2 / 22.0 + (y - 10.0) ** 2 / 15.0 <= 1.0
    }
    bush |= {(5, 5), (6, 5), (9, 5), (10, 5), (7, 4), (8, 4)}
    def fill(x, y):
        if y >= 11:
            return "#3C6B4E"
        return "#67A37B" if (x + y) % 2 == 0 else "#4F8763"
    outlined(image, bush, fill, "#1E3B29")
    for x, y in ((5, 6), (10, 7), (7, 5), (8, 8)):
        image.putpixel((x, y), rgba("#F4B8D0"))
    for x, y in ((6, 6), (9, 7), (8, 5)):
        image.putpixel((x, y), rgba("#FFF4F8"))
    return image


def tentacula_seeds():
    image = Image.new("RGBA", (16, 16), CLEAR)
    seed_a = {(4, 6), (5, 5), (5, 6), (6, 6), (5, 7), (6, 7), (6, 8), (5, 8), (4, 9), (5, 9), (6, 9)}
    seed_b = {(9, 4), (10, 4), (9, 5), (10, 5), (11, 5), (10, 6), (11, 6), (9, 7), (10, 7), (10, 8)}
    seed_c = {(7, 10), (8, 10), (7, 11), (8, 11), (9, 11), (8, 12), (9, 12), (8, 13)}
    cells = seed_a | seed_b | seed_c
    def fill(x, y):
        if (x, y) in ((5, 6), (10, 5), (8, 11)):
            return "#C8323C"
        return "#7E3C99" if (x + y) % 2 == 0 else "#4F2263"
    outlined(image, cells, fill, "#1C2E1B")
    return image


def moondew():
    image = Image.new("RGBA", (16, 16), CLEAR)
    stem = {(7, 8), (7, 9), (8, 9), (8, 10), (7, 11), (7, 12), (7, 13), (5, 11), (6, 11), (9, 10), (10, 10)}
    for x, y in stem:
        image.putpixel((x, y), rgba("#4A8F5C" if x in (7, 8) else "#67A37B"))
    petals = {
        (7, 3), (8, 3), (7, 4), (8, 4),
        (4, 5), (5, 5), (5, 6), (6, 6),
        (10, 5), (11, 5), (9, 6), (10, 6),
        (5, 8), (6, 8), (9, 8), (10, 8),
        (6, 5), (9, 5), (6, 7), (9, 7), (7, 7), (8, 7),
    }
    outlined(image, petals, lambda x, y: "#DCEEFF" if y <= 4 or x in (5, 10) else "#9CC3EA", "#3D628A")
    for x, y in ((7, 5), (8, 5), (7, 6), (8, 6)):
        image.putpixel((x, y), rgba("#FFF9D0"))
    return image


def screaming_mandrake():
    image = Image.new("RGBA", (16, 16), CLEAR)
    pot = {
        (x, y)
        for y in range(10, 15)
        for x in range(4 + (1 if y >= 12 else 0), 12 - (1 if y >= 12 else 0))
    }
    outlined(image, pot, lambda x, y: "#C86B43" if y == 10 else ("#B25632" if x <= 7 else "#8F3F23"), "#4A1F11")
    head = {(6, 6), (7, 6), (8, 6), (9, 6), (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7), (6, 8), (7, 8), (8, 8), (9, 8), (6, 9), (7, 9), (8, 9), (9, 9)}
    outlined(image, head, lambda x, y: "#D0A566" if x <= 7 else "#B98A4A", "#5C401C")
    for x, y in ((6, 7), (9, 7), (7, 8), (8, 8), (7, 9), (8, 9)):
        image.putpixel((x, y), rgba("#3D2512"))
    leaves = {(4, 3), (5, 4), (6, 4), (7, 3), (8, 3), (7, 4), (8, 4), (7, 5), (8, 5), (9, 4), (10, 4), (11, 3)}
    outlined(image, leaves, lambda x, y: "#7CCB5E" if y <= 3 else "#499B3D", "#1E4A1B")
    return image


def troll_bait():
    image = Image.new("RGBA", (16, 16), CLEAR)
    meat = {
        (x, y)
        for y in range(5, 13)
        for x in range(4, 13)
        if (x, y) not in ((4, 5), (12, 5), (4, 12), (12, 12), (11, 5), (12, 6))
    }
    def fill(x, y):
        if (x, y) in ((7, 8), (8, 9), (9, 8)):
            return "#E87A2A"
        if y <= 7 or x <= 6:
            return "#A84A3A"
        return "#7A2F26"
    outlined(image, meat, fill, "#3E1510")
    bone = {(2, 11), (3, 10), (4, 10), (3, 11), (11, 4), (12, 3), (13, 3), (12, 4)}
    outlined(image, bone, lambda x, y: "#F0EAD8" if y <= 10 else "#C9BEA4", "#6B614F")
    for x, y in ((5, 6), (6, 5), (10, 11)):
        image.putpixel((x, y), rgba("#69A645"))
    return image


def eclipse_offering():
    image = Image.new("RGBA", (16, 16), CLEAR)
    ring = {
        (x, y)
        for y in range(2, 14)
        for x in range(3, 13)
        if 9.0 <= (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 25.0 and not (x >= 9 and 5 <= y <= 10)
    }
    outlined(image, ring, lambda x, y: "#4A2D6E" if x <= 7 else "#2B1845", "#130921")
    core = {(7, 6), (8, 6), (7, 7), (8, 7), (7, 8), (8, 8), (7, 9), (8, 9)}
    outlined(image, core, lambda x, y: "#CFEFFF" if y <= 7 else "#7ED7FF", "#2F68A3")
    for x, y in ((4, 4), (11, 11)):
        image.putpixel((x, y), rgba("#E8BA4A"))
    return image


def spawn_egg(base_light, base_dark, spot_color, edge):
    image = Image.new("RGBA", (16, 16), CLEAR)
    spans = {
        2: (6, 9), 3: (5, 10), 4: (4, 11), 5: (4, 11),
        6: (3, 12), 7: (3, 12), 8: (3, 12), 9: (3, 12),
        10: (3, 12), 11: (3, 12), 12: (4, 11), 13: (5, 10),
    }
    cells = {(x, y) for y, (left, right) in spans.items() for x in range(left, right + 1)}
    outlined(image, cells, lambda x, y: base_light if x + y <= 14 else base_dark, edge)
    spots = {(5, 5), (6, 5), (6, 6), (9, 7), (10, 7), (10, 8), (6, 9), (7, 9), (6, 10), (9, 11), (10, 11)}
    for x, y in spots:
        image.putpixel((x, y), rgba(spot_color))
    image.putpixel((5, 4), rgba("#FFFFFF"))
    return image


IMAGES = {
    "item/spell_book.png": spell_book(),
    "item/spell_book_emblem.png": spell_book_emblem(),
    "item/arcane_insight.png": arcane_insight(),
    "item/moondew_drop.png": moondew_drop(),
    "item/dittany_leaf.png": dittany_leaf(),
    "item/mandrake_root.png": mandrake_root(),
    "item/tentacula_leaf.png": tentacula_leaf(),
    "item/pixie_wing.png": pixie_wing(),
    "item/moonstone.png": moonstone(),
    "item/dementor_shroud.png": dementor_shroud(),
    "item/troll_tusk.png": troll_tusk(),
    "item/troll_whisker.png": troll_whisker(),
    "item/eclipse_core.png": eclipse_core(),
    "item/essence_of_dittany.png": essence_of_dittany(),
    "item/screaming_mandrake.png": screaming_mandrake(),
    "item/mandrake_seedling.png": mandrake_seedling(),
    "item/dittany.png": dittany(),
    "item/tentacula_seeds.png": tentacula_seeds(),
    "item/moondew.png": moondew(),
    "item/cornish_pixie_spawn_egg.png": spawn_egg("#2E86E8", "#1B5EBE", "#8BE9FF", "#0E2D63"),
    "item/niffler_spawn_egg.png": spawn_egg("#4B4452", "#2A2630", "#E59AAE", "#151318"),
    "item/dementor_spawn_egg.png": spawn_egg("#3C3C4E", "#22222D", "#A8A297", "#0F0F16"),
    "item/troll_bait.png": troll_bait(),
    "item/eclipse_offering.png": eclipse_offering(),
    "item/troll_spawn_egg.png": spawn_egg("#7A8472", "#555E4E", "#463628", "#272C24"),
    "item/umbral_archmage_spawn_egg.png": spawn_egg("#3C2258", "#1F1032", "#E6B84C", "#0D0518"),
    "mob_effect/shielded.png": shielded(),
    "mob_effect/stunned.png": stunned(),
}

book = IMAGES["item/spell_book.png"].copy()
emblem = IMAGES["item/spell_book_emblem.png"]
tinted = Image.new("RGBA", emblem.size, CLEAR)
for x in range(16):
    for y in range(16):
        r, g, b, a = emblem.getpixel((x, y))
        tinted.putpixel((x, y), (r, g * 226 // 255, b * 122 // 255, a))
book.alpha_composite(tinted)
for name, image in IMAGES.items():
    target = TEXTURES / name
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)
    print(f"wrote {name}")
if len(sys.argv) > 1:
    previews = [book] + [image for name, image in IMAGES.items() if name not in ("item/spell_book.png", "item/spell_book_emblem.png")]
    sheet = Image.new("RGBA", (len(previews) * 200, 200), (32, 39, 49, 255))
    for index, image in enumerate(previews):
        sheet.alpha_composite(image.resize((image.width * 10, image.height * 10), Image.NEAREST), (index * 200 + 10, 10))
    sheet.save(sys.argv[1])
