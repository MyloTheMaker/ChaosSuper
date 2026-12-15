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

os.makedirs("docs/robot_part_templates", exist_ok=True)
always = lambda t: t is None
out = {
    "head_template": (["head"], lambda t: t is None or t == "head:0"),
    "arm_template": (["right_arm", "right_fore"], lambda t: t is None or t == "arms:0"),
    "leg_template": (["right_leg", "right_shin"], lambda t: t is None or t == "legs:0,2"),
    "body_template": (["body"], always),
}
for name, (bones, ok) in out.items():
    p = f"docs/robot_part_templates/{name}.bbmodel"
    json.dump(template(name, bones, ok), open(p, "w"))
    print("wrote", p, len(template(name, bones, ok)["elements"]), "cubes")
