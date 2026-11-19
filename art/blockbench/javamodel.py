"""Java block and item models: per-face UV cuboids packed into one painted texture.

Coordinates are model units, sixteen to a block. `density` is texture pixels per model unit.
"""
import json
import math

from PIL import Image

from bbkit import ASSETS, FACES, ROOT, paint_details, paint_face, tones, write_json, write_text

RECT_OF = {"north": "ns", "south": "ns", "east": "ew", "west": "ew", "up": "ud", "down": "ud"}
LIGHT = {"ns": 1.0, "ew": 0.9, "ud": 1.06}


class JavaModel:
    def __init__(self, name, kind, texture_size, density=1, texture=None):
        self.name, self.kind, self.texture_size, self.density = name, kind, texture_size, density
        self.texture = texture or name
        self.groups, self.cubes, self.display = [], [], {}

    def group(self, name, origin=(8, 8, 8)):
        self.groups.append({"name": name, "origin": list(origin)})

    def cube(self, name, group, start, end, color="#FFFFFF", *, tint=None, emission=0, shade=True, rotation=None,
             pivot=None, faces=FACES, details=None, share=None, seed=0, paint=None, lit_only=False):
        """`paint` is a function (width, height) -> rows of colours or None, used instead of the grain fill."""
        self.cubes.append({"name": name, "group": group, "from": list(start), "to": list(end), "color": color,
                           "tint": tint, "emission": emission, "shade": shade, "rotation": rotation,
                           "pivot": list(pivot) if pivot else [(start[i] + end[i]) / 2 for i in range(3)],
                           "faces": tuple(faces), "details": details or {}, "share": share, "seed": seed,
                           "paint": paint, "lit_only": lit_only})

    def plane(self, name, group, start, end, paint, **options):
        """A flat sheet, textured on its two large sides."""
        size = [abs(end[i] - start[i]) for i in range(3)]
        thin = size.index(min(size))
        faces = {0: ("east", "west"), 1: ("up", "down"), 2: ("north", "south")}[thin]
        self.cube(name, group, start, end, paint=paint, faces=faces, **options)

    def rect_sizes(self, cube):
        w, h, d = (max(1, round(abs(cube["to"][i] - cube["from"][i]) * self.density)) for i in range(3))
        sizes = {"ns": (w, h), "ew": (d, h), "ud": (w, d)}
        return {key: sizes[key] for key in dict.fromkeys(RECT_OF[face] for face in cube["faces"])}

    def pack(self):
        width, height = self.texture_size
        own = [cube for cube in self.cubes if not cube["share"]]
        rects = []
        for cube in own:
            cube["rects"] = {}
            sizes = self.rect_sizes(cube)
            if "ew" in sizes and "ns" in sizes and sizes["ew"] == sizes["ns"] and not cube["paint"]:
                sizes.pop("ew")
                cube["alias"] = {"ew": "ns"}
            for key, size in sizes.items():
                rects.append((cube, key, size))
        shelves, bottom = [], 0
        for cube, key, (w, h) in sorted(rects, key=lambda r: (-r[2][1], -r[2][0])):
            shelf = next((s for s in shelves if s["x"] + w <= width and h <= s["h"]), None)
            if shelf is None:
                shelf = {"x": 0, "y": bottom, "h": h}
                shelves.append(shelf)
                bottom += h
            if w > width or bottom > height:
                raise ValueError(f"{self.name}: {cube['name']} does not fit a {width}x{height} texture")
            cube["rects"][key] = (shelf["x"], shelf["y"], w, h)
            shelf["x"] += w
        by_name = {cube["name"]: cube for cube in own}
        for cube in self.cubes:
            if cube["share"]:
                cube["rects"], cube["alias"] = by_name[cube["share"]]["rects"], by_name[cube["share"]].get("alias", {})
        return bottom

    def paint(self):
        image = Image.new("RGBA", self.texture_size, (0, 0, 0, 0))
        for cube in self.cubes:
            if cube["share"]:
                continue
            for key, (x0, y0, w, h) in cube["rects"].items():
                if cube["paint"]:
                    rows = cube["paint"](w, h)
                    for y, row in enumerate(rows[:h]):
                        for x, color in enumerate(row[:w]):
                            if color:
                                paint_details(image, x0, y0, w, h, [(x, y, 1, 1, color)])
                else:
                    paint_face(image, x0, y0, w, h, tones(cube["color"]), cube["seed"] + len(key), LIGHT[key])
                for name in ("all", "sides" if key != "ud" else None, key):
                    if name and name in cube["details"]:
                        paint_details(image, x0, y0, w, h, cube["details"][name])
        return image

    def face_uv(self, cube, face):
        key = RECT_OF[face]
        x, y, w, h = cube["rects"][cube.get("alias", {}).get(key, key)]
        if face in ("south", "west"):
            return [x + w, y, x, y + h]
        return [x, y, x + w, y + h]

    def texture_path(self):
        return ASSETS / f"textures/{self.kind}/{self.texture}.png"

    def build(self, bb, variants, source, preview_center, preview_span, textured=True):
        """`variants` maps an output model name to a predicate over cubes that keeps or drops each one."""
        used = self.pack()
        if textured:
            self.texture_path().parent.mkdir(parents=True, exist_ok=True)
            self.paint().save(self.texture_path())
        bb.new_project(self.name, "java_block", *self.texture_size)
        bb.tool("create_texture", {"name": f"{self.texture}.png", "width": self.texture_size[0],
                                   "height": self.texture_size[1], "data": str(self.texture_path())})
        bb.js("(()=>{const t=Texture.all[0];t.namespace='tcmagic';t.folder=%s;t.particle=true;"
              "Project.ambientocclusion=%s;return {ok:true}})()" % (json.dumps(self.kind), "false" if self.kind == "block" else "true"))
        for group in self.groups:
            bb.tool("add_group", {"name": group["name"], "origin": group["origin"]})
        patch = {}
        for cube in self.cubes:
            element = {"name": cube["name"], "from": cube["from"], "to": cube["to"], "origin": cube["pivot"],
                       "shade": cube["shade"], "light_emission": cube["emission"]}
            if cube["rotation"]:
                element["rotation"] = list(cube["rotation"])
            bb.tool("place_cube", {"elements": [element], "group": cube["group"], "texture": f"{self.texture}.png",
                                   "faces": [{"face": face, "uv": self.face_uv(cube, face)} for face in cube["faces"]]})
            patch[cube["name"]] = {"tint": cube["tint"], "off": [face for face in FACES if face not in cube["faces"]]}
        bb.js("(()=>{const p=%s;let n=0;Cube.all.forEach(c=>{const s=p[c.name];if(!s)return;n++;"
              "s.off.forEach(f=>{c.faces[f].texture=null});"
              "if(s.tint!==null){Object.values(c.faces).forEach(f=>{if(f.texture!==null)f.tint=s.tint})}});"
              "Canvas.updateAllFaces();return {patched:n}})()" % json.dumps(patch))
        for slot, transform in self.display.items():
            bb.js("(()=>{const s=%s,t=%s;const d=new DisplaySlot(s,{});d.rotation=t.rotation||[0,0,0];"
                  "d.translation=t.translation||[0,0,0];d.scale=t.scale||[1,1,1];Project.display_settings[s]=d;"
                  "return {ok:true}})()" % (json.dumps(slot), json.dumps(transform)))
        write_text(source, bb.project_file())
        reports, sheets = {}, {}
        for output, keep in variants.items():
            kept = [cube["name"] for cube in self.cubes if keep(cube)]
            bb.js("(()=>{const k=new Set(%s);Cube.all.forEach(c=>{c.export=k.has(c.name);c.visibility=k.has(c.name)});"
                  "Canvas.updateVisibility();return {kept:k.size}})()" % json.dumps(kept))
            model = json.loads(bb.export("java_block"))
            model["textures"] = {"0": f"tcmagic:{self.kind}/{self.texture}", "particle": f"tcmagic:{self.kind}/{self.texture}"}
            self.finish(model, output)
            write_json(ASSETS / f"models/{self.kind}/{output}.json", model)
            reports[output] = len(model["elements"])
            sheets[output] = bb.previews(output, preview_center, preview_span, (-8, 0, -8))
        bb.close_project()
        return {"elements": reports, "texture_rows_used": used, "sheets": sheets}

    def finish(self, model, output):
        """Hook for per-variant adjustments of the exported model."""


def sprite(rows, palette):
    """Turns ASCII art into a paint function; '.' is transparent."""
    def paint(width, height):
        result = []
        for y in range(height):
            row = rows[y] if y < len(rows) else ""
            result.append([palette.get(row[x]) if x < len(row) else None for x in range(width)])
        return result
    return paint


def foliage(clumps, palette, stems=(), flowers=()):
    """Paints leaf clumps (cx, cy, rx, ry) from the top-left, stems (x, top) down to the ground and flower dots."""
    dark, low, base, bright = palette

    def paint(width, height):
        rows = [[None] * width for _ in range(height)]
        for x, top in stems:
            for y in range(max(0, top), height):
                if 0 <= x < width:
                    rows[y][x] = dark if (y + x) % 3 else low
        for cx, cy, rx, ry in clumps:
            for y in range(height):
                for x in range(width):
                    distance = ((x + 0.5 - cx) / rx) ** 2 + ((y + 0.5 - cy) / ry) ** 2
                    if distance > 1.0 or (distance > 0.62 and (x * 3 + y * 5) % 4 == 0):
                        continue
                    slope = (x - cx) / rx + (y - cy) / ry
                    rows[y][x] = bright if slope < -0.75 else base if slope < 0.1 else low if slope < 0.85 else dark
        for x, y, color in flowers:
            if 0 <= x < width and 0 <= y < height:
                rows[y][x] = color
        return rows
    return paint


def flare(size, bright="#FFFFFF", soft="#E6E6E6"):
    """A four pointed sparkle, greyscale so the item model definition can tint it."""
    def paint(width, height):
        rows = [[None] * width for _ in range(height)]
        cx, cy = (width - 1) / 2, (height - 1) / 2
        for y in range(height):
            for x in range(width):
                dx, dy = abs(x - cx), abs(y - cy)
                if dx < 1 or dy < 1:
                    rows[y][x] = bright
                elif dx + dy <= min(width, height) * 0.36:
                    rows[y][x] = bright if dx + dy <= 2 else soft
        return rows
    return paint


def along(pivot, angle_degrees, length, axis="z"):
    """End point of a segment that starts at `pivot` pointing up and is rotated about `axis`."""
    angle = math.radians(angle_degrees)
    x, y, z = pivot
    if axis == "z":
        return (x - length * math.sin(angle), y + length * math.cos(angle), z)
    return (x, y + length * math.cos(angle), z + length * math.sin(angle))
