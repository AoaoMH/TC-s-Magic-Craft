"""Paints the 32x32 wand textures.

Usage: python art/wand_textures.py <wood> <output.png> <preview.png>

Every region is listed pixel by pixel and may not overlap another. The script prints each region
as a UV rectangle in pixels, which is what the Blockbench faces use. The trim and glow regions are
greyscale on purpose: the item model definition tints them with the colours of the wand core.
"""
import sys
from PIL import Image

L0, L1, L2 = "#969696", "#CFCFCF", "#FFFFFF"
W0, W1 = "#F4F8FF", "#FFFFFF"
F0, F1 = "#E6E6E6", "#FFFFFF"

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


def holly():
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


def vine():
    V0, V1, V2, V3 = "#8A6A3A", "#A8854C", "#C2A061", "#D8BA7C"
    P0, P1, P2, P3 = "#B08F56", "#C9AA6B", "#DDC283", "#EBD69C"
    E0, E1 = "#E6D29A", "#F2E2B0"
    K0, K1, K2 = "#6E5230", "#8A6A3A", "#A8854C"
    G1, G2, G3 = "#44802F", "#5FA53F", "#86C65A"
    return {
        "handle_a": (0, 0, [[V2, V3, V1], [V2, V2, V1], [V1, V2, V1], [V2, V2, V0], [V2, V3, V1], [V1, V2, V1], [V2, V2, V1], [V1, V2, V0]]),
        "handle_b": (3, 0, [[V2, V2, V1], [V1, V2, V0], [V2, V1, V1], [V1, V2, V1], [V2, V2, V0], [V1, V1, V1], [V2, V2, V1], [V1, V1, V0]]),
        "shaft_a": (6, 0, [[P3, P2], [P3, P2], [P2, P2], [P3, P1], [P2, P2], [P2, P1], [P3, P2], [P2, P1], [P2, P2], [P2, P1]]),
        "shaft_b": (8, 0, [[P2, P2], [P3, P1], [P2, P1], [P2, P2], [P2, P1], [P1, P1], [P2, P2], [P2, P1], [P1, P1], [P2, P0]]),
        "tip_a": (10, 0, [[E1], [E1], [E1], [E0], [E1], [E0], [E0], [P3]]),
        "tip_b": (11, 0, [[E1], [E0], [E1], [E0], [E0], [E0], [P3], [P3]]),
        "tip_top": (13, 0, [[E1]]),
        "shaft_top": (13, 2, [[P3, P3], [P3, P2]]),
        "wrap_face": (13, 5, [[G2, G3], [G1, G2]]),
        "wrap_thin": (13, 8, [[G2], [G1]]),
        "wrap_flat": (13, 11, [[G2, G1]]),
        "node_side": (0, 12, [[K2, K2, K1]]),
        "node_cap": (0, 14, [[K1, K2, K1], [K2, K2, K1], [K1, K1, K0]]),
        "pommel_side": (0, 18, [[K1, K2, K2, K1], [K0, K1, K1, K0]]),
        "pommel_cap": (0, 21, [[K0, K1, K1, K0], [K1, K2, K1, K1], [K1, K1, K1, K1], [K0, K1, K1, K0]]),
    }


def hawthorn():
    D0, D1, D2, D3 = "#17120F", "#221A15", "#30251D", "#40322A"
    W0, W1, W2, W3 = "#3B211A", "#4D2C22", "#623A2C", "#774938"
    X0, X1 = "#8A5A45", "#9C6B54"
    N1, N2 = "#D9CDB0", "#EFE6CC"
    return {
        "handle_a": (0, 0, [[D2, D3, D1], [D2, D2, D1], [D0, D0, D0], [D2, D3, D1], [D2, D2, D1], [D1, D2, D1], [D0, D0, D0], [D2, D2, D1], [D1, D2, D0]]),
        "handle_b": (3, 0, [[D2, D2, D1], [D1, D2, D0], [D0, D0, D0], [D2, D2, D1], [D1, D2, D1], [D1, D1, D0], [D0, D0, D0], [D1, D2, D1], [D1, D1, D0]]),
        "shaft_a": (6, 0, [[W3, W2], [W3, W2], [W2, W2], [W3, W1], [W2, W2], [W2, W1], [W2, W2], [W2, W1], [W1, W2], [W2, W1], [W1, W1], [W2, W1], [W1, W0]]),
        "shaft_b": (8, 0, [[W2, W2], [W3, W1], [W2, W1], [W2, W2], [W2, W1], [W1, W1], [W2, W1], [W1, W1], [W2, W1], [W1, W0], [W1, W1], [W1, W0], [W1, W0]]),
        "tip_a": (10, 0, [[X1], [X1], [X0], [X0], [W3]]),
        "tip_b": (11, 0, [[X1], [X0], [X0], [W3], [W3]]),
        "tip_top": (13, 0, [[X1]]),
        "shaft_top": (13, 2, [[W3, W3], [W3, W2]]),
        "thorn_long": (13, 5, [[N1, N2]]),
        "thorn_end": (13, 7, [[N2]]),
        "thorn_tall": (13, 9, [[N2], [N1]]),
        "butt_side": (0, 12, [[D2, D1]]),
        "butt_cap": (0, 14, [[D1, D2], [D1, D0]]),
        "handle_cap": (3, 13, [[D1, D2, D1], [D2, D2, D1], [D1, D1, D0]]),
    }


WOODS = {"holly": holly, "vine": vine, "hawthorn": hawthorn}


def rgba(color):
    if color is None:
        return (0, 0, 0, 0)
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


wood, output, preview = sys.argv[1:4]
regions = WOODS[wood]() | SHARED
image = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
used = set()
for name, (left, top, rows) in regions.items():
    for dy, row in enumerate(rows):
        for dx, color in enumerate(row):
            pos = (left + dx, top + dy)
            if pos in used:
                raise SystemExit(f"{name} overlaps another region at {pos}")
            used.add(pos)
            image.putpixel(pos, rgba(color))
image.save(output)
image.resize((320, 320), Image.NEAREST).save(preview)
for name, (left, top, rows) in regions.items():
    print(f"{name}: [{left}, {top}, {left + len(rows[0])}, {top + len(rows)}]")
