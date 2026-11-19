"""The four magical plants, one model per growth stage, and the eclipse altar. See model-briefs.md."""
from bbkit import ROOT
from javamodel import JavaModel, along, foliage

GREEN = ("#2F6B2A", "#3F8A36", "#56A845", "#7CCB5E")
SAGE = ("#3C6B4E", "#4F8763", "#67A37B", "#8FC79C")
JUNGLE = ("#1F5A2E", "#2B7A3B", "#3C9A4B", "#5FBE62")


def crossed(model, stage, start, end, paint, name="leaves"):
    model.plane(f"{name}_a_{stage}", stage, start, end, paint, rotation=(0, 45, 0), pivot=(8, 0, 8), shade=False)
    model.plane(f"{name}_b_{stage}", stage, start, end, None, rotation=(0, -45, 0), pivot=(8, 0, 8), shade=False,
                share=f"{name}_a_{stage}")


def dittany():
    model = JavaModel("dittany", "block", (32, 32))
    for stage in ("stage0", "stage1", "stage2"):
        model.group(stage, (8, 0, 8))
    crossed(model, "stage0", (2, 0, 8), (14, 6, 8), foliage([(4, 3, 2.4, 2), (8, 2.5, 2.2, 2.2)], SAGE, [(4, 4), (8, 4)]))
    crossed(model, "stage1", (1, 0, 8), (15, 10, 8),
            foliage([(4, 5, 3.2, 3), (10, 4, 3.4, 3.2), (7, 7, 3, 2.4)], SAGE, [(4, 7), (10, 6), (7, 8)]))
    model.cube("mound_stage1", "stage1", (5.5, 0, 5.5), (10.5, 3, 10.5), SAGE[2], faces=("north", "east", "south", "west", "up"),
               details={"ud": [(1, 1, 2, 2, SAGE[3]), (4, 3, 1, 1, SAGE[0])]}, seed=3)
    pink, white = "#F4B8D0", "#FFF4F8"
    blooms = [(3, 2, white), (4, 2, pink), (4, 1, white), (10, 1, white), (11, 1, pink), (10, 2, pink), (7, 4, white), (8, 4, pink)]
    crossed(model, "stage2", (1, 0, 8), (15, 12, 8),
            foliage([(4, 6, 3.4, 3.6), (10, 5, 3.6, 3.8), (7, 9, 3.4, 2.6)], SAGE, [(4, 9), (10, 8), (7, 10)], blooms))
    model.cube("mound_stage2", "stage2", (5, 0, 5), (11, 4, 11), SAGE[2], faces=("north", "east", "south", "west", "up"),
               details={"ud": [(1, 1, 2, 2, SAGE[3]), (5, 4, 1, 1, SAGE[0])], "sides": [(1, 1, 1, 1, pink), (5, 2, 1, 1, white)]}, seed=5)
    petals = {"all": [(0, 0, 1, 1, white), (1, 1, 1, 1, "#F7D56A")]}
    model.cube("bloom_a", "stage2", (6, 4, 6), (8, 6, 8), pink, details=petals, seed=1)
    model.cube("bloom_b", "stage2", (9, 4, 8.5), (11, 5.5, 10.5), pink, share="bloom_a")
    model.cube("bloom_c", "stage2", (5, 4, 9.5), (7, 5.5, 11.5), pink, share="bloom_a")
    return model, 3, (8, 6, 8), 20


def moondew():
    stem, petal, glow = "#4A8F5C", "#B9D6F2", "#EAF6FF"
    model = JavaModel("moondew", "block", (32, 32), density=2)
    model.group("stage0", (8, 0, 8))
    model.group("stage1", (8, 0, 8))
    leaf = foliage([(4, 3, 3.6, 2.4)], SAGE)
    for stage in ("stage0", "stage1"):
        share = None if stage == "stage0" else "stem_stage0"
        model.cube(f"stem_{stage}", stage, (7.5, 0, 7.5), (8.5, 9, 8.5), stem, faces=("north", "east", "south", "west"), share=share)
        model.plane(f"leaf_left_{stage}", stage, (4, 2, 8), (7.5, 5, 8), None if share else leaf, rotation=(0, 0, 20), pivot=(7.5, 2, 8),
                    shade=False, share="leaf_left_stage0" if share else None)
        model.plane(f"leaf_right_{stage}", stage, (8.5, 3, 8), (12, 6, 8), None, rotation=(0, 0, -20), pivot=(8.5, 3, 8),
                    shade=False, share="leaf_left_stage0")
    model.cube("bud", "stage0", (6.5, 9, 6.5), (9.5, 13, 9.5), "#8FAFD0",
               details={"sides": [(2, 0, 1, 8, "#7696BA"), (4, 1, 1, 7, "#A9C6E4")], "ud": [(2, 2, 2, 2, "#C9DEF4")]}, seed=2)
    model.cube("bud_tip", "stage0", (7.25, 13, 7.25), (8.75, 14.2, 8.75), "#A9C6E4", seed=4)
    model.cube("calyx", "stage1", (7, 9, 7), (9, 10, 9), stem, seed=5)
    model.cube("heart", "stage1", (7, 10, 7), (9, 11.6, 9), glow, emission=15, shade=False,
               details={"all": [(1, 1, 2, 1, "#FFF9D0")]}, seed=6)
    rim = {"ud": [(0, 0, 6, 1, glow), (0, 0, 1, 9, glow), (5, 0, 1, 9, glow), (2, 3, 2, 5, "#9CC3EA")]}
    for index in range(5):
        model.cube(f"petal_{index}", "stage1", (6.5, 9.9, 2.5), (9.5, 10.4, 7), petal, emission=9, shade=False,
                   rotation=(0, index * 72, 0), pivot=(8, 10, 8), details=rim, seed=7,
                   share=None if index == 0 else "petal_0")
    return model, 2, (8, 7, 8), 18


def mandrake():
    root, root_dark = "#B98A4A", "#7A5527"
    model = JavaModel("mandrake", "block", (32, 32))
    for stage in ("stage0", "stage1", "stage2", "stage3"):
        model.group(stage, (8, 0, 8))
    crossed(model, "stage0", (5, -1, 8), (11, 4, 8), foliage([(3, 2, 1.6, 1.8)], GREEN, [(3, 3)]))
    crossed(model, "stage1", (3, -1, 8), (13, 7, 8), foliage([(3, 3, 2.4, 3), (7, 2.5, 2.4, 2.6)], GREEN, [(3, 5), (7, 5)]))
    crossed(model, "stage2", (1, -1, 8), (15, 11, 8),
            foliage([(3.5, 5, 3, 4.6), (10.5, 4.5, 3, 4.4), (7, 3, 2.2, 3)], GREEN, [(4, 8), (10, 8), (7, 6)]))
    blade = {"ud": [(0, 0, 6, 1, GREEN[3]), (1, 1, 5, 1, GREEN[0])]}
    model.cube("blade_east_stage2", "stage2", (8, 2, 7), (14, 2.5, 9), GREEN[2], rotation=(0, 0, 30), pivot=(8, 2, 8), details=blade, seed=1)
    model.cube("blade_west_stage2", "stage2", (2, 2, 7), (8, 2.5, 9), GREEN[2], rotation=(0, 0, -30), pivot=(8, 2, 8), share="blade_east_stage2")
    face = {"ns": [(0, 1, 1, 1, root_dark), (3, 1, 1, 1, root_dark), (1, 2, 2, 1, "#5E3F1B"), (0, 3, 4, 1, "#8F6832")],
            "ew": [(1, 0, 1, 1, "#D0A566"), (2, 3, 2, 1, "#8F6832")], "ud": [(1, 1, 2, 2, "#D0A566")]}
    model.cube("root_head", "stage3", (6, -1, 6), (10, 3, 10), root, details=face, seed=2)
    model.cube("root_crown", "stage3", (6.5, 3, 6.5), (9.5, 4, 9.5), GREEN[1], seed=3)
    crossed(model, "stage3", (1, 3, 8), (15, 14, 8),
            foliage([(3.5, 5, 3, 4.6), (10.5, 4.5, 3, 4.4), (7, 3, 2.4, 3)], GREEN, [(4, 8), (10, 8), (7, 6)]))
    model.cube("blade_east_stage3", "stage3", (8, 4, 7), (14, 4.5, 9), GREEN[2], rotation=(0, 0, 35), pivot=(8, 4, 8), share="blade_east_stage2")
    model.cube("blade_west_stage3", "stage3", (2, 4, 7), (8, 4.5, 9), GREEN[2], rotation=(0, 0, -35), pivot=(8, 4, 8), share="blade_east_stage2")
    return model, 4, (8, 6, 8), 20


def venomous_tentacula():
    vine, pod, flesh, tooth = JUNGLE[1], "#6F2F86", "#C8323C", "#F2ECD8"
    model = JavaModel("venomous_tentacula", "block", (64, 64), density=2)
    for stage in ("stage0", "stage1", "stage2"):
        model.group(stage, (8, 0, 8))
    directions = (("east", "z", -1), ("west", "z", 1), ("south", "x", 1))

    def segment(name, stage, pivot, angle, axis, length, half, color, share=None, **options):
        x, y, z = pivot
        rotation = (0, 0, angle) if axis == "z" else (angle, 0, 0)
        model.cube(name, stage, (x - half, y, z - half), (x + half, y + length, z + half), color, rotation=rotation,
                   pivot=pivot, share=share, **options)
        return along(pivot, angle, length, axis)

    spots = {"sides": [(1, 3, 1, 1, JUNGLE[3]), (2, 8, 1, 1, JUNGLE[0])]}
    model.cube("stem_stage0", "stage0", (6.5, 0, 6.5), (9.5, 4, 9.5), vine, details=spots, seed=1)
    for index, (label, axis, sign) in enumerate(directions):
        segment(f"stub_{label}", "stage0", (8, 3.5, 8), sign * 40, axis, 3, 1, vine, share=None if index == 0 else "stub_east", seed=2)
    for stage in ("stage1", "stage2"):
        first = stage == "stage1"
        model.cube(f"stem_{stage}", stage, (6.5, 0, 6.5), (9.5, 7, 9.5), vine, details=spots, seed=3, share=None if first else "stem_stage1")
        model.cube(f"leaf_x_{stage}", stage, (2, 0.2, 6.5), (14, 0.7, 9.5), JUNGLE[2], seed=4, faces=("up", "north", "south"),
                   details={"ud": [(0, 2, 24, 1, JUNGLE[0])]}, share=None if first else "leaf_x_stage1")
        model.cube(f"leaf_z_{stage}", stage, (6.5, 0.1, 2), (9.5, 0.6, 14), JUNGLE[2], seed=4, faces=("up", "east", "west"),
                   details={"ud": [(2, 0, 1, 24, JUNGLE[0])]}, share=None if first else "leaf_z_stage1")
        for index, (label, axis, sign) in enumerate(directions):
            lead = first and index == 0
            elbow = segment(f"lower_{label}_{stage}", stage, (8, 6, 8), sign * 35, axis, 6, 1, vine, seed=5,
                            share=None if lead else "lower_east_stage1", details=spots if lead else None)
            tip = segment(f"upper_{label}_{stage}", stage, elbow, sign * 75, axis, 5, 0.75, vine, seed=6,
                          share=None if lead else "upper_east_stage1")
            if first:
                teeth = {"sides": [(0, 5, 6, 1, "#4A1D5C")], "ud": [(2, 2, 2, 2, "#8B45A4")]}
                segment(f"pod_{label}", stage, tip, sign * 75, axis, 3, 1.5, pod, seed=7,
                        share=None if index == 0 else "pod_east", details=teeth if index == 0 else None)
            else:
                bite = {"sides": [(0, 0, 1, 1, tooth), (2, 0, 1, 1, tooth), (4, 0, 1, 1, tooth)], "ud": [(0, 0, 6, 6, flesh), (2, 2, 2, 2, "#8E1F2A")]}
                segment(f"jaw_low_{label}", stage, tip, sign * 110, axis, 3.2, 1.5, pod, seed=8,
                        share=None if index == 0 else "jaw_low_east", details=bite if index == 0 else None)
                segment(f"jaw_high_{label}", stage, tip, sign * 40, axis, 3.2, 1.5, pod, seed=8, share="jaw_low_east")
    return model, 3, (8, 7, 8), 26


def eclipse_altar():
    stone, dark, moon, glow = "#2A2238", "#1A1524", "#DCE6FA", "#9FB8FF"
    model = JavaModel("eclipse_altar", "block", (32, 32))
    model.group("altar", (8, 0, 8))
    sides = ("north", "east", "south", "west")
    model.cube("base", "altar", (0, 0, 0), (16, 4, 16), stone, faces=sides + ("up", "down"),
               details={"sides": [(0, 0, 16, 1, "#3A304C"), (3, 2, 2, 1, "#4A3E63"), (11, 1, 1, 1, "#4A3E63")]}, seed=1)
    model.cube("column", "altar", (2, 4, 2), (14, 9, 14), dark, faces=sides,
               details={"sides": [(5, 1, 2, 3, glow), (4, 2, 4, 1, glow), (1, 0, 1, 5, "#120E1A"), (10, 0, 1, 5, "#120E1A")]}, seed=2)
    model.cube("table", "altar", (1, 9, 1), (15, 12, 15), stone, faces=sides + ("up", "down"),
               details={"sides": [(0, 2, 14, 1, "#3A304C")], "ud": [(3, 3, 8, 1, glow), (3, 10, 8, 1, glow), (3, 3, 1, 8, glow), (10, 3, 1, 8, glow)]}, seed=3)
    for index, (x, z) in enumerate(((0, 0), (13, 0), (0, 13), (13, 13))):
        model.cube(f"post_{index}", "altar", (x, 12, z), (x + 3, 15, z + 3), dark, share=None if index == 0 else "post_0",
                   faces=sides + ("up",), details={"ud": [(1, 1, 1, 1, glow)], "sides": [(0, 0, 3, 1, "#3A304C")]}, seed=4)
    model.cube("moonstone", "altar", (6, 12, 6), (10, 13, 10), moon, emission=15, shade=False, faces=sides + ("up",),
               details={"ud": [(1, 1, 2, 2, "#FFFFFF"), (0, 0, 1, 1, glow), (3, 3, 1, 1, glow)]}, seed=5)
    for index, (start, end) in enumerate((((4, 12, 4), (12, 12.2, 5)), ((4, 12, 11), (12, 12.2, 12)))):
        model.cube(f"groove_x_{index}", "altar", start, end, glow, emission=12, shade=False, faces=("up", "north", "south"),
                   share=None if index == 0 else "groove_x_0", seed=6)
    for index, (start, end) in enumerate((((4, 12, 5), (5, 12.2, 11)), ((11, 12, 5), (12, 12.2, 11)))):
        model.cube(f"groove_z_{index}", "altar", start, end, glow, emission=12, shade=False, faces=("up", "east", "west"),
                   share=None if index == 0 else "groove_z_0", seed=6)
    return model, 0, (8, 8, 8), 30


BLOCKS = {"dittany": dittany, "moondew": moondew, "mandrake": mandrake, "venomous_tentacula": venomous_tentacula,
          "eclipse_altar": eclipse_altar}


def build_block(bb, name):
    model, stages, center, span = BLOCKS[name]()
    if stages:
        variants = {f"{name}_stage{index}": (lambda cube, index=index: cube["group"] == f"stage{index}") for index in range(stages)}
    else:
        variants = {name: lambda cube: True}
    return model.build(bb, variants, ROOT / f"art/block/{name}.bbmodel", center, span)
