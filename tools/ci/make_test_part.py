"""Writes a small test robot part (a top hat with a glowing band) as a Blockbench .bbmodel for the CI to load."""
import base64, io, json, sys
from PIL import Image

img = Image.new("RGBA", (16, 16), (30, 30, 36, 255))
for x in range(16):
    for y in range(12, 14):
        img.putpixel((x, y), (255, 255, 255, 255))
glow = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for x in range(16):
    glow.putpixel((x, 0), (120, 255, 200, 255))

def b64(im):
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()

def cube(uuid, frm, to, tex=0, band=False):
    faces = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        faces[f] = {"uv": [0, 12, 16, 14] if band else [0, 0, 8, 8], "texture": tex}
    return {"name": uuid, "type": "cube", "uuid": uuid, "from": frm, "to": to, "origin": [0, 0, 0], "faces": faces}

model = {
    "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
    "name": "test_top_hat",
    "resolution": {"width": 16, "height": 16},
    "elements": [cube("brim", [-6, 7, -6], [6, 8, 6]), cube("crown", [-3.5, 8, -3.5], [3.5, 15, 3.5]),
                 cube("band", [-3.6, 8, -3.6], [3.6, 9.5, 3.6], tex=1)],
    "outliner": [{"name": "hat", "origin": [0, 0, 0], "rotation": [0, 0, 12], "children": ["brim", "crown", "band"]}],
    "textures": [{"name": "hat", "source": b64(img)}, {"name": "hat_glow", "source": b64(glow)}],
}
model["elements"][2]["faces"] = {f: {"uv": [0, 0, 16, 1], "texture": 1} for f in ("north", "south", "east", "west")}
open(sys.argv[1], "w").write(json.dumps(model))
print("wrote", sys.argv[1])
