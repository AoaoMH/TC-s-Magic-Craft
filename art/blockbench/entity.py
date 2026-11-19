"""Entity models: box-UV cubes on named bones, with keyframe animations.

Coordinates are Blockbench editor coordinates: Y up, feet at 0, the creature faces north (-Z).
Rotations are right handed, so +X swings a hanging limb forwards and tips a head upwards.
"""
import re

from PIL import Image

from bbkit import ASSETS, ROOT, paint_details, paint_face, tones, write_text

JAVA_DIR = ROOT / "src/main/java/tc/magiccraft/client/entity"
FACE_LIGHT = {"up": 1.06, "north": 1.0, "east": 0.94, "west": 0.88, "south": 0.9, "down": 0.74}
IMPORTS_GEOMETRY = """import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
"""
IMPORTS_ANIMATION = """import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
"""


class Entity:
    def __init__(self, name, class_name, texture_size, span):
        self.name, self.class_name, self.texture_size, self.span = name, class_name, texture_size, span
        self.bones, self.cubes, self.animations = [], [], []

    def bone(self, name, parent=None, pivot=(0, 0, 0)):
        self.bones.append({"name": name, "parent": parent, "pivot": list(pivot)})

    def cube(self, name, bone, origin, size, color, details=None, mirror_of=None, inflate=0, rotation=None, pivot=None, seed=0):
        """A cuboid from `origin` with integer `size` (w, h, d). `mirror_of` reuses another cube's texture."""
        self.cubes.append({"name": name, "bone": bone, "from": list(origin), "size": list(size), "color": color,
                           "details": details or {}, "mirror_of": mirror_of, "inflate": inflate,
                           "rotation": rotation, "pivot": pivot, "seed": seed})

    def animation(self, name, length, loop, bones):
        """`bones` maps a bone to keyframes (time, rotation or None, position or None)."""
        self.animations.append({"name": name, "length": length, "loop": loop, "bones": bones})

    def pack(self):
        width, height = self.texture_size
        own = [cube for cube in self.cubes if not cube["mirror_of"]]
        shelves, bottom = [], 0
        for cube in sorted(own, key=lambda c: -(c["size"][1] + c["size"][2])):
            w, h, d = cube["size"]
            net_w, net_h = 2 * (w + d), h + d
            shelf = next((s for s in shelves if s["x"] + net_w <= width and net_h <= s["h"]), None)
            if shelf is None:
                shelf = {"x": 0, "y": bottom, "h": net_h}
                shelves.append(shelf)
                bottom += net_h
            if net_w > width or bottom > height:
                raise ValueError(f"{self.name}: {cube['name']} does not fit a {width}x{height} texture")
            cube["uv"] = [shelf["x"], shelf["y"]]
            shelf["x"] += net_w
        by_name = {cube["name"]: cube for cube in own}
        for cube in self.cubes:
            if cube["mirror_of"]:
                cube["uv"] = by_name[cube["mirror_of"]]["uv"]
        return bottom

    def net(self, cube_name):
        """Pixel rectangle (x, y, w, h) of a packed cube's whole box-UV net."""
        cube = next(c for c in self.cubes if c["name"] == cube_name)
        w, h, d = cube["size"]
        return cube["uv"][0], cube["uv"][1], 2 * (w + d), h + d

    def paint(self):
        image = Image.new("RGBA", self.texture_size, (0, 0, 0, 0))
        for cube in self.cubes:
            if cube["mirror_of"]:
                continue
            (u, v), (w, h, d) = cube["uv"], cube["size"]
            rects = {"east": (u, v + d, d, h), "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h),
                     "south": (u + 2 * d + w, v + d, w, h), "up": (u + d, v, w, d), "down": (u + d + w, v, w, d)}
            palette = tones(cube["color"])
            for face, (x0, y0, fw, fh) in rects.items():
                if fw <= 0 or fh <= 0:
                    continue
                paint_face(image, x0, y0, fw, fh, palette, cube["seed"] + len(face), FACE_LIGHT[face])
                for key in ("all", "sides" if face not in ("up", "down") else None, face):
                    if key and key in cube["details"]:
                        paint_details(image, x0, y0, fw, fh, cube["details"][key])
        return image

    def build(self, bb):
        used = self.pack()
        texture_path = ASSETS / f"textures/entity/{self.name}.png"
        texture_path.parent.mkdir(parents=True, exist_ok=True)
        self.paint().save(texture_path)
        bb.new_project(self.name, "modded_entity", *self.texture_size)
        bb.tool("create_texture", {"name": self.name, "width": self.texture_size[0], "height": self.texture_size[1],
                                   "data": str(texture_path)})
        pivots = {}
        for bone in self.bones:
            pivots[bone["name"]] = bone["pivot"]
            bb.tool("add_group", {"name": bone["name"], "origin": bone["pivot"], "parent": bone["parent"] or "root"})
        for bone in self.bones:
            elements = []
            for cube in self.cubes:
                if cube["bone"] != bone["name"]:
                    continue
                element = {"name": cube["name"], "from": cube["from"],
                           "to": [cube["from"][i] + cube["size"][i] for i in range(3)],
                           "origin": cube["pivot"] or pivots[bone["name"]], "uv_offset": cube["uv"]}
                if cube["rotation"]:
                    element["rotation"] = cube["rotation"]
                if cube["inflate"]:
                    element["inflate"] = cube["inflate"]
                if cube["mirror_of"]:
                    element["mirror_uv"] = True
                elements.append(element)
            if elements:
                bb.tool("place_cube", {"elements": elements, "group": bone["name"], "texture": self.name})
        for animation in self.animations:
            bones = {}
            for bone, frames in animation["bones"].items():
                keys = []
                for time, rotation, position in frames:
                    key = {"time": time}
                    if rotation is not None:
                        key["rotation"] = list(rotation)
                    if position is not None:
                        key["position"] = list(position)
                    keys.append(key)
                bones[bone] = keys
            bb.tool("create_animation", {"name": animation["name"], "loop": animation["loop"],
                                         "animation_length": animation["length"], "bones": bones})
        geometry = bb.export("modded_entity")
        animations = bb.js("(()=>({java: AnimationCodec.codecs.modded_entity.compileFile(BBAnimation.all.slice())}))()")["java"]
        sheet = bb.previews(self.name, (0, self.span / 2, 0), self.span)
        write_text(ROOT / f"art/entity/{self.name}.bbmodel", bb.project_file())
        bb.close_project()
        self.write_java(geometry, animations)
        return {"cubes": len(self.cubes), "bones": len(self.bones), "texture_rows_used": used, "sheet": sheet}

    def write_java(self, geometry, animations):
        source = f"art/entity/{self.name}.bbmodel"
        body = geometry.split("PartDefinition partdefinition = meshdefinition.getRoot();", 1)[1]
        body = body.split("return LayerDefinition.create", 1)[0].strip("\n")
        used = set(re.findall(r"\b([a-z_0-9]+)\.addOrReplaceChild", body))
        body = re.sub(r"PartDefinition (\w+) = ", lambda m: m.group(0) if m.group(1) in used else "", body)
        lines = "\n".join("        " + line.strip() if line.strip() else "" for line in body.splitlines())
        write_text(JAVA_DIR / f"{self.class_name}Geometry.java", f"""package tc.magiccraft.client.entity;

{IMPORTS_GEOMETRY}
/** Part tree exported by Blockbench from {source}; regenerate with art/blockbench/build.py. */
final class {self.class_name}Geometry {{
    private {self.class_name}Geometry() {{
    }}

    static LayerDefinition createBodyLayer() {{
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
{lines}

        return LayerDefinition.create(meshdefinition, {self.texture_size[0]}, {self.texture_size[1]});
    }}
}}
""")
        definitions = animations.split("{", 1)[1].rsplit("}", 1)[0]
        definitions = re.sub(r"AnimationDefinition animation\.(\w+) =", lambda m: f"AnimationDefinition {m.group(1).upper()} =", definitions)
        definitions = "\n".join("    " + line.replace("\t", "    ").rstrip()[4:] if line.strip() else "" for line in definitions.strip("\n").splitlines())
        write_text(JAVA_DIR / f"{self.class_name}Animation.java", f"""package tc.magiccraft.client.entity;

{IMPORTS_ANIMATION}
/** Keyframe animations exported by Blockbench from {source}; regenerate with art/blockbench/build.py. */
final class {self.class_name}Animation {{
    private {self.class_name}Animation() {{
    }}

{definitions}
}}
""")
