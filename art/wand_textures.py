"""Paints the 32x32 novice wand and 64x64 staff textures.

Usage: python art/wand_textures.py <wand|all> [output.png] [preview.png]

Every region is listed pixel by pixel and may not overlap another. The script prints each region
as a UV rectangle in pixels, which is what the Blockbench faces use. The trim and glow regions are
greyscale on purpose: the item model definition tints them with the colours of the wand core.
"""
from pathlib import Path
import sys
from PIL import Image

TEXTURES_DIR = Path(__file__).resolve().parent.parent / "src/main/resources/assets/tcmagic/textures/item"
L0, L1, L2 = "#969696", "#CFCFCF", "#FFFFFF"
W0, W1 = "#F4F8FF", "#FFFFFF"
F0, F1 = "#E6E6E6", "#FFFFFF"
G0, G1, G2, G3 = "#7C7C7C", "#A8A8A8", "#D4D4D4", "#F4F4F4"
C0, C1, C2, C3 = "#A4A4A4", "#C8C8C8", "#E6E6E6", "#FFFFFF"

GLOW_FLARE_10 = [
    [None, None, None, None, F1, F1, None, None, None, None],
    [None, None, None, F0, F1, F1, F0, None, None, None],
    [None, None, None, F0, F1, F1, F0, None, None, None],
    [None, F0, F0, F1, F1, F1, F1, F0, F0, None],
    [F1, F1, F1, F1, F1, F1, F1, F1, F1, F1],
    [F1, F1, F1, F1, F1, F1, F1, F1, F1, F1],
    [None, F0, F0, F1, F1, F1, F1, F0, F0, None],
    [None, None, None, F0, F1, F1, F0, None, None, None],
    [None, None, None, F0, F1, F1, F0, None, None, None],
    [None, None, None, None, F1, F1, None, None, None, None],
]

SHARED = {
    "trim_side": (5, 16, [[L1, L2, L1, L0]]),
    "trim_cap": (5, 18, [[L0, L1, L1, L0], [L1, L2, L1, L1], [L1, L1, L1, L1], [L0, L1, L1, L0]]),
    "glow_core": (16, 0, [[W0, W1, W0], [W1, W1, W1], [W0, W1, W0]]),
    "glow_aura": (20, 0, [[W1, W1], [W1, W1]]),
    "glow_flare": (16, 4, [
        [None, None, F1, F1, None, None],
        [None, F0, F1, F1, F0, None],
        [F1, F1, F1, F1, F1, F1],
        [F1, F1, F1, F1, F1, F1],
        [None, F0, F1, F1, F0, None],
        [None, None, F1, F1, None, None],
    ]),
}


def novice_wand():
    H0, H1, H2, H3 = "#3A2416", "#4E3220", "#654329", "#7A5433"
    S0, S1, S2, S3 = "#6E3B1F", "#8C5230", "#A5673D", "#BC7F4E"
    T1, T2 = "#C08A56", "#D9AD76"
    R0, R1, R2 = "#24150C", "#33200F", "#422A17"
    return {
        "handle_a": (0, 0, [[H2, H3, H1], [H1, H2, H1], [H1, H2, H2], [H2, H1, H1], [H1, H1, H0], [H0, H1, H1], [H1, H2, H1], [H1, H1, H0]]),
        "handle_b": (3, 0, [[H2, H2, H1], [H1, H1, H0], [H1, H0, H1], [H1, H2, H1], [H0, H1, H1], [H1, H0, H1], [H2, H1, H1], [H1, H1, H0]]),
        "shaft_a": (6, 0, [[S3, S3], [S2, S3], [S2, S2], [S3, S2], [S2, S2], [S1, S2], [S2, S2], [S2, S1], [S1, S2], [S1, S1], [S2, S1], [S1, S1], [S1, S0], [S1, S1], [S0, S1]]),
        "shaft_b": (8, 0, [[S3, S2], [S2, S2], [S2, S3], [S2, S2], [S2, S1], [S2, S2], [S1, S2], [S1, S1], [S2, S1], [S1, S1], [S1, S0], [S1, S1], [S0, S1], [S1, S0], [S1, S0]]),
        "tip_a": (10, 0, [[T2], [T2], [T1]]),
        "tip_b": (11, 0, [[T2], [T1], [T1]]),
        "tip_top": (10, 4, [[T2]]),
        "shaft_top": (10, 6, [[S3, S3], [S3, S2]]),
        "knot_face": (13, 0, [[H2, H3], [H1, H2]]),
        "knot_thin": (13, 3, [[H2], [H1]]),
        "pommel_side": (0, 16, [[R1, R2, R1, R0]]),
        "pommel_cap": (0, 18, [[R0, R1, R1, R0], [R1, R2, R1, R1], [R1, R1, R1, R1], [R0, R1, R1, R0]]),
    }


def make_rect(width, height, fill_fn):
    return [[fill_fn(x, y) for x in range(width)] for y in range(height)]


def make_wood_strip(width, height, colors, seed_offset=0):
    rows = []
    for y in range(height):
        row = []
        for x in range(width):
            wave = (y * 3 + x * 5 + seed_offset) % 11
            if (y + seed_offset) % 7 == 0 and x == (y + seed_offset) % width:
                row.append(colors[0])
            elif wave in (1, 6):
                row.append(colors[3])
            elif wave in (2, 4, 8):
                row.append(colors[2])
            elif wave in (0, 5, 9):
                row.append(colors[1])
            else:
                row.append(colors[0])
        rows.append(row)
    return rows


def make_bevel_box(width, height, dark, mid, light, bright):
    rows = []
    for y in range(height):
        row = []
        for x in range(width):
            if x == width - 1 or y == height - 1:
                row.append(dark)
            elif x == 0 and y == 0:
                row.append(bright)
            elif x == 0 or y == 0:
                row.append(light)
            else:
                row.append(mid)
        rows.append(row)
    return rows


def make_crystal_face(width, height):
    rows = []
    for y in range(height):
        row = []
        for x in range(width):
            if y == 0 or (x == 0 and y < height - 1):
                row.append(C3)
            elif x == width - 1 or y == height - 1:
                row.append(C0)
            elif x + y <= (width + height) // 2:
                row.append(C2)
            else:
                row.append(C1)
        rows.append(row)
    return rows


def apprentice_staff():
    D0, D1, D2, D3 = "#23150D", "#321F14", "#442B1C", "#573826"
    S0, S1, S2, S3 = "#54321B", "#6B4225", "#825432", "#9A6740"
    B0, B1, B2, B3 = "#9E8662", "#B89F7A", "#D2BA94", "#E6D2AE"
    V0, V1, V2, V3 = "#265E20", "#39882C", "#56B03D", "#7ED954"
    P0, P1, P2 = "#20130B", "#2D1B10", "#3B2416"

    vine_a = [
        [V2, V3, None, None],
        [V1, V2, V2, None],
        [None, V1, V3, V2],
        [None, None, V1, V2],
        [None, V2, V3, None],
        [V2, V3, V1, None],
        [V1, V2, None, None],
        [None, V1, V2, V3],
        [None, None, V1, V2],
        [V2, None, V1, V3],
    ]
    vine_b = [
        [None, None, V2, V3],
        [None, V2, V3, V1],
        [V2, V3, V1, None],
        [V1, V2, None, None],
        [None, V1, V2, V3],
        [None, None, V1, V2],
        [None, V2, V3, None],
        [V2, V3, V1, None],
        [V1, V2, V2, None],
        [None, V1, V2, V3],
    ]
    leaf_cluster = [
        [None, V2, V3, None, None, None],
        [V1, V2, V3, V2, V1, None],
        [V0, V1, V2, V3, V2, V1],
        [None, V0, V1, V2, V1, None],
        [None, None, None, V0, None, None],
    ]
    return {
        "handle_a": (0, 0, make_wood_strip(4, 17, (D0, D1, D2, D3), 0)),
        "handle_b": (4, 0, make_wood_strip(4, 17, (D0, D1, D2, D3), 3)),
        "shaft_a": (8, 0, make_wood_strip(3, 25, (S0, S1, S2, S3), 1)),
        "shaft_b": (11, 0, make_wood_strip(3, 25, (S0, S1, S2, S3), 4)),
        "cloth_a": (14, 0, [[B1, B2, B3, B2, B1], [B2, B3, B2, B1, B0], [B0, B1, B2, B3, B1], [B1, B2, B1, B2, B0]]),
        "cloth_b": (19, 0, [[B2, B3, B2, B1, B1], [B1, B2, B1, B0, B1], [B2, B2, B3, B2, B0], [B0, B1, B2, B1, B0]]),
        "pommel_side": (14, 5, make_bevel_box(5, 2, P0, P1, P2, P2)),
        "pommel_cap": (14, 8, make_bevel_box(5, 5, P0, P1, P2, P2)),
        "pedestal_side": (20, 5, make_bevel_box(5, 2, S0, S1, S2, S3)),
        "pedestal_cap": (20, 8, make_bevel_box(5, 5, S0, S1, S2, S3)),
        "claw_wood": (14, 14, make_wood_strip(2, 7, (S0, S1, S2, S3), 2)),
        "claw_cap": (17, 14, make_bevel_box(2, 2, S0, S1, S2, S3)),
        "shaft_top": (17, 17, make_bevel_box(3, 3, S0, S1, S2, S3)),
        "vine_a": (26, 0, vine_a),
        "vine_b": (31, 0, vine_b),
        "leaf": (26, 12, leaf_cluster),
        "mote": (33, 12, [[V2, V3], [V1, V2]]),
        "trim_side": (0, 34, make_bevel_box(5, 2, G0, G1, G2, G3)),
        "trim_cap": (0, 37, make_bevel_box(5, 5, G0, G1, G2, G3)),
        "neck_trim_side": (6, 34, make_bevel_box(4, 2, G0, G1, G2, G3)),
        "neck_trim_cap": (6, 37, make_bevel_box(4, 4, G0, G1, G2, G3)),
        "crystal_body": (12, 34, make_crystal_face(5, 6)),
        "crystal_diag": (18, 34, make_crystal_face(4, 7)),
        "crystal_cap": (23, 34, make_crystal_face(5, 5)),
        "glow_aura": (30, 34, make_rect(4, 4, lambda x, y: W1 if (x in (1, 2) and y in (1, 2)) else W0)),
        "glow_flare": (36, 34, GLOW_FLARE_10),
    }


def runed_staff():
    P0, P1, P2 = "#33170D", "#4A2313", "#63321C"
    L_0, L_1, L_2, L_3 = "#21100C", "#301812", "#422219", "#542E22"
    CW0, CW1, CW2, CW3 = "#471111", "#611917", "#7A231E", "#942E26"
    Y0, Y1, Y2, Y3 = "#8C590A", "#C48616", "#F0B632", "#FFE270"
    R = "#FFFFFF"
    RS = "#D4D4D4"

    handle_a = [[L_2, L_3, L_2, L_1, L_1] if y % 2 == 0 else [L_0, L_1, L_1, L_0, L_0] for y in range(16)]
    handle_b = [[L_1, L_2, L_2, L_1, L_0] if y % 2 == 0 else [L_0, L_0, L_1, L_0, L_0] for y in range(16)]
    runes_lower = [
        [None, R, R, None],
        [None, None, RS, None],
        [None, R, None, None],
        [None, R, R, None],
        [None, None, None, None],
    ]
    runes_upper = [
        [None, R, R, None],
        [None, R, None, None],
        [None, R, RS, None],
        [None, None, None, None],
        [None, R, None, R],
        [None, R, R, None],
        [None, None, R, None],
        [None, RS, R, None],
        [None, None, None, None],
        [None, R, R, None],
        [None, None, R, None],
        [None, R, R, None],
        [None, R, None, None],
        [None, None, None, None],
        [None, R, RS, None],
        [None, None, R, None],
        [None, R, R, None],
        [None, None, None, None],
    ]
    return {
        "pommel_side": (0, 0, make_bevel_box(4, 2, P0, P1, P2, P2)),
        "pommel_cap": (0, 3, make_bevel_box(4, 4, P0, P1, P2, P2)),
        "handle_a": (5, 0, handle_a),
        "handle_b": (11, 0, handle_b),
        "shaft_a": (17, 0, make_wood_strip(4, 24, (CW0, CW1, CW2, CW3), 0)),
        "shaft_b": (22, 0, make_wood_strip(4, 24, (CW0, CW1, CW2, CW3), 2)),
        "crown_neck": (27, 0, make_bevel_box(5, 4, Y0, Y1, Y2, Y3)),
        "crown_cup": (27, 5, make_bevel_box(8, 4, Y0, Y1, Y2, Y3)),
        "crown_cup_cap": (27, 10, make_bevel_box(8, 8, Y0, Y1, Y2, Y3)),
        "crown_prong": (36, 0, make_bevel_box(3, 5, Y0, Y1, Y2, Y3)),
        "crown_prong_cap": (36, 6, make_bevel_box(3, 3, Y0, Y1, Y2, Y3)),
        "crown_corner": (40, 0, make_bevel_box(2, 3, Y0, Y1, Y2, Y3)),
        "trim_side": (0, 26, make_bevel_box(7, 3, G0, G1, G2, G3)),
        "trim_cap": (0, 30, make_bevel_box(7, 7, G0, G1, G2, G3)),
        "trim_stud": (8, 26, make_bevel_box(3, 2, G0, G1, G2, G3)),
        "trim_stud_cap": (8, 29, make_bevel_box(3, 3, G0, G1, G2, G3)),
        "runes_lower": (13, 26, runes_lower),
        "runes_upper": (18, 26, runes_upper),
        "crystal_body": (24, 26, make_crystal_face(5, 11)),
        "crystal_tip": (30, 26, make_crystal_face(3, 3)),
        "crystal_facet": (34, 26, make_crystal_face(4, 10)),
        "crystal_cap": (39, 26, make_crystal_face(5, 5)),
        "orbit_cube": (24, 38, make_bevel_box(2, 2, C1, C2, C3, C3)),
        "glow_aura": (28, 38, make_rect(4, 4, lambda x, y: W1 if (x in (1, 2) and y in (1, 2)) else W0)),
        "glow_flare": (34, 38, GLOW_FLARE_10),
    }


def umbral_staff():
    E0, E1, E2, E3 = "#120E0C", "#1B1512", "#261E19", "#342922"
    B0, B1, B2, B3 = "#1A130F", "#261D17", "#342820", "#423329"
    N0, N1, N2 = "#85732A", "#B29D3C", "#DBCA63"
    O0, O1, O2 = "#556324", "#768A34", "#9AB04B"
    U0, U1 = "#29143D", "#4F2875"
    return {
        "pommel_side": (0, 0, make_bevel_box(5, 2, E0, E1, E2, E3)),
        "pommel_cap": (0, 3, make_bevel_box(5, 5, E0, E1, E2, E3)),
        "handle_a": (6, 0, make_wood_strip(4, 16, (E0, E1, E2, E3), 1)),
        "handle_b": (10, 0, make_wood_strip(4, 16, (E0, E1, E2, E3), 4)),
        "shaft_a": (15, 0, make_wood_strip(3, 26, (B0, B1, B2, B3), 0)),
        "shaft_b": (18, 0, make_wood_strip(3, 26, (B0, B1, B2, B3), 3)),
        "node_gold": (22, 0, make_bevel_box(2, 2, N0, N1, N2, N2)),
        "node_olive": (25, 0, make_bevel_box(2, 2, O0, O1, O2, O2)),
        "umbral_mote": (28, 0, [[U0, U1], [U1, U0]]),
        "lantern_base": (22, 4, make_bevel_box(11, 2, E0, E1, E2, E3)),
        "lantern_base_cap": (22, 7, make_bevel_box(11, 11, E0, E1, E2, E3)),
        "lantern_pillar": (34, 0, make_wood_strip(2, 13, (E0, E1, E2, E3), 2)),
        "lantern_rail": (37, 0, make_bevel_box(11, 2, E0, E1, E2, E3)),
        "lantern_rail_cap": (37, 3, make_bevel_box(11, 2, E0, E1, E2, E3)),
        "lantern_short": (37, 6, make_bevel_box(7, 2, E0, E1, E2, E3)),
        "trim_side": (0, 28, make_bevel_box(7, 3, G0, G1, G2, G3)),
        "trim_cap": (0, 32, make_bevel_box(7, 7, G0, G1, G2, G3)),
        "lantern_trim_side": (8, 28, make_bevel_box(6, 2, G0, G1, G2, G3)),
        "lantern_trim_cap": (8, 31, make_bevel_box(6, 6, G0, G1, G2, G3)),
        "crystal_cube": (16, 28, [
            [C2, C3, C3, C2, C1, C0],
            [C3, C3, C3, C3, C2, C1],
            [C3, C3, C3, C3, C2, C1],
            [C2, C3, C3, C2, C1, C0],
            [C1, C2, C2, C1, C1, C0],
            [C0, C1, C1, C0, C0, C0],
        ]),
        "glow_aura": (24, 28, make_rect(4, 4, lambda x, y: W1 if (x in (1, 2) and y in (1, 2)) else W0)),
        "glow_flare": (30, 28, GLOW_FLARE_10),
    }


def archmage_staff():
    D0, D1, D2, D3 = "#20140E", "#2F1E15", "#40291D", "#523627"
    Y0, Y1, Y2, Y3 = "#8F5A0B", "#C98B17", "#F3BA36", "#FFE87C"
    V0, V1, V2, V3 = "#184718", "#2B7526", "#45A335", "#76DE54"
    R = "#FFFFFF"
    RS = "#D8D8D8"

    def vine_coil(offset):
        rows = []
        for y in range(11):
            row = []
            band = (y + offset) % 6
            for x in range(6):
                if (band in (0, 1, 2) and (x + y + offset) % 4 != 3) or (band == 3 and x in (1, 2, 3, 4)):
                    shade = (x + y) % 4
                    row.append((V0, V1, V2, V3)[shade])
                else:
                    row.append(None)
            rows.append(row)
        return rows

    def rune_strip(seed_offset):
        rows = []
        for y in range(36):
            mod = (y + seed_offset) % 6
            if mod == 0:
                rows.append([None, R, R, None])
            elif mod == 1:
                rows.append([None, R, None, None])
            elif mod == 2:
                rows.append([None, R, RS, None])
            elif mod == 3:
                rows.append([None, None, R, None])
            elif mod == 4:
                rows.append([None, R, R, None])
            else:
                rows.append([None, None, None, None])
        return rows

    crown_gem = [
        [None, C2, C3, None],
        [C2, C3, C3, C1],
        [C1, C3, C2, C0],
        [C1, C2, C1, C0],
        [None, C1, C0, None],
    ]
    star_sparkle = [
        [None, None, R, None, None],
        [None, None, R, None, None],
        [R, R, R, R, R],
        [None, None, R, None, None],
        [None, None, R, None, None],
    ]
    return {
        "shaft_a": (0, 0, make_wood_strip(4, 36, (D0, D1, D2, D3), 0)),
        "shaft_b": (5, 0, make_wood_strip(4, 36, (D0, D1, D2, D3), 3)),
        "runes_a": (10, 0, rune_strip(0)),
        "runes_b": (15, 0, rune_strip(2)),
        "vine_a": (20, 0, vine_coil(0)),
        "vine_b": (27, 0, vine_coil(3)),
        "leaf_bud": (20, 12, [[None, V2, V3], [V1, V2, V3], [V0, V1, None]]),
        "gold_band": (34, 0, make_bevel_box(8, 2, Y0, Y1, Y2, Y3)),
        "gold_band_cap": (34, 3, make_bevel_box(8, 8, Y0, Y1, Y2, Y3)),
        "crown_pedestal": (43, 0, make_bevel_box(5, 3, Y0, Y1, Y2, Y3)),
        "crown_bowl": (43, 4, make_bevel_box(10, 4, Y0, Y1, Y2, Y3)),
        "crown_bowl_cap": (43, 9, make_bevel_box(10, 10, Y0, Y1, Y2, Y3)),
        "crown_arch": (54, 0, make_bevel_box(5, 6, Y0, Y1, Y2, Y3)),
        "crown_arch_cap": (54, 7, make_bevel_box(5, 3, Y0, Y1, Y2, Y3)),
        "orbit_gold": (54, 11, make_bevel_box(2, 2, Y1, Y2, Y3, Y3)),
        "base_trim_side": (0, 38, make_bevel_box(6, 5, G0, G1, G2, G3)),
        "base_trim_cap": (0, 44, make_bevel_box(6, 6, G0, G1, G2, G3)),
        "upper_trim_side": (7, 38, make_bevel_box(7, 4, G0, G1, G2, G3)),
        "upper_trim_cap": (7, 43, make_bevel_box(7, 7, G0, G1, G2, G3)),
        "crown_gem": (16, 38, crown_gem),
        "crystal_body": (21, 38, make_crystal_face(6, 11)),
        "crystal_tip": (28, 38, make_crystal_face(4, 3)),
        "crystal_facet": (33, 38, make_crystal_face(5, 11)),
        "crystal_cap": (39, 38, make_crystal_face(6, 6)),
        "orbit_crystal": (16, 45, make_bevel_box(2, 2, C1, C2, C3, C3)),
        "star_sparkle": (16, 49, star_sparkle),
        "glow_aura": (47, 38, make_rect(4, 4, lambda x, y: W1 if (x in (1, 2) and y in (1, 2)) else W0)),
        "glow_flare": (53, 38, GLOW_FLARE_10),
    }


WANDS = {
    "novice_wand": (32, lambda: novice_wand() | SHARED),
    "apprentice_staff": (64, apprentice_staff),
    "runed_staff": (64, runed_staff),
    "umbral_staff": (64, umbral_staff),
    "archmage_staff": (64, archmage_staff),
}


def rgba(color):
    if color is None:
        return (0, 0, 0, 0)
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def render_wand(wand_name, output, preview=None):
    size, builder = WANDS[wand_name]
    regions = builder()
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    used = set()
    uvs = {}
    for name, (left, top, rows) in regions.items():
        width = len(rows[0])
        height = len(rows)
        if left + width > size or top + height > size:
            raise SystemExit(f"{wand_name}.{name} exceeds {size}x{size} bounds")
        for dy, row in enumerate(rows):
            if len(row) != width:
                raise SystemExit(f"{wand_name}.{name} row {dy} has mismatched width")
            for dx, color in enumerate(row):
                pos = (left + dx, top + dy)
                if pos in used:
                    raise SystemExit(f"{wand_name}.{name} overlaps another region at {pos}")
                used.add(pos)
                image.putpixel(pos, rgba(color))
        uvs[name] = [left, top, left + width, top + height]
    Path(output).parent.mkdir(parents=True, exist_ok=True)
    image.save(output)
    if preview is not None:
        image.resize((320, 320), Image.NEAREST).save(preview)
    return image, uvs


def main():
    target = sys.argv[1] if len(sys.argv) > 1 else "all"
    if target == "all":
        previews = []
        for name in WANDS:
            out = TEXTURES_DIR / f"{name}.png"
            image, _ = render_wand(name, out)
            previews.append(image)
            print(f"wrote {out}")
        if len(sys.argv) > 2:
            sheet = Image.new("RGBA", (len(previews) * 200, 200), (32, 39, 49, 255))
            for idx, img in enumerate(previews):
                sheet.alpha_composite(img.resize((180, 180), Image.NEAREST), (idx * 200 + 10, 10))
            sheet.save(sys.argv[2])
    else:
        output = sys.argv[2]
        preview = sys.argv[3] if len(sys.argv) > 3 else None
        _, uvs = render_wand(target, output, preview)
        for name, rect in uvs.items():
            print(f"{name}: {rect}")


if __name__ == "__main__":
    main()
