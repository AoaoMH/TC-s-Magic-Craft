"""Paints the flat textures: the spell book (base and tintable emblem) and the status effect icons.

Usage: python art/flat_textures.py <preview.png>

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


IMAGES = {
    "item/spell_book.png": spell_book(),
    "item/spell_book_emblem.png": spell_book_emblem(),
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
previews = [book, IMAGES["mob_effect/shielded.png"], IMAGES["mob_effect/stunned.png"]]
sheet = Image.new("RGBA", (len(previews) * 200, 200), (32, 39, 49, 255))
for index, image in enumerate(previews):
    sheet.alpha_composite(image.resize((image.width * 10, image.height * 10), Image.NEAREST), (index * 200 + 10, 10))
for name, image in IMAGES.items():
    target = TEXTURES / name
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)
    print(f"wrote {name}")
sheet.save(sys.argv[1])
