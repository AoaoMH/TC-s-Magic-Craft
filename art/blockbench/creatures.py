"""The five magical creatures. Sizes are in pixels, sixteen to a block; see model-briefs.md."""
import math

from entity import Entity

T = "#00000000"


def rot(time, x=0.0, y=0.0, z=0.0):
    return (time, (x, y, z), None)


def pos(time, x=0.0, y=0.0, z=0.0):
    return (time, None, (x, y, z))


def both(time, rotation, position):
    return (time, tuple(rotation), tuple(position))


def wave(axis, amplitude, length, phase=0.0, steps=4, base=(0.0, 0.0, 0.0)):
    """One full sine swing around `axis` (0 = X, 1 = Y, 2 = Z) as evenly spaced keyframes."""
    frames = []
    for index in range(steps + 1):
        rotation = list(base)
        rotation[axis] += amplitude * math.sin(2 * math.pi * index / steps + phase)
        frames.append((round(length * index / steps, 4), tuple(round(v, 2) for v in rotation), None))
    return frames


def bob(amplitude, length, steps=4):
    return [(round(length * i / steps, 4), None, (0.0, round(amplitude * math.sin(2 * math.pi * i / steps), 2), 0.0))
            for i in range(steps + 1)]


def niffler():
    fur, pale, pink = "#2A2630", "#4B4452", "#E59AAE"
    model = Entity("niffler", "Niffler", (32, 32), 16)
    model.bone("whole")
    model.bone("body", "whole", (0, 4, 0))
    model.bone("head", "body", (0, 4, -4))
    model.bone("snout", "head", (0, 3, -8))
    model.bone("tail", "body", (0, 4, 4))
    model.bone("pouch", "body", (0, 2, 0))
    model.bone("front_left_leg", "whole", (2, 2, -3))
    model.bone("front_right_leg", "whole", (-2, 2, -3))
    model.bone("hind_left_leg", "whole", (2, 2, 3))
    model.bone("hind_right_leg", "whole", (-2, 2, 3))
    model.cube("body", "body", (-3.5, 1, -4), (7, 6, 8), fur, {"up": [(1, 1, 5, 6, "#332E3A")], "down": [(1, 1, 5, 6, pale)]})
    model.cube("head", "head", (-2, 2, -8), (4, 4, 4), fur, {"north": [(0, 1, 1, 1, "#E6EEF5"), (3, 1, 1, 1, "#E6EEF5")], "east": [(2, 1, 1, 1, "#0C0B0E")], "west": [(1, 1, 1, 1, "#0C0B0E")]}, seed=2)
    model.cube("snout", "snout", (-1, 2, -12), (2, 1, 4), pink, {"north": [(0, 0, 2, 1, "#C97F95")]})
    model.cube("tail", "tail", (-1, 3, 4), (2, 2, 3), fur, seed=4)
    model.cube("pouch", "pouch", (-2, 0.5, -2), (4, 1, 4), pale)
    claws = {"sides": [(0, 1, 2, 1, "#D98FA3")], "down": [(0, 0, 2, 2, "#D98FA3")]}
    model.cube("front_left_leg", "front_left_leg", (1, 0, -4), (2, 2, 2), fur, claws, seed=5)
    model.cube("front_right_leg", "front_right_leg", (-3, 0, -4), (2, 2, 2), fur, mirror_of="front_left_leg")
    model.cube("hind_left_leg", "hind_left_leg", (1, 0, 2), (2, 2, 2), fur, claws, seed=6)
    model.cube("hind_right_leg", "hind_right_leg", (-3, 0, 2), (2, 2, 2), fur, mirror_of="hind_left_leg")

    model.animation("walk", 1.0, True, {
        "front_left_leg": wave(0, 32, 1.0), "hind_right_leg": wave(0, 32, 1.0),
        "front_right_leg": wave(0, 32, 1.0, math.pi), "hind_left_leg": wave(0, 32, 1.0, math.pi),
        "tail": wave(1, 12, 1.0), "head": wave(0, 4, 1.0, 0, 4),
    })
    scratch_left, scratch_right = [], []
    for index in range(21):
        time = round(0.3 + index * 0.12, 3)
        scratch_left.append(rot(time, 50 if index % 2 == 0 else -15))
        scratch_right.append(rot(time, -15 if index % 2 == 0 else 50))
    model.animation("dig", 3.0, False, {
        "body": [rot(0), rot(0.3, -14), rot(2.7, -14), rot(3.0)],
        "head": [rot(0), rot(0.3, -38), rot(1.5, -30), rot(2.7, -38), rot(3.0)],
        "tail": [rot(0), rot(0.3, 25), rot(0.9, 25, 18), rot(1.5, 25, -18), rot(2.1, 25, 18), rot(2.7, 25), rot(3.0)],
        "front_left_leg": [rot(0)] + scratch_left + [rot(3.0)],
        "front_right_leg": [rot(0)] + scratch_right + [rot(3.0)],
    })
    model.animation("lifted", 0.6, True, {
        "front_left_leg": wave(0, 45, 0.6), "front_right_leg": wave(0, 45, 0.6, math.pi),
        "hind_left_leg": wave(0, 40, 0.6, math.pi / 2), "hind_right_leg": wave(0, 40, 0.6, -math.pi / 2),
        "tail": wave(1, 28, 0.6), "head": wave(2, 10, 0.6), "body": wave(2, 6, 0.6, math.pi / 2),
    })
    return model


def cornish_pixie():
    skin, dark, wing = "#3488E2", "#1E4F96", "#BFE4FFA0"
    model = Entity("cornish_pixie", "CornishPixie", (32, 32), 14)
    model.bone("whole")
    model.bone("body", "whole", (0, 4, 0))
    model.bone("head", "body", (0, 5, 0))
    model.bone("left_ear", "head", (2, 7, 0))
    model.bone("right_ear", "head", (-2, 7, 0))
    model.bone("left_arm", "body", (1.5, 5, 0))
    model.bone("right_arm", "body", (-1.5, 5, 0))
    model.bone("left_leg", "body", (0.5, 2, 0))
    model.bone("right_leg", "body", (-0.5, 2, 0))
    model.bone("left_wing", "body", (0.5, 4, 1.2))
    model.bone("right_wing", "body", (-0.5, 4, 1.2))
    model.cube("body", "body", (-1, 2, -1), (2, 3, 2), skin, {"north": [(0, 2, 2, 1, dark)]})
    model.cube("head", "head", (-2, 5, -2), (4, 4, 4), skin, {
        "north": [(0, 1, 1, 2, "#0A1830"), (3, 1, 1, 2, "#0A1830"), (1, 3, 2, 1, "#123A6B")],
        "up": [(1, 1, 2, 2, "#4C9FF0")]}, seed=1)
    model.cube("left_ear", "left_ear", (2, 6, -0.5), (3, 2, 1), skin, {
        "north": [(0, 1, 1, 1, T), (0, 0, 1, 1, "#5AA8F4")], "south": [(2, 1, 1, 1, T), (2, 0, 1, 1, "#5AA8F4")]}, seed=3)
    model.cube("right_ear", "right_ear", (-5, 6, -0.5), (3, 2, 1), skin, mirror_of="left_ear")
    model.cube("left_arm", "left_arm", (1, 2, -0.5), (1, 3, 1), skin, {"sides": [(0, 2, 1, 1, dark)]}, seed=4)
    model.cube("right_arm", "right_arm", (-2, 2, -0.5), (1, 3, 1), skin, mirror_of="left_arm")
    model.cube("left_leg", "left_leg", (0, 0, -0.5), (1, 2, 1), dark, seed=5)
    model.cube("right_leg", "right_leg", (-1, 0, -0.5), (1, 2, 1), dark, mirror_of="left_leg")
    veins = [(0, 0, 1, 1, T), (3, 0, 1, 1, T), (0, 4, 1, 1, T), (3, 4, 1, 1, T), (1, 2, 2, 1, "#FFFFFFC8"), (1, 1, 1, 1, "#FFFFFFC8")]
    model.cube("left_wing", "left_wing", (0.5, 3, 1.2), (4, 5, 0), wing, {"north": veins, "south": veins}, seed=6)
    model.cube("right_wing", "right_wing", (-4.5, 3, 1.2), (4, 5, 0), wing, mirror_of="left_wing")

    model.animation("fly", 0.2, True, {
        "left_wing": [rot(0, 0, -45), rot(0.1, 0, 25), rot(0.2, 0, -45)],
        "right_wing": [rot(0, 0, 45), rot(0.1, 0, -25), rot(0.2, 0, 45)],
        "left_leg": [rot(0, -12), rot(0.1, -18), rot(0.2, -12)],
        "right_leg": [rot(0, -18), rot(0.1, -12), rot(0.2, -18)],
    })
    model.animation("attack", 0.4, False, {
        "left_arm": [rot(0), rot(0.12, 110), rot(0.25, 95), rot(0.4)],
        "right_arm": [rot(0), rot(0.12, 110), rot(0.25, 95), rot(0.4)],
        "head": [rot(0), rot(0.12, -18), rot(0.4)],
        "body": [rot(0), rot(0.12, -20), rot(0.4)],
    })
    model.animation("hurt", 0.3, False, {
        "body": [rot(0), rot(0.08, 25, 0, 18), rot(0.18, 10, 0, -12), rot(0.3)],
        "head": [rot(0), rot(0.08, 20), rot(0.3)],
        "left_arm": [rot(0), rot(0.08, 0, 0, 60), rot(0.3)],
        "right_arm": [rot(0), rot(0.08, 0, 0, -60), rot(0.3)],
    })
    return model


def dementor():
    cloth, deep, hand = "#30303E", "#22222D", "#A8A297"
    model = Entity("dementor", "Dementor", (64, 64), 40)
    model.bone("whole")
    model.bone("body", "whole", (0, 20, 0))
    model.bone("head", "body", (0, 30, 0))
    model.bone("left_arm", "body", (5, 29, 0))
    model.bone("right_arm", "body", (-5, 29, 0))
    model.bone("robe_upper", "body", (0, 20, 0))
    model.bone("robe_mid", "robe_upper", (0, 13, 0))
    model.bone("robe_lower", "robe_mid", (0, 7, 0))
    model.bone("rag_left", "robe_mid", (4, 8, -1))
    model.bone("rag_right", "robe_mid", (-4, 8, -1))
    model.bone("rag_back", "robe_upper", (0, 12, 2))
    model.cube("head", "head", (-4, 30, -4), (8, 8, 8), cloth, {
        "north": [(1, 1, 6, 7, "#040406"), (2, 0, 4, 1, "#1B1B24")], "down": [(1, 0, 6, 5, "#040406")]}, seed=1)
    model.cube("hood_drape", "head", (-3, 25, 2), (6, 5, 3), deep, {"sides": [(1, 4, 1, 1, T), (4, 4, 1, 1, T)]}, seed=2)
    model.cube("torso", "body", (-4, 20, -2), (8, 10, 4), cloth, {"north": [(3, 0, 2, 4, "#17171F")]}, seed=3)
    model.cube("robe_upper", "robe_upper", (-5, 13, -3), (10, 7, 6), cloth, {"sides": [(2, 3, 1, 4, deep), (6, 2, 1, 5, deep)]}, seed=4)
    model.cube("robe_mid", "robe_mid", (-4, 7, -2), (8, 6, 4), deep, {
        "sides": [(1, 5, 1, 1, T), (4, 4, 1, 2, T), (6, 5, 1, 1, T), (2, 1, 1, 3, "#17171F")]}, seed=5)
    model.cube("robe_lower", "robe_lower", (-3, 0, -1), (6, 7, 2), deep, {
        "sides": [(0, 6, 1, 1, T), (2, 4, 1, 3, T), (4, 6, 1, 1, T), (5, 3, 1, 4, T), (1, 5, 1, 2, T)],
        "down": [(0, 0, 6, 2, T)]}, seed=6)
    model.cube("left_arm", "left_arm", (4, 19, -1), (2, 10, 2), cloth, {"sides": [(0, 9, 1, 1, T)]}, seed=7)
    model.cube("right_arm", "right_arm", (-6, 19, -1), (2, 10, 2), cloth, mirror_of="left_arm")
    fingers = [(0, 3, 1, 1, T), (1, 1, 1, 1, "#5E5A52"), (0, 0, 2, 1, "#A39E93")]
    model.cube("left_hand", "left_arm", (4, 15, -0.5), (2, 4, 1), hand, {"north": fingers, "south": fingers}, seed=8)
    model.cube("right_hand", "right_arm", (-6, 15, -0.5), (2, 4, 1), hand, mirror_of="left_hand")
    torn = [(0, 5, 1, 1, T), (1, 3, 1, 1, T), (1, 4, 1, 2, T)]
    model.cube("rag_left", "rag_left", (3, 2, -1), (2, 6, 0), deep, {"north": torn, "south": torn}, seed=9)
    model.cube("rag_right", "rag_right", (-5, 2, -1), (2, 6, 0), deep, mirror_of="rag_left")
    model.cube("rag_back", "rag_back", (0, 5, 2), (0, 7, 2), deep, {"east": [(1, 5, 1, 2, T), (0, 6, 1, 1, T)], "west": [(0, 5, 1, 2, T), (1, 6, 1, 1, T)]}, seed=10)

    model.animation("float", 3.0, True, {
        "whole": bob(1.0, 3.0, 8),
        "robe_upper": wave(0, 4, 3.0, 0, 8), "robe_mid": wave(0, 8, 3.0, -0.8, 8), "robe_lower": wave(0, 12, 3.0, -1.6, 8),
        "rag_left": wave(2, 14, 3.0, 0.5, 8), "rag_right": wave(2, 14, 3.0, 2.0, 8), "rag_back": wave(0, 16, 3.0, 1.0, 8),
        "left_arm": wave(0, 5, 3.0, 0, 8, (8, 0, 4)), "right_arm": wave(0, 5, 3.0, math.pi, 8, (8, 0, -4)),
    })
    model.animation("drain", 1.0, True, {
        "body": wave(0, 2, 1.0, 0, 4, (-14, 0, 0)),
        "head": wave(0, 3, 1.0, 0, 4, (-10, 0, 0)),
        "left_arm": wave(0, 5, 1.0, 0, 4, (82, 0, -8)), "right_arm": wave(0, 5, 1.0, math.pi, 4, (82, 0, 8)),
    })
    model.animation("hurt", 0.3, False, {
        "body": [rot(0), rot(0.08, 18), rot(0.3)],
        "head": [rot(0), rot(0.08, 22), rot(0.3)],
        "left_arm": [rot(0), rot(0.08, 0, 0, 40), rot(0.3)],
        "right_arm": [rot(0), rot(0.08, 0, 0, -40), rot(0.3)],
    })
    return model


def troll():
    skin, belly, cloth, wood, ivory, shadow = "#6E7D5C", "#7B8A66", "#5A4530", "#6A4A2C", "#E8E0C4", "#4E5A41"
    model = Entity("troll", "Troll", (128, 128), 60)
    model.bone("whole")
    model.bone("body", "whole", (0, 18, 0))
    model.bone("belly", "body", (0, 24, 0))
    model.bone("loincloth", "body", (0, 18, 0))
    model.bone("head", "body", (0, 46, -1))
    model.bone("jaw", "head", (0, 47, -4))
    model.bone("left_upper_arm", "body", (12, 43, 0))
    model.bone("left_forearm", "left_upper_arm", (12, 30, 0))
    model.bone("right_upper_arm", "body", (-12, 43, 0))
    model.bone("right_forearm", "right_upper_arm", (-12, 30, 0))
    model.bone("club", "right_forearm", (-12, 19, -3))
    model.bone("left_leg", "whole", (5, 18, 0))
    model.bone("right_leg", "whole", (-5, 18, 0))
    model.cube("body", "body", (-9, 30, -5), (18, 16, 10), skin, {
        "north": [(3, 5, 5, 1, shadow), (10, 5, 5, 1, shadow), (8, 6, 2, 8, shadow), (2, 12, 1, 1, "#8B9A75"), (14, 9, 1, 1, "#8B9A75")],
        "south": [(8, 1, 2, 13, shadow)]}, seed=1)
    model.cube("belly", "belly", (-10, 18, -6), (20, 12, 12), belly, {
        "north": [(9, 7, 2, 1, shadow), (3, 3, 1, 1, "#93A27C"), (15, 5, 1, 1, "#93A27C"), (5, 9, 2, 1, "#93A27C")]}, seed=2)
    model.cube("loincloth_front", "loincloth", (-7, 11, -7), (14, 8, 1), cloth, {
        "sides": [(0, 0, 14, 1, "#3E2F20"), (2, 7, 1, 1, T), (6, 6, 1, 2, T), (11, 7, 1, 1, T)]}, seed=3)
    model.cube("loincloth_back", "loincloth", (-7, 11, 6), (14, 8, 1), cloth, mirror_of="loincloth_front")
    model.cube("head", "head", (-4, 46, -6), (8, 8, 8), skin, {
        "north": [(0, 2, 8, 1, shadow), (1, 3, 1, 1, "#F0D55A"), (6, 3, 1, 1, "#F0D55A"), (3, 3, 2, 3, "#5D6B4D"), (3, 5, 2, 1, shadow)],
        "up": [(2, 2, 4, 4, "#62704F")]}, seed=4)
    model.cube("jaw", "jaw", (-4, 44, -7), (8, 3, 8), shadow, {"north": [(1, 0, 6, 1, "#39422E")]}, seed=5)
    model.cube("left_tusk", "jaw", (2, 46, -8), (1, 3, 1), ivory, seed=6)
    model.cube("right_tusk", "jaw", (-3, 46, -8), (1, 3, 1), ivory, mirror_of="left_tusk")
    model.cube("left_upper_arm", "left_upper_arm", (9, 30, -3), (6, 13, 6), skin, {"sides": [(1, 3, 1, 1, "#8B9A75")]}, seed=7)
    model.cube("right_upper_arm", "right_upper_arm", (-15, 30, -3), (6, 13, 6), skin, mirror_of="left_upper_arm")
    hand = {"sides": [(0, 10, 6, 3, "#5F6D4E"), (1, 12, 1, 1, shadow), (3, 12, 1, 1, shadow)], "down": [(0, 0, 6, 6, "#5F6D4E")]}
    model.cube("left_forearm", "left_forearm", (9, 17, -3), (6, 13, 6), skin, hand, seed=8)
    model.cube("right_forearm", "right_forearm", (-15, 17, -3), (6, 13, 6), skin, mirror_of="left_forearm")
    toes = {"north": [(1, 16, 2, 2, "#CFC8A8"), (5, 16, 2, 2, "#CFC8A8")], "sides": [(0, 0, 8, 2, "#62704F")]}
    model.cube("left_leg", "left_leg", (1, 0, -4), (8, 18, 8), skin, toes, seed=9)
    model.cube("right_leg", "right_leg", (-9, 0, -4), (8, 18, 8), skin, mirror_of="left_leg")
    model.cube("club_handle", "club", (-13.5, 18, -17), (3, 3, 14), wood, {"all": [(1, 1, 1, 1, "#4E3620")]}, seed=10)
    studs = [(1, 1, 1, 1, "#3D2A18"), (4, 3, 1, 1, "#3D2A18"), (2, 4, 1, 1, "#8A6238")]
    model.cube("club_head", "club", (-15, 16.5, -28), (6, 6, 11), wood, {"all": studs, "sides": [(8, 2, 1, 1, "#3D2A18")]}, seed=11)

    model.animation("walk", 1.2, True, {
        "left_leg": wave(0, 26, 1.2), "right_leg": wave(0, 26, 1.2, math.pi),
        "left_upper_arm": wave(0, 14, 1.2, math.pi), "right_upper_arm": wave(0, 10, 1.2),
        "body": wave(2, 3, 1.2), "belly": wave(0, 2, 1.2, 0, 4), "head": wave(2, 3, 1.2, math.pi),
    })
    model.animation("swing", 0.8, False, {
        "body": [rot(0), rot(0.25, 0, -28), rot(0.45, -8, 34), rot(0.8)],
        "right_upper_arm": [rot(0), rot(0.25, 40, 0, -30), rot(0.45, 85, 0, 10), rot(0.8)],
        "right_forearm": [rot(0), rot(0.25, 25), rot(0.45, 10), rot(0.8)],
        "left_upper_arm": [rot(0), rot(0.25, -20, 0, 15), rot(0.45, 10), rot(0.8)],
        "head": [rot(0), rot(0.25, 0, 18), rot(0.45, 0, -20), rot(0.8)],
    })
    model.animation("slam_windup", 1.5, False, {
        "body": [rot(0), rot(0.5, 12), rot(1.5, 16)],
        "head": [rot(0), rot(0.5, 20), rot(1.5, 24)],
        "jaw": [rot(0), rot(0.5, -18), rot(1.5, -22)],
        "right_upper_arm": [rot(0), rot(0.5, 165, 0, 8), rot(0.75, 170, 0, 4), rot(1.0, 164, 0, 8), rot(1.25, 171, 0, 4), rot(1.5, 166, 0, 8)],
        "left_upper_arm": [rot(0), rot(0.5, 160, 0, -14), rot(0.75, 165, 0, -10), rot(1.0, 159, 0, -14), rot(1.25, 166, 0, -10), rot(1.5, 161, 0, -14)],
        "right_forearm": [rot(0), rot(0.5, 20), rot(1.5, 24)],
        "left_forearm": [rot(0), rot(0.5, 20), rot(1.5, 24)],
    })
    model.animation("slam", 0.7, False, {
        "body": [rot(0, 16), rot(0.15, -28), rot(0.4, -28), rot(0.7)],
        "head": [rot(0, 24), rot(0.15, -10), rot(0.7)],
        "right_upper_arm": [rot(0, 166, 0, 8), rot(0.15, 35), rot(0.4, 35), rot(0.7)],
        "left_upper_arm": [rot(0, 161, 0, -14), rot(0.15, 40), rot(0.4, 40), rot(0.7)],
        "right_forearm": [rot(0, 24), rot(0.15, 30), rot(0.4, 30), rot(0.7)],
        "left_forearm": [rot(0, 24), rot(0.15, 30), rot(0.4, 30), rot(0.7)],
    })
    model.animation("throw", 0.8, False, {
        "body": [rot(0), rot(0.3, 10, 20), rot(0.5, -14, -18), rot(0.8)],
        "left_upper_arm": [rot(0), rot(0.3, 155, 0, -10), rot(0.5, 30), rot(0.8)],
        "left_forearm": [rot(0), rot(0.3, 35), rot(0.5, 5), rot(0.8)],
        "head": [rot(0), rot(0.3, 12), rot(0.5, -8), rot(0.8)],
    })
    model.animation("stunned", 2.0, True, {
        "whole": [pos(0, 0, -13), pos(2.0, 0, -13)],
        "left_leg": [rot(0, 84, 0, 8), rot(2.0, 84, 0, 8)],
        "right_leg": [rot(0, 84, 0, -8), rot(2.0, 84, 0, -8)],
        "body": wave(2, 5, 2.0, 0, 4, (-12, 0, 0)),
        "head": wave(2, 14, 2.0, math.pi / 2, 4, (-20, 0, 0)),
        "jaw": [rot(0, -20), rot(2.0, -20)],
        "left_upper_arm": wave(0, 4, 2.0, 0, 4, (10, 0, 12)), "right_upper_arm": wave(0, 4, 2.0, math.pi, 4, (10, 0, -12)),
    })
    model.animation("death", 1.5, False, {
        "whole": [both(0, (0, 0, 0), (0, 0, 0)), both(0.5, (-18, 0, 0), (0, -2, 0)), both(1.1, (-90, 0, 0), (0, 5, 0)), both(1.5, (-90, 0, 0), (0, 5, 0))],
        "head": [rot(0), rot(0.5, 25), rot(1.1, -10), rot(1.5, -10)],
        "left_upper_arm": [rot(0), rot(0.5, 0, 0, 35), rot(1.1, 60, 0, 50), rot(1.5, 60, 0, 50)],
        "right_upper_arm": [rot(0), rot(0.5, 0, 0, -35), rot(1.1, 60, 0, -50), rot(1.5, 60, 0, -50)],
        "jaw": [rot(0), rot(0.5, -25), rot(1.5, -25)],
    })
    return model


def umbral_archmage():
    robe, lining, gold, void, eyes, skin, shard = "#2B1C40", "#3F2A5E", "#D9B44C", "#0E0A16", "#D7B8FF", "#B8B2C8", "#C8C8C8"
    model = Entity("umbral_archmage", "UmbralArchmage", (64, 64), 38)
    model.bone("whole")
    model.bone("body", "whole", (0, 12, 0))
    model.bone("head", "body", (0, 24, 0))
    model.bone("left_arm", "body", (6, 22, 0))
    model.bone("right_arm", "body", (-6, 22, 0))
    model.bone("skirt_upper", "body", (0, 12, 0))
    model.bone("skirt_mid", "skirt_upper", (0, 8, 0))
    model.bone("skirt_lower", "skirt_mid", (0, 4, 0))
    model.bone("shards", "whole", (0, 18, 0))
    model.cube("head", "head", (-4, 24, -4), (8, 8, 8), robe, {
        "north": [(1, 1, 6, 7, void), (2, 3, 1, 1, eyes), (5, 3, 1, 1, eyes), (3, 6, 2, 1, "#4A4460")],
        "down": [(1, 0, 6, 6, void)], "up": [(3, 0, 2, 8, lining)]}, seed=1)
    model.cube("hood_back", "head", (-3, 21, 2), (6, 6, 2), robe, {"sides": [(0, 5, 6, 1, gold)]}, seed=2)
    model.cube("crown", "head", (-3, 32, -3), (6, 2, 6), gold, {
        "sides": [(1, 0, 1, 1, T), (4, 0, 1, 1, T), (2, 1, 2, 1, "#F3DC8A")], "up": [(1, 1, 4, 4, T)], "down": [(0, 0, 6, 6, T)]}, seed=3)
    model.cube("torso", "body", (-4, 12, -2), (8, 12, 4), robe, {
        "north": [(3, 0, 2, 10, lining), (0, 10, 8, 1, gold), (3, 10, 2, 2, "#F3DC8A"), (3, 1, 2, 1, gold)],
        "south": [(0, 10, 8, 1, gold)], "east": [(0, 10, 4, 1, gold)], "west": [(0, 10, 4, 1, gold)]}, seed=4)
    pad = {"sides": [(0, 2, 6, 1, gold)], "up": [(0, 0, 4, 1, gold), (0, 5, 4, 1, gold), (1, 2, 2, 2, lining)]}
    model.cube("left_pad", "left_arm", (4, 21, -3), (4, 3, 6), lining, pad, seed=5)
    model.cube("right_pad", "right_arm", (-8, 21, -3), (4, 3, 6), lining, mirror_of="left_pad")
    sleeve = {"sides": [(0, 9, 4, 1, gold), (1, 3, 1, 4, lining)], "down": [(0, 0, 4, 4, void), (1, 1, 2, 2, skin)]}
    model.cube("left_arm", "left_arm", (4, 11, -2), (4, 10, 4), robe, sleeve, seed=6)
    model.cube("right_arm", "right_arm", (-8, 11, -2), (4, 10, 4), robe, mirror_of="left_arm")
    model.cube("skirt_upper", "skirt_upper", (-5, 8, -3), (10, 4, 6), robe, {"north": [(4, 0, 2, 4, lining)]}, seed=7)
    model.cube("skirt_mid", "skirt_mid", (-6, 4, -3.5), (12, 4, 7), robe, {"north": [(5, 0, 2, 4, lining)]}, seed=8)
    model.cube("skirt_lower", "skirt_lower", (-7, 0, -4), (14, 4, 8), robe, {
        "sides": [(0, 3, 14, 1, gold), (2, 2, 1, 1, gold), (11, 2, 1, 1, gold)], "north": [(6, 0, 2, 3, lining)]}, seed=9)
    model.cube("staff_lower", "right_arm", (-6.5, 4, -4.5), (1, 14, 1), "#17121F", seed=10)
    model.cube("staff_upper", "right_arm", (-6.5, 18, -4.5), (1, 14, 1), "#17121F", mirror_of="staff_lower")
    crescent = [(0, 0, 1, 1, T), (4, 0, 1, 1, T), (0, 4, 1, 1, T), (4, 4, 1, 1, T), (1, 0, 3, 3, T), (2, 1, 1, 1, eyes)]
    model.cube("staff_head", "right_arm", (-8.5, 32, -4.5), (5, 5, 1), gold, {
        "north": crescent, "south": crescent, "up": [(1, 0, 3, 1, T)], "east": [(0, 0, 1, 2, T)], "west": [(0, 0, 1, 2, T)]}, seed=11)
    model.cube("shard_a", "shards", (8, 19, -0.5), (2, 3, 1), shard, {"north": [(1, 0, 1, 1, T)], "south": [(0, 0, 1, 1, T)]}, seed=12)
    model.cube("shard_b", "shards", (-6, 15, 6.5), (2, 3, 1), shard, mirror_of="shard_a", rotation=(0, 60, 0), pivot=(-5, 16.5, 7))
    model.cube("shard_c", "shards", (-6, 22, -7.5), (2, 3, 1), shard, mirror_of="shard_a", rotation=(0, -60, 0), pivot=(-5, 23.5, -7))

    model.animation("float", 4.0, True, {
        "whole": bob(1.2, 4.0, 8),
        "skirt_upper": wave(0, 3, 4.0, 0, 8), "skirt_mid": wave(0, 5, 4.0, -0.8, 8), "skirt_lower": wave(0, 7, 4.0, -1.6, 8),
        "shards": [rot(0), rot(1.0, 0, 90), rot(2.0, 0, 180), rot(3.0, 0, 270), rot(4.0, 0, 360)],
        "left_arm": wave(0, 4, 4.0, 0, 8, (4, 0, 5)),
    })
    model.animation("cast", 0.6, False, {
        "right_arm": [rot(0), rot(0.15, 100, 0, -6), rot(0.4, 92, 0, -6), rot(0.6)],
        "body": [rot(0), rot(0.15, 0, 14), rot(0.4, 0, 10), rot(0.6)],
        "head": [rot(0), rot(0.15, -6), rot(0.6)],
    })
    model.animation("channel", 1.0, True, {
        "left_arm": wave(0, 4, 1.0, 0, 4, (20, 0, 78)), "right_arm": wave(0, 4, 1.0, math.pi, 4, (20, 0, -78)),
        "head": wave(0, 3, 1.0, 0, 4, (14, 0, 0)), "body": wave(0, 2, 1.0, 0, 4, (6, 0, 0)),
    })
    model.animation("stunned", 2.0, True, {
        "whole": [pos(0, 0, -6), pos(1.0, 0, -7), pos(2.0, 0, -6)],
        "body": wave(2, 4, 2.0, 0, 4, (-18, 0, 0)),
        "head": wave(2, 8, 2.0, math.pi / 2, 4, (-38, 0, 0)),
        "left_arm": wave(0, 5, 2.0, 0, 4, (-12, 0, 6)), "right_arm": wave(0, 5, 2.0, math.pi, 4, (-12, 0, -6)),
    })
    model.animation("death", 2.0, False, {
        "whole": [pos(0), pos(0.6, 0, 3), pos(2.0, 0, -12)],
        "body": [rot(0), rot(0.6, 20), rot(2.0, -70)],
        "head": [rot(0), rot(0.6, 30), rot(2.0, -30)],
        "left_arm": [rot(0), rot(0.6, 0, 0, 80), rot(2.0, -20, 0, 20)],
        "right_arm": [rot(0), rot(0.6, 0, 0, -80), rot(2.0, -20, 0, -20)],
        "skirt_lower": [rot(0), rot(2.0, 30)],
    })
    return model


SHIELD_COLORS = {"fire": "#FF7A3C", "ice": "#8CE4FF", "lightning": "#FFE45C", "arcane": "#C77DFF"}
CREATURES = {"niffler": niffler, "cornish_pixie": cornish_pixie, "dementor": dementor, "troll": troll,
             "umbral_archmage": umbral_archmage}
