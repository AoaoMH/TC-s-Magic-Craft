"""Drives a running Blockbench through its MCP plugin to build the mod's models.

Blockbench (5.2+) must be open with the MCP plugin listening on the loopback endpoint. Every
model is described as data in this package, painted with Pillow, assembled in Blockbench with the
plugin's native tools, exported with Blockbench's own codecs and captured from four angles.
"""
import base64
import io
import json
import math
import urllib.request
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/tcmagic"
PREVIEW = ROOT / "art/preview"
URL = "http://127.0.0.1:3000/bb-mcp"
FACES = ("north", "east", "south", "west", "up", "down")


class Blockbench:
    """Minimal JSON-RPC client for the unauthenticated loopback MCP endpoint."""

    def __init__(self, url=URL, timeout=60):
        self.url, self.timeout, self.session, self.protocol, self.seq = url, timeout, None, None, 0
        info = self.call("initialize", {"protocolVersion": "2025-03-26", "capabilities": {},
                                        "clientInfo": {"name": "tcmagic-art", "version": "1.0"}})
        self.protocol = info.get("protocolVersion")
        self._post({"jsonrpc": "2.0", "method": "notifications/initialized", "params": {}}, True)

    def _post(self, payload, notification=False):
        headers = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
        if self.session:
            headers["Mcp-Session-Id"] = self.session
        if self.protocol:
            headers["MCP-Protocol-Version"] = self.protocol
        request = urllib.request.Request(self.url, json.dumps(payload).encode(), headers, method="POST")
        with urllib.request.urlopen(request, timeout=self.timeout) as response:
            self.session = response.headers.get("Mcp-Session-Id") or self.session
            if notification:
                return None
            text = response.read().decode("utf-8")
            if "text/event-stream" in response.headers.get("Content-Type", ""):
                messages = []
                for block in text.replace("\r\n", "\n").split("\n\n"):
                    data = "\n".join(line[5:].lstrip(" ") for line in block.splitlines() if line.startswith("data:"))
                    if data:
                        messages.append(json.loads(data))
                message = next(m for m in messages if m.get("id") == payload["id"])
            else:
                message = json.loads(text)
            if "error" in message:
                raise RuntimeError(f"MCP error: {message['error']}")
            return message["result"]

    def call(self, method, params):
        self.seq += 1
        return self._post({"jsonrpc": "2.0", "id": self.seq, "method": method, "params": params})

    def tool(self, name, arguments=None):
        result = self.call("tools/call", {"name": name, "arguments": arguments or {}})
        if result.get("isError"):
            raise RuntimeError(f"{name} failed: {str(result.get('content'))[:1500]}")
        return result

    def data(self, name, arguments=None):
        result = self.tool(name, arguments)
        if "structuredContent" in result:
            return result["structuredContent"]
        for part in result.get("content", []):
            if part.get("type") == "text":
                try:
                    return json.loads(part["text"])
                except json.JSONDecodeError:
                    continue
        return None

    def js(self, code):
        """Evaluates comment-free JavaScript inside Blockbench and returns its JSON result."""
        return self.data("risky_eval", {"code": code})

    def image(self, name, arguments):
        result = self.tool(name, arguments)
        part = next(p for p in result["content"] if p.get("type") == "image")
        return Image.open(io.BytesIO(base64.b64decode(part["data"]))).convert("RGBA")

    def close(self):
        if self.session:
            headers = {"Mcp-Session-Id": self.session}
            try:
                urllib.request.urlopen(urllib.request.Request(self.url, headers=headers, method="DELETE"), timeout=10)
            except Exception:
                pass
            self.session = None

    def __enter__(self):
        return self

    def __exit__(self, *args):
        self.close()

    def new_project(self, name, model_format, width, height):
        if self.js("(()=>({open: ModelProject.all.length}))()")["open"]:
            raise RuntimeError("Blockbench has open projects; close them before building so nothing is overwritten")
        self.tool("create_project", {"name": name, "format": model_format})
        version = "Project.java_block_version='26.1';" if model_format == "java_block" else ""
        self.js(f"(()=>{{Project.texture_width={width};Project.texture_height={height};{version}"
                f"Project.geometry_name={json.dumps(name)};return {{ok:true}}}})()")

    def close_project(self):
        self.js("(async()=>{await Project.close(true);return {left: ModelProject.all.length}})()")

    def project_file(self):
        """The live project compiled by Blockbench's own project codec."""
        return self.data("export_model", {"codec_id": "project", "max_content_length": 2000000})["content"]

    def export(self, codec):
        return self.data("export_model", {"codec_id": codec, "max_content_length": 2000000})["content"]

    def previews(self, name, center, span, offset=(0, 0, 0)):
        """Renders front, side, back and oblique views off screen and returns a 2x2 contact sheet."""
        folder = PREVIEW / name
        folder.mkdir(parents=True, exist_ok=True)
        distance = span / 2 / math.tan(math.radians(15)) * 1.3
        cx, cy, cz = (center[i] + offset[i] for i in range(3))
        views = {
            "front": (cx, cy, cz - distance),
            "side": (cx + distance, cy, cz),
            "back": (cx, cy, cz + distance),
            "oblique": (cx + distance * 0.62, cy + distance * 0.45, cz - distance * 0.62),
        }
        view_id = "tcmagic_" + name[:40]
        self.tool("set_mode", {"mode_id": "edit"})
        self.js("(()=>{if(typeof Animator!=='undefined'&&Animator.open){Animator.leave()}Canvas.updateAllBones();Canvas.updateAllPositions();return {mode: Modes.selected.id}})()")
        self.tool("create_offscreen_view", {"id": view_id, "width": 512, "height": 512, "antialias": False, "copy_view": "none"})
        sheet = Image.new("RGBA", (1024, 1024), (32, 39, 49, 255))
        try:
            for index, (label, position) in enumerate(views.items()):
                shot = self.image("set_camera_angle", {"view": view_id, "position": list(position), "target": [cx, cy, cz],
                                                         "projection": "perspective", "fov": 30, "format": "png"})
                shot.save(folder / f"{label}.png")
                sheet.alpha_composite(shot.resize((512, 512)), ((index % 2) * 512, (index // 2) * 512))
        finally:
            try:
                self.tool("delete_offscreen_view", {"view": view_id})
            except RuntimeError as error:
                if "onContextMenu is not defined" not in str(error):
                    raise
        return sheet


def rgba(color):
    color = color.lstrip("#")
    if len(color) == 6:
        color += "FF"
    return tuple(int(color[i:i + 2], 16) for i in (0, 2, 4, 6))


def shade(color, factor):
    r, g, b, a = rgba(color)
    if factor >= 1:
        mix = factor - 1
        lift = lambda c: min(255, round(c * (1 + mix * 1.4) + 255 * mix * 0.22))
        return "#%02X%02X%02X%02X" % (lift(r), lift(g), lift(b), a)
    return "#%02X%02X%02X%02X" % (round(r * factor), round(g * factor), round(b * factor), a)


def tones(color):
    """Dark, base, light and bright tones of one material colour."""
    return (shade(color, 0.72), shade(color, 0.88), color, shade(color, 1.16))


def paint_face(image, x0, y0, width, height, palette, seed=0, light=1.0, bevel=True):
    """Fills one face with a deterministic three-tone grain and a one pixel bevel."""
    dark, low, base, bright = palette
    for y in range(height):
        for x in range(width):
            wave = (x * 5 + y * 3 + seed * 7) % 11
            tone = base if wave in (0, 2, 3, 5, 7, 8) else low if wave in (1, 6, 9) else bright if wave == 4 else dark
            if bevel and width >= 3 and height >= 3:
                if y == 0 or x == 0:
                    tone = bright if (x + y) % 3 else base
                if y == height - 1 or x == width - 1:
                    tone = dark
            image.putpixel((x0 + x, y0 + y), rgba(shade(tone, light) if light != 1.0 else tone))


def paint_details(image, x0, y0, width, height, details):
    """Draws rectangles given as (x, y, w, h, colour) relative to the face; colours may carry alpha."""
    for x, y, w, h, color in details:
        for py in range(max(0, y), min(height, y + h)):
            for px in range(max(0, x), min(width, x + w)):
                image.putpixel((x0 + px, y0 + py), rgba(color))


def write_text(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def write_json(path, value):
    write_text(path, json.dumps(value, indent=2, ensure_ascii=False) + "\n")
