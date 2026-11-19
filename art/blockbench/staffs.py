"""The six affix staffs. Trim (tint 0) and crystals, cracks and glow (tint 1) are painted in greyscale
so the item model definition can colour them by wand core. See model-briefs.md."""
from bbkit import ROOT
from javamodel import JavaModel, flare

SIDES = ("north", "east", "south", "west")
TRIM, CRYSTAL = "#CFCFCF", "#D6D6D6"
STAFF_DISPLAY = {
    "thirdperson_righthand": {"rotation": [-75, 0, 0], "translation": [0, 1.2, -5.2], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [-75, 0, 0], "translation": [0, 1.2, -5.2], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [-60, 0, 10], "translation": [0.5, -2.5, 0.8], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [-60, 0, -10], "translation": [0.5, -2.5, 0.8], "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, -60], "translation": [0, 2, 0], "scale": [0.55, 0.55, 0.55]},
    "gui": {"rotation": [0, 0, -45], "translation": [-0.8, -0.8, 0], "scale": [0.61, 0.61, 0.61]},
    "fixed": {"rotation": [0, -180, -45], "translation": [0.8, -0.8, 0], "scale": [0.65, 0.65, 0.65]},
}
WAND_DISPLAY = {
    "thirdperson_righthand": {"rotation": [-75, 0, 0], "translation": [0, 0.9, -3.5], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_lefthand": {"rotation": [-75, 0, 0], "translation": [0, 0.9, -3.5], "scale": [0.8, 0.8, 0.8]},
    "firstperson_righthand": {"rotation": [-60, 0, 10], "translation": [0, 1.5, 0]},
    "firstperson_lefthand": {"rotation": [-60, 0, -10], "translation": [0, 1.5, 0]},
    "ground": {"rotation": [0, 0, -60], "translation": [0, 1, 0], "scale": [0.6, 0.6, 0.6]},
    "gui": {"rotation": [0, 0, -45], "scale": [1.4, 1.4, 1.4]},
    "fixed": {"rotation": [0, -180, -45], "scale": [1.4, 1.4, 1.4]},
}


class Staff(JavaModel):
    def __init__(self, name, texture_size=(64, 64), display=None):
        super().__init__(name, "item", texture_size, density=2)
        self.display = display or STAFF_DISPLAY
        for group in ("staff", "crystal", "glow"):
            self.group(group)

    def part(self, name, start, end, color, **options):
        self.cube(name, "staff", start, end, color, **options)

    def trim(self, name, start, end, **options):
        self.cube(name, "staff", start, end, TRIM, tint=0, **options)

    def gem(self, name, start, end, **options):
        """Tinted by the wand core; glows only in the lit model."""
        self.cube(name, "crystal", start, end, CRYSTAL, tint=1, emission=15, shade=False, **options)

    def glow(self, center, size):
        x, y, z = center
        half = size / 2
        for index, angle in enumerate((45, -45)):
            self.plane(f"glow_flare_{'ab'[index]}", "glow", (x - half, y - half, z - 0.01), (x + half, y + half, z + 0.01),
                       None if index else flare(size), tint=1, emission=15, shade=False, rotation=(0, angle, 0),
                       pivot=center, lit_only=True, share="glow_flare_a" if index else None)

    def finish(self, model, output):
        if output.endswith("_lit"):
            return
        for element in model["elements"]:
            element.pop("light_emission", None)
            if element.get("shade") is False:
                element.pop("shade")


def grip(staff, pommel, wood_dark, wood, shaft_top=18.0):
    staff.part("pommel", (6.8, -6, 6.8), (9.2, -5, 9.2), pommel, seed=1)
    staff.part("handle", (7, -5, 7), (9, 4, 9), wood_dark, faces=SIDES, seed=2)
    staff.trim("trim", (6.75, 4, 6.75), (9.25, 4.8, 9.25))
    staff.part("shaft", (7.25, 4.8, 7.25), (8.75, shaft_top, 8.75), wood, faces=SIDES, seed=3)


def prospector_staff():
    copper, iron = "#B8693A", "#4A4E57"
    staff = Staff("prospector_staff")
    grip(staff, copper, "#4E3722", "#6E4E2E")
    for index, y in enumerate((0, 9.5, 15.5)):
        staff.part(f"band_{index}", (6.9, y, 6.9), (9.1, y + 1, 9.1), copper, seed=4, share="band_0" if index else None,
                   details={"sides": [(1, 0, 1, 2, "#8A4A26")]} if not index else None)
    staff.trim("neck_trim", (6.75, 18, 6.75), (9.25, 18.8, 9.25), share="trim")
    staff.part("cage_base", (5.5, 18.8, 5.5), (10.5, 19.6, 10.5), iron, seed=5)
    staff.part("cage_top", (5.5, 24.6, 5.5), (10.5, 25.4, 10.5), iron, share="cage_base")
    for index, (x, z) in enumerate(((5.5, 5.5), (9.8, 5.5), (5.5, 9.8), (9.8, 9.8))):
        staff.part(f"bar_{index}", (x, 19.6, z), (x + 0.7, 24.6, z + 0.7), iron, faces=SIDES, seed=6, share="bar_0" if index else None)
    staff.part("cage_cap", (6.75, 25.4, 6.75), (9.25, 26.2, 9.25), iron, seed=7)
    staff.part("hook", (7.6, 26.2, 7.6), (8.4, 27.2, 8.4), copper, seed=8)
    staff.part("chain", (7.8, 23.4, 7.8), (8.2, 24.6, 8.2), iron, faces=SIDES, seed=9)
    staff.gem("crystal_body", (7, 20.8, 7), (9, 23.4, 9))
    staff.gem("crystal_diag", (7.2, 20.5, 7.2), (8.8, 23.7, 8.8), rotation=(0, 45, 0), pivot=(8, 22.1, 8), share="crystal_body")
    staff.glow((8, 22.1, 8), 5)
    return staff, (8, 10.5, 8), 36


def ember_staff():
    char, iron, coal = "#54423A", "#5C5860", "#2C2424"
    staff = Staff("ember_staff")
    grip(staff, iron, "#3A2D29", char)
    for index, (start, end) in enumerate((((8.7, 6.5, 7.6), (8.9, 10.5, 8.0)), ((7.1, 9, 7.9), (7.3, 13.5, 8.3)),
                                          ((7.7, 12, 8.7), (8.1, 16.5, 8.9)), ((8.0, 6, 7.1), (8.3, 9, 7.3)))):
        staff.gem(f"crack_{index}", start, end, share="crack_0" if index else None)
    staff.trim("neck_trim", (6.75, 18, 6.75), (9.25, 18.8, 9.25), share="trim")
    staff.part("claw_base", (6.6, 18.8, 6.6), (9.4, 19.8, 9.4), iron, seed=5)
    claws = (("east", (0, 0, -42), (10.2, 0, 7.6)), ("west", (0, 0, 42), (5.0, 0, 7.6)),
             ("south", (42, 0, 0), (7.6, 0, 10.2)), ("north", (-42, 0, 0), (7.6, 0, 5.0)))
    for index, (label, rotation, upper) in enumerate(claws):
        staff.part(f"claw_{label}_lo", (7.6, 19.4, 7.6), (8.4, 22.6, 8.4), iron, rotation=rotation, pivot=(8, 19.4, 8),
                   seed=6, share="claw_east_lo" if index else None)
        x, _, z = upper
        staff.part(f"claw_{label}_hi", (x, 21.4, z), (x + 0.8, 25, z + 0.8), iron, seed=6, share="claw_east_lo")
    staff.part("coal", (6.3, 20.9, 6.3), (9.7, 24.3, 9.7), coal,
               details={"all": [(1, 1, 2, 1, "#423636"), (4, 4, 1, 2, "#181212"), (2, 5, 2, 1, "#423636")]}, seed=7)
    staff.gem("ember_core", (6.7, 21.3, 6.7), (9.3, 23.9, 9.3), rotation=(0, 45, 0), pivot=(8, 22.6, 8))
    staff.gem("ember_spark", (7.5, 24.3, 7.5), (8.5, 25, 8.5))
    staff.glow((8, 22.6, 8), 5.6)
    return staff, (8, 10, 8), 36


def frostwhisper_staff():
    silver, pale, ice = "#AAB4C2", "#D5DBE3", "#BFE6FF"
    staff = Staff("frostwhisper_staff")
    grip(staff, silver, "#8FA3B8", pale, 17.6)
    staff.part("frost_collar", (6.6, 17.6, 6.6), (9.4, 18.6, 9.4), "#F4F8FC", seed=4)
    for index, (x, y, z, length) in enumerate(((6.6, 15.4, 7.6, 2.2), (8.8, 16.2, 7.2, 1.4), (7.7, 14.8, 8.8, 2.8), (7.4, 8.6, 6.6, 1.6))):
        staff.part(f"icicle_{index}", (x, y, z), (x + 0.6, y + length, z + 0.6), ice, faces=SIDES + ("down",), seed=5,
                   share="icicle_0" if index else None)
    staff.part("rime_band", (7.05, 8.6, 7.05), (8.95, 9.4, 8.95), "#F4F8FC", seed=6)
    staff.gem("crystal_main", (7, 18.6, 7), (9, 25, 9))
    staff.gem("crystal_tip", (7.5, 25, 7.5), (8.5, 26.6, 8.5))
    shards = (("east", (0, 0, -24), (8.6, 18.4, 7.4), (9.8, 23.2, 8.6), (9.2, 18.4, 8)),
              ("west", (0, 0, 24), (6.2, 18.4, 7.4), (7.4, 22.4, 8.6), (6.8, 18.4, 8)),
              ("south", (24, 0, 0), (7.4, 18.4, 8.6), (8.6, 21.8, 9.8), (8, 18.4, 9.2)),
              ("north", (-24, 0, 0), (7.4, 18.4, 6.2), (8.6, 22.8, 7.4), (8, 18.4, 6.8)))
    for label, rotation, start, end, pivot in shards:
        staff.gem(f"crystal_{label}", start, end, rotation=rotation, pivot=pivot)
    staff.glow((8, 22.4, 8), 5.6)
    return staff, (8, 10.5, 8), 36


def trollbone_staff():
    bone, leather, ivory = "#E4DCC2", "#6B4A2E", "#F1EBD6"
    staff = Staff("trollbone_staff")
    staff.part("joint_low", (6.3, -6, 6.3), (9.7, -4, 9.7), bone, details={"sides": [(1, 1, 2, 1, "#C9BF9F")]}, seed=1)
    staff.part("shaft", (7, -4, 7), (9, 18, 9), bone, faces=SIDES, details={"sides": [(1, 6, 1, 9, "#C9BF9F"), (2, 30, 1, 6, "#C9BF9F")]}, seed=2)
    staff.part("strap_low", (6.8, 1, 6.8), (9.2, 3.4, 9.2), leather, faces=SIDES, seed=3)
    staff.part("strap_high", (6.8, 11, 6.8), (9.2, 12.4, 9.2), leather, faces=SIDES, seed=4)
    staff.trim("trim", (6.75, 16.4, 6.75), (9.25, 17.2, 9.25))
    staff.part("knuckle_east", (8, 18, 6.6), (10.2, 20.6, 9.4), bone, seed=5)
    staff.part("knuckle_west", (5.8, 18, 6.6), (8, 20.6, 9.4), bone, share="knuckle_east")
    staff.gem("stone_body", (6.6, 20.6, 6.6), (9.4, 23.6, 9.4))
    staff.gem("stone_diag", (6.9, 20.3, 6.9), (9.1, 24, 9.1), rotation=(0, 45, 0), pivot=(8, 22.1, 8))
    staff.part("binding", (6.4, 21.6, 6.4), (9.6, 22.3, 9.6), leather, faces=SIDES, seed=6)
    staff.part("tusk_low", (9.7, 19.4, 7.5), (10.7, 23, 8.5), ivory, rotation=(0, 0, -16), pivot=(10.2, 19.4, 8), seed=7)
    staff.part("tusk_high", (10.5, 22.4, 7.6), (11.3, 25.6, 8.4), ivory, rotation=(0, 0, 14), pivot=(10.9, 22.4, 8), seed=8)
    staff.glow((8, 22.1, 8), 5.6)
    return staff, (8, 10, 8), 36


def eclipse_staff():
    black, gold = "#1F1830", "#D9B44C"
    staff = Staff("eclipse_staff")
    staff.part("pommel", (7, -6, 7), (9, -5, 9), gold, seed=1)
    staff.part("handle", (7.2, -5, 7.2), (8.8, 4, 8.8), "#17121F", faces=SIDES, seed=2)
    staff.trim("trim", (6.9, 4, 6.9), (9.1, 4.8, 9.1))
    staff.part("shaft", (7.4, 4.8, 7.4), (8.6, 18.4, 8.6), black, faces=SIDES, seed=3)
    staff.part("collar", (7, 18.4, 7), (9, 19.2, 9), gold, seed=4)
    staff.part("moon_base", (5.6, 19.2, 7.5), (10.4, 20.2, 8.5), gold, seed=5)
    staff.part("moon_east", (10.4, 19.6, 7.5), (11.4, 24.4, 8.5), gold, seed=6)
    staff.part("moon_west", (4.6, 19.6, 7.5), (5.6, 24.4, 8.5), gold, share="moon_east")
    staff.part("horn_east", (10.4, 24.2, 7.5), (11.4, 26.8, 8.5), gold, rotation=(0, 0, 28), pivot=(10.9, 24.2, 8), seed=7)
    staff.part("horn_west", (4.6, 24.2, 7.5), (5.6, 26.8, 8.5), gold, rotation=(0, 0, -28), pivot=(5.1, 24.2, 8), share="horn_east")
    staff.gem("orb_body", (6.8, 21, 6.8), (9.2, 23.4, 9.2))
    staff.gem("orb_diag", (7, 20.7, 7), (9, 23.7, 9), rotation=(0, 45, 0), pivot=(8, 22.2, 8))
    staff.glow((8, 22.2, 8), 5.6)
    return staff, (8, 10.5, 8), 36


def elder_wand():
    wood, knot = "#D8CDB0", "#B9AC8A"
    staff = Staff("elder_wand", (32, 32), WAND_DISPLAY)
    staff.part("pommel", (7, 1, 7), (9, 1.6, 9), knot, seed=1)
    staff.part("handle", (7.25, 1.6, 7.25), (8.75, 5.5, 8.75), wood, faces=SIDES, details={"sides": [(1, 2, 1, 4, knot)]}, seed=2)
    staff.trim("trim", (7, 5.5, 7), (9, 6, 9))
    staff.part("shaft", (7.5, 6, 7.5), (8.5, 13.5, 8.5), wood, faces=SIDES, seed=3)
    staff.part("tip", (7.75, 13.5, 7.75), (8.25, 15, 8.25), "#EDE5CF", faces=SIDES + ("up",), seed=4)
    for index, (y, half, height) in enumerate(((3.0, 0.9, 0.8), (7.8, 0.7, 0.8), (10.4, 0.65, 0.7), (12.4, 0.6, 0.6))):
        staff.part(f"node_{index}", (8 - half, y, 8 - half), (8 + half, y + height, 8 + half), knot, seed=5 + index)
    staff.gem("glow_core", (7.5, 15, 7.5), (8.5, 16, 8.5), lit_only=True)
    staff.glow((8, 15.5, 8), 3.5)
    return staff, (8, 8.5, 8), 18


STAFFS = {"prospector_staff": prospector_staff, "ember_staff": ember_staff, "frostwhisper_staff": frostwhisper_staff,
          "trollbone_staff": trollbone_staff, "eclipse_staff": eclipse_staff, "elder_wand": elder_wand}


def build_staff(bb, name):
    staff, center, span = STAFFS[name]()
    variants = {name: lambda cube: not cube["lit_only"], f"{name}_lit": lambda cube: True}
    return staff.build(bb, variants, ROOT / f"art/{name}.bbmodel", center, span)
