"""Generates or imports arcane-grimoire UI textures for the main magic panel.

When matching source art exists under ``art/ui-source/<name>.png`` (with pure magenta
``#FF00FF`` background), elements are extracted by bounding box, resized to target pixel
dimensions, and snapped to the grimoire palette. Otherwise crisp placeholder pixel-art
textures of the exact same dimensions and layout are painted directly.

Usage: python art/ui_panel_textures.py
"""
from collections import deque
import json
from pathlib import Path
import sys

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SOURCE_DIR = ROOT / "art" / "ui-source"
OUT_DIR = ROOT / "src" / "main" / "resources" / "assets" / "tcmagic" / "textures" / "gui" / "panel"
SPRITE_DIR = ROOT / "src" / "main" / "resources" / "assets" / "tcmagic" / "textures" / "gui" / "sprites" / "panel"

CLEAR = (0, 0, 0, 0)

PALETTE = {
    "shadow": (8, 11, 20, 255),
    "navy": (12, 16, 32, 255),
    "indigo": (20, 26, 46, 255),
    "indigo_mid": (27, 35, 61, 255),
    "indigo_hi": (36, 47, 82, 255),
    "gold_dark": (122, 90, 34, 255),
    "gold": (201, 162, 74, 255),
    "gold_hi": (242, 217, 138, 255),
    "cyan_dark": (43, 126, 168, 255),
    "cyan": (124, 232, 255, 255),
    "cyan_hi": (216, 248, 255, 255),
    "violet_dark": (70, 50, 110, 255),
    "violet": (107, 79, 160, 255),
    "violet_hi": (146, 118, 202, 255),
    "iron_dark": (36, 43, 62, 255),
    "iron": (56, 66, 94, 255),
    "iron_hi": (88, 102, 138, 255),
}

QUANTIZE_COLORS = [rgba[:3] for rgba in PALETTE.values()]


def is_magenta(rgb):
    r, g, b = rgb[:3]
    return r >= 180 and b >= 180 and g <= 90 and (min(r, b) - g) >= 80


def strip_magenta_and_quantize(img):
    rgba = img.convert("RGBA")
    px = rgba.load()
    w, h = rgba.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a < 128 or is_magenta((r, g, b)):
                px[x, y] = CLEAR
            else:
                best = min(
                    QUANTIZE_COLORS,
                    key=lambda c: (c[0] - r) ** 2 + (c[1] - g) ** 2 + (c[2] - b) ** 2,
                )
                px[x, y] = (*best, 255)
    return rgba


def find_components(rgba, min_pixels=12):
    w, h = rgba.size
    px = rgba.load()
    visited = [[False] * w for _ in range(h)]
    boxes = []
    for y in range(h):
        for x in range(w):
            if visited[y][x] or px[x, y][3] == 0:
                continue
            q = deque([(x, y)])
            visited[y][x] = True
            min_x = max_x = x
            min_y = max_y = y
            count = 0
            while q:
                cx, cy = q.popleft()
                count += 1
                min_x = min(min_x, cx)
                max_x = max(max_x, cx)
                min_y = min(min_y, cy)
                max_y = max(max_y, cy)
                for nx, ny in ((cx - 1, cy), (cx + 1, cy), (cx, cy - 1), (cx, cy + 1)):
                    if 0 <= nx < w and 0 <= ny < h and not visited[ny][nx] and px[nx, ny][3] > 0:
                        visited[ny][nx] = True
                        q.append((nx, ny))
            if count >= min_pixels:
                boxes.append((min_x, min_y, max_x + 1, max_y + 1))
    return boxes


def fit_box(rgba, box, target_w, target_h):
    crop = rgba.crop(box)
    return crop.resize((target_w, target_h), Image.NEAREST)


def draw_rect(px, x0, y0, w, h, color):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            px[x, y] = color


def draw_outline(px, x0, y0, w, h, top_left, bottom_right=None):
    if bottom_right is None:
        bottom_right = top_left
    for x in range(x0, x0 + w):
        px[x, y0] = top_left
        px[x, y0 + h - 1] = bottom_right
    for y in range(y0, y0 + h):
        px[x0, y] = top_left
        px[x0 + w - 1, y] = bottom_right


def draw_corner_gem(px, cx, cy):
    for dy in range(-2, 3):
        for dx in range(-2, 3):
            dist = abs(dx) + abs(dy)
            if dist <= 2:
                if dist == 0:
                    px[cx + dx, cy + dy] = PALETTE["cyan_hi"]
                elif dist == 1:
                    px[cx + dx, cy + dy] = PALETTE["cyan"]
                else:
                    px[cx + dx, cy + dy] = PALETTE["cyan_dark"]


def paint_frame_sprite():
    w, h = 64, 64
    img = Image.new("RGBA", (w, h), PALETTE["indigo"])
    px = img.load()

    # Header band (kept inside the 32px top border so it never stretches vertically)
    draw_rect(px, 4, 4, w - 8, 25, PALETTE["navy"])

    # Header divider line
    draw_rect(px, 5, 29, w - 10, 1, PALETTE["gold_dark"])
    draw_rect(px, 6, 30, w - 12, 1, PALETTE["shadow"])

    # Outer ornate gold frame
    draw_outline(px, 0, 0, w, h, PALETTE["shadow"])
    draw_outline(px, 1, 1, w - 2, h - 2, PALETTE["gold_hi"], PALETTE["gold_dark"])
    draw_outline(px, 2, 2, w - 4, h - 4, PALETTE["gold"])
    draw_outline(px, 3, 3, w - 6, h - 6, PALETTE["gold_dark"], PALETTE["gold_hi"])
    draw_outline(px, 4, 4, w - 8, h - 8, PALETTE["shadow"])

    # Corner flourishes and cyan crystals strictly inside 14px left/right and 32px top / 14px bottom borders
    for cx, cy in ((5, 5), (w - 6, 5), (5, h - 6), (w - 6, h - 6)):
        sx = 1 if cx < w // 2 else -1
        sy = 1 if cy < h // 2 else -1
        for i in range(7):
            px[cx + sx * i, cy] = PALETTE["gold_hi"]
            px[cx, cy + sy * i] = PALETTE["gold_hi"]
        draw_corner_gem(px, cx + sx * 2, cy + sy * 2)
    return img


def paint_panel_tabs():
    w, th = 88, 22
    img = Image.new("RGBA", (w, th * 3), CLEAR)
    px = img.load()
    states = [
        ("navy", "gold_dark", "gold_dark", False),
        ("indigo_mid", "gold", "gold", False),
        ("indigo", "gold_hi", "gold", True),
    ]
    for idx, (fill, edge_hi, edge_lo, selected) in enumerate(states):
        y0 = idx * th
        for y in range(th):
            inset = 3 - y if y < 3 else 0
            for x in range(inset, w - inset):
                if y == 0 or x == inset or x == w - 1 - inset:
                    px[x, y0 + y] = PALETTE[edge_hi]
                elif y == th - 1:
                    px[x, y0 + y] = PALETTE["shadow"] if selected else PALETTE[edge_lo]
                elif y == 1 or x == inset + 1 or x == w - 2 - inset:
                    px[x, y0 + y] = PALETTE[edge_lo]
                else:
                    px[x, y0 + y] = PALETTE[fill]
        if selected:
            for x in range(10, w - 10):
                px[x, y0 + 1] = PALETTE["cyan"]
            draw_corner_gem(px, w // 2, y0 + 2)
    return img


def paint_list_rows():
    w, rh = 118, 22
    img = Image.new("RGBA", (w, rh * 3), CLEAR)
    px = img.load()
    states = [
        ("navy", "indigo_mid", "shadow", False),
        ("indigo_mid", "gold_dark", "shadow", False),
        ("indigo_hi", "gold_hi", "gold", True),
    ]
    for idx, (fill, edge_hi, edge_lo, selected) in enumerate(states):
        y0 = idx * rh
        draw_rect(px, 0, y0, w, rh, PALETTE[fill])
        # Recessed icon pocket at left 22x22
        draw_rect(px, 1, y0 + 1, 20, rh - 2, PALETTE["shadow"])
        draw_rect(px, 2, y0 + 2, 18, rh - 4, PALETTE["navy"])
        draw_outline(px, 0, y0, w, rh, PALETTE[edge_hi], PALETTE[edge_lo])
        draw_rect(px, 21, y0 + 2, 1, rh - 4, PALETTE[edge_lo])
        if selected:
            # Left gold arrowhead + bottom cyan glow
            for dy in (-2, -1, 0, 1, 2):
                px[1, y0 + 11 + dy] = PALETTE["gold_hi"]
            for dy in (-1, 0, 1):
                px[2, y0 + 11 + dy] = PALETTE["gold_hi"]
            px[3, y0 + 11] = PALETTE["cyan"]
            draw_rect(px, 22, y0 + rh - 2, w - 24, 1, PALETTE["cyan_dark"])
    return img


def paint_icon_frames():
    s = 22
    img = Image.new("RGBA", (s * 3, s), CLEAR)
    px = img.load()
    configs = [
        ("gold", "gold_dark", False, False),
        ("gold_hi", "gold", True, False),
        ("iron_hi", "iron", False, True),
    ]
    for idx, (outer, inner, selected, locked) in enumerate(configs):
        x0 = idx * s
        draw_rect(px, x0, 0, s, s, PALETTE[outer])
        draw_outline(px, x0, 0, s, s, PALETTE["shadow"])
        draw_outline(px, x0 + 1, 1, s - 2, s - 2, PALETTE[outer], PALETTE[inner])
        draw_outline(px, x0 + 2, 2, s - 4, s - 4, PALETTE[inner])
        draw_rect(px, x0 + 3, 3, s - 6, s - 6, PALETTE["navy"])
        if selected:
            draw_outline(px, x0 + 2, 2, s - 4, s - 4, PALETTE["cyan_dark"])
            for gx, gy in ((x0 + 11, 1), (x0 + 11, s - 2), (x0 + 1, 11), (x0 + s - 2, 11)):
                px[gx, gy] = PALETTE["cyan"]
                px[gx, gy - 1 if gy == 11 else gy] = PALETTE["cyan_hi"]
        if locked:
            # Padlock in bottom-right corner
            lx, ly = x0 + 13, 12
            draw_rect(px, lx + 1, ly, 5, 4, PALETTE["iron_hi"])
            draw_rect(px, lx + 2, ly + 1, 3, 3, CLEAR)
            draw_rect(px, lx, ly + 3, 7, 6, PALETTE["gold_dark"])
            draw_outline(px, lx, ly + 3, 7, 6, PALETTE["shadow"])
            px[lx + 3, ly + 5] = PALETTE["shadow"]
            px[lx + 3, ly + 6] = PALETTE["shadow"]
    return img


def paint_list_row_sprite(state_name):
    w, rh = 48, 22
    img = Image.new("RGBA", (w, rh), CLEAR)
    px = img.load()
    styles = {
        "normal": ("navy", "indigo_mid", "shadow", False),
        "hovered": ("indigo_mid", "gold_dark", "shadow", False),
        "selected": ("indigo_hi", "gold_hi", "gold", True),
    }
    fill, edge_hi, edge_lo, selected = styles[state_name]
    draw_rect(px, 0, 0, w, rh, PALETTE[fill])
    # Recessed 20x20 icon pocket at left (inside 23px left nine-slice border)
    draw_rect(px, 1, 1, 20, rh - 2, PALETTE["shadow"])
    draw_rect(px, 2, 2, 18, rh - 4, PALETTE["navy"])
    draw_outline(px, 0, 0, w, rh, PALETTE[edge_hi], PALETTE[edge_lo])
    draw_rect(px, 21, 2, 1, rh - 4, PALETTE[edge_lo])
    if selected:
        for dy in (-2, -1, 0, 1, 2):
            px[1, 11 + dy] = PALETTE["gold_hi"]
        for dy in (-1, 0, 1):
            px[2, 11 + dy] = PALETTE["gold_hi"]
        px[3, 11] = PALETTE["cyan"]
        draw_rect(px, 22, rh - 2, w - 24, 1, PALETTE["cyan_dark"])
    return img


def paint_card_sprite(state_name):
    w, h = 32, 32
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    styles = {
        "normal": ("navy", "indigo_hi", "shadow", "gold_dark"),
        "hovered": ("indigo_mid", "gold_hi", "gold_dark", "cyan"),
        "locked": ("shadow", "iron", "shadow", "iron_dark"),
    }
    fill, edge_hi, edge_lo, accent = styles[state_name]
    draw_rect(px, 1, 1, w - 2, h - 2, PALETTE[fill])
    draw_outline(px, 0, 0, w, h, PALETTE["shadow"])
    draw_outline(px, 1, 1, w - 2, h - 2, PALETTE[edge_hi], PALETTE[edge_lo])
    draw_outline(px, 2, 2, w - 4, h - 4, PALETTE[edge_lo])
    for cx, cy in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
        px[cx, cy] = PALETTE[accent]
    return img


def paint_node(shape, state, size):
    img = Image.new("RGBA", (size, size), CLEAR)
    px = img.load()
    c = (size - 1) / 2.0
    if state == "locked":
        rim_outer, rim_inner, core = PALETTE["iron"], PALETTE["iron_hi"], PALETTE["navy"]
        glow = None
    elif state == "available":
        rim_outer, rim_inner, core = PALETTE["cyan"], PALETTE["gold"], PALETTE["indigo"]
        glow = PALETTE["cyan_dark"]
    else:
        rim_outer, rim_inner, core = PALETTE["gold_hi"], PALETTE["gold"], PALETTE["indigo"]
        glow = PALETTE["cyan"]

    for y in range(size):
        for x in range(size):
            dx = abs(x - c)
            dy = abs(y - c)
            if shape == "circle":
                d = (dx * dx + dy * dy) ** 0.5
                r = size / 2.0 - 0.5
            elif shape == "diamond":
                d = dx + dy
                r = size / 2.0 - 0.4
            else:
                # 8-pointed star: max of square and rotated diamond
                d_sq = max(dx, dy)
                d_dia = (dx + dy) * 0.72
                d = min(d_sq, d_dia) * 0.85 + ((dx * dx + dy * dy) ** 0.5) * 0.15
                r = size / 2.0 - 1.2
            if d > r:
                continue
            if d > r - 1.3:
                px[x, y] = rim_outer
            elif d > r - 3.0:
                px[x, y] = rim_inner
            elif glow and d > r - 4.2:
                px[x, y] = glow
            else:
                px[x, y] = core

    if state == "chosen":
        ci = size // 2
        for sx, sy in ((ci, 2), (ci, size - 3), (2, ci), (size - 3, ci)):
            px[sx, sy] = PALETTE["gold_hi"]
    return img


def paint_talent_nodes():
    # 90x76: 3 columns x 30px; row 0 = 20px circles (centered +5), row 1 = 26px diamonds (+2), row 2 = 30px stars
    img = Image.new("RGBA", (90, 76), CLEAR)
    shapes = [("circle", 20, 0), ("diamond", 26, 20), ("star", 30, 46)]
    states = ["locked", "available", "chosen"]
    for shape, size, y0 in shapes:
        x_pad = (30 - size) // 2
        for col, state in enumerate(states):
            node = paint_node(shape, state, size)
            img.alpha_composite(node, (col * 30 + x_pad, y0))
    return img


def paint_widgets():
    img = Image.new("RGBA", (200, 82), CLEAR)
    px = img.load()
    # Buttons 64x16 at y=0, 16, 32
    btn_specs = [
        (0, "navy", "gold_dark", "shadow", 0),
        (16, "indigo_mid", "gold_hi", "gold", 0),
        (32, "shadow", "gold", "gold_dark", 1),
    ]
    for y0, fill, hi, lo, shift in btn_specs:
        draw_rect(px, 0, y0 + shift, 64, 16 - shift, PALETTE[fill])
        draw_outline(px, 0, y0 + shift, 64, 16 - shift, PALETTE[hi], PALETTE[lo])
        draw_outline(px, 1, y0 + 1 + shift, 62, 14 - shift, PALETTE[lo])

    # Progress bar frame 200x9 at y=48
    draw_rect(px, 0, 48, 200, 9, PALETTE["shadow"])
    draw_outline(px, 0, 48, 200, 9, PALETTE["gold_dark"], PALETTE["gold"])
    draw_rect(px, 1, 49, 2, 7, PALETTE["gold"])
    draw_rect(px, 197, 49, 2, 7, PALETTE["gold"])

    # Progress bar fill 196x5 at y=57
    draw_rect(px, 0, 57, 196, 5, PALETTE["cyan_dark"])
    draw_rect(px, 0, 57, 196, 2, PALETTE["cyan"])
    draw_rect(px, 0, 57, 196, 1, PALETTE["cyan_hi"])

    # Tag pill plate 28x11 at y=62
    draw_rect(px, 1, 63, 26, 9, PALETTE["violet_dark"])
    draw_outline(px, 1, 63, 26, 9, PALETTE["violet_hi"], PALETTE["violet"])
    draw_rect(px, 2, 62, 24, 1, PALETTE["violet_hi"])
    draw_rect(px, 2, 72, 24, 1, PALETTE["violet"])
    draw_rect(px, 0, 64, 1, 7, PALETTE["violet_hi"])
    draw_rect(px, 27, 64, 1, 7, PALETTE["violet"])

    # Ornamental divider 200x9 at y=73
    draw_rect(px, 6, 77, 188, 1, PALETTE["gold"])
    draw_rect(px, 20, 76, 160, 1, PALETTE["gold_dark"])
    draw_rect(px, 20, 78, 160, 1, PALETTE["gold_dark"])
    draw_corner_gem(px, 100, 77)
    return img


def import_from_source(name):
    src = SOURCE_DIR / f"{name}.png"
    if not src.exists():
        return None
    cleaned = strip_magenta_and_quantize(Image.open(src))
    boxes = find_components(cleaned)
    if name == "panel_tabs" and len(boxes) >= 3:
        rows = sorted(boxes, key=lambda b: b[1])[:3]
        out = Image.new("RGBA", (88, 66), CLEAR)
        for i, b in enumerate(rows):
            out.alpha_composite(fit_box(cleaned, b, 88, 22), (0, i * 22))
        return out
    if name == "list_rows" and len(boxes) >= 3:
        rows = sorted(boxes, key=lambda b: b[1])[:3]
        out = Image.new("RGBA", (118, 66), CLEAR)
        for i, b in enumerate(rows):
            out.alpha_composite(fit_box(cleaned, b, 118, 22), (0, i * 22))
        return out
    if name == "icon_frames" and len(boxes) >= 3:
        cols = sorted(boxes, key=lambda b: b[0])[:3]
        out = Image.new("RGBA", (66, 22), CLEAR)
        for i, b in enumerate(cols):
            out.alpha_composite(fit_box(cleaned, b, 22, 22), (i * 22, 0))
        return out
    if name == "talent_nodes" and len(boxes) >= 9:
        sorted_y = sorted(boxes, key=lambda b: b[1])[:9]
        out = Image.new("RGBA", (90, 76), CLEAR)
        row_specs = [(20, 0), (26, 20), (30, 46)]
        for r_idx, (size, y0) in enumerate(row_specs):
            row_cols = sorted(sorted_y[r_idx * 3 : (r_idx + 1) * 3], key=lambda b: b[0])
            x_pad = (30 - size) // 2
            for c_idx, b in enumerate(row_cols):
                out.alpha_composite(fit_box(cleaned, b, size, size), (c_idx * 30 + x_pad, y0))
        return out
    if name == "widgets" and len(boxes) >= 7:
        pieces = sorted(boxes, key=lambda b: b[1])[:7]
        targets = [(64, 16, 0), (64, 16, 16), (64, 16, 32), (200, 9, 48), (196, 5, 57), (28, 11, 62), (200, 9, 73)]
        out = Image.new("RGBA", (200, 82), CLEAR)
        for b, (tw, th, y0) in zip(pieces, targets):
            out.alpha_composite(fit_box(cleaned, b, tw, th), (0, y0))
        return out
    return None


GENERATORS = {
    "panel_tabs": paint_panel_tabs,
    "list_rows": paint_list_rows,
    "icon_frames": paint_icon_frames,
    "talent_nodes": paint_talent_nodes,
    "widgets": paint_widgets,
}

SPRITE_GENERATORS = {
    "frame": (paint_frame_sprite, {"left": 14, "top": 32, "right": 14, "bottom": 14}),
    "list_row": (lambda: paint_list_row_sprite("normal"), {"left": 23, "top": 4, "right": 4, "bottom": 4}),
    "list_row_hovered": (lambda: paint_list_row_sprite("hovered"), {"left": 23, "top": 4, "right": 4, "bottom": 4}),
    "list_row_selected": (lambda: paint_list_row_sprite("selected"), {"left": 23, "top": 4, "right": 4, "bottom": 4}),
    "card": (lambda: paint_card_sprite("normal"), 6),
    "card_hovered": (lambda: paint_card_sprite("hovered"), 6),
    "card_locked": (lambda: paint_card_sprite("locked"), 6),
}


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    SPRITE_DIR.mkdir(parents=True, exist_ok=True)
    for name, generator in GENERATORS.items():
        imported = import_from_source(name)
        image = imported if imported is not None else generator()
        target = OUT_DIR / f"{name}.png"
        image.save(target)
        mode = "imported" if imported is not None else "placeholder"
        print(f"wrote {target.relative_to(ROOT)} ({image.size[0]}x{image.size[1]}, {mode})")
    for name, (generator, border) in SPRITE_GENERATORS.items():
        image = generator()
        png_target = SPRITE_DIR / f"{name}.png"
        image.save(png_target)
        mcmeta = {
            "gui": {
                "scaling": {
                    "type": "nine_slice",
                    "width": image.size[0],
                    "height": image.size[1],
                    "border": border,
                }
            }
        }
        mcmeta_target = SPRITE_DIR / f"{name}.png.mcmeta"
        mcmeta_target.write_text(json.dumps(mcmeta, indent=2) + "\n", encoding="utf-8", newline="\n")
        print(f"wrote {png_target.relative_to(ROOT)} ({image.size[0]}x{image.size[1]}) + mcmeta")
    art_dir = str(Path(__file__).resolve().parent)
    if art_dir not in sys.path:
        sys.path.insert(0, art_dir)
    import ui_textures
    ui_textures.generate_all()


if __name__ == "__main__":
    main()
