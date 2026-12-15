"""
Writes Blockbench templates of the Comet robot's built-in parts (docs/robot_part_templates/*.bbmodel), laid out the
way the custom-part importer expects: around 0,0,0 at the joint, y up, in pixels, with the greyscale texture embedded.
Open one in Blockbench (File > Open), reshape it, and import it at a Robot Workshop.
"""
import base64, io, json, os, runpy, uuid
from PIL import Image

g = runpy.run_path("tools/gen_robot.py")  # regenerates the model data and gives us its cuboids and UVs
C, UV = g["C"], g["uv"]
tex = open(g["OUT_TEX"], "rb").read()
SRC = "data:image/png;base64," + base64.b64encode(tex).decode()

def faces(u, v, w, h, d, mirror):
    f = {
        "north": [u + d, v + d, u + d + w, v + d + h],
        "south": [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h],
        "east": [u, v + d, u + d, v + d + h],
        "west": [u + d + w, v + d, u + 2 * d + w, v + d + h],
        "up": [u + d, v, u + d + w, v + d],
        "down": [u + d + w, v + d, u + d + 2 * w, v],
    }
    if mirror:  # x is flipped going into Blockbench, so the side faces swap
        f["east"], f["west"] = f["west"], f["east"]
    return {k: {"uv": val, "texture": 0} for k, val in f.items()}

def template(name, bones, tag_ok):
    elements, kids = [], []
    for i, (bone, group, tag, x, y, z, w, h, d, style) in enumerate(C):
        if bone not in bones or not tag_ok(tag):
            continue
        # robot model space (y down, x mirrored) -> Blockbench (y up), relative to the joint
        frm = [-(x + w), -(y + h), z]
        to = [-x, -y, z + d]
        uid = str(uuid.uuid4())
        u, v = UV[i]
        elements.append({"name": f"{group}_{i}", "type": "cube", "uuid": uid, "from": frm, "to": to, "origin": [0, 0, 0],
                         "box_uv": False, "faces": faces(u, v, w, h, d, True)})
        kids.append(uid)
    return {
        "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
        "name": name,
        "resolution": {"width": 128, "height": 128},
        "elements": elements,
        "outliner": [{"name": name, "origin": [0, 0, 0], "rotation": [0, 0, 0], "uuid": str(uuid.uuid4()), "children": kids}],
        "textures": [{"name": "comet_robot", "source": SRC, "uuid": str(uuid.uuid4())}],
    }

# every built-in piece, so players can start from any of them
def tagged(slot, value):
    def ok(t):
        if t is None:
            return True
        s, vals = t.split(":")
        return s == slot and str(value) in vals.split(",")
    return ok

def only(slot, value):
    """Only the pieces for this part, not the always-there ones (used for back parts)."""
    def ok(t):
        return t is not None and t.split(":")[0] == slot and str(value) in t.split(":")[1].split(",")
    return ok

PARTS = {"head": ["dome", "crest", "horned", "hood"], "arms": ["claws", "heavy", "blaster"],
         "legs": ["standard", "thrusters", "springs"], "back": ["none", "jetpack", "shield", "fins"]}
BONES = {"head": ["head"], "arms": ["right_arm", "right_fore"], "legs": ["right_leg", "right_shin"], "back": ["back"]}
out = {}
for slot, names in PARTS.items():
    for i, n in enumerate(names):
        if slot == "back" and n == "none":
            continue
        out[f"{slot}_{n}"] = (BONES[slot], only(slot, i) if slot == "back" else tagged(slot, i))
out["body_standard"] = (["body"], lambda t: t is None)

dirs = ["docs/robot_part_templates", "src/main/resources/assets/chaossuper/robot_templates"]
for d in dirs:
    os.makedirs(d, exist_ok=True)
    for f in os.listdir(d):
        if f.endswith(".bbmodel"):
            os.remove(os.path.join(d, f))
for name, (bones, ok) in out.items():
    model = template(name, bones, ok)
    for d in dirs:
        json.dump(model, open(f"{d}/{name}.bbmodel", "w"))
    print("wrote", name, len(model["elements"]), "cubes")
json.dump(sorted(out), open(f"{dirs[1]}/index.json", "w"))
