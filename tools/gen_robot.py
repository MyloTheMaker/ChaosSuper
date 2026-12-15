"""
The Comet robot: an original Eggman-style robot (dome head with a visor slit, chest core, piston joints, shoulder pads)
with swappable parts. Writes the Java model data (client/RobotModelData.java) and the greyscale, paintable texture
(textures/entity/comet_robot.png); every cuboid is tinted at render time by the colour of its part group.

Run from the repo root: python3 tools/gen_robot.py
"""
from PIL import Image

OUT_JAVA = "src/main/java/dev/chaossuper/client/RobotModelData.java"
OUT_TEX = "src/main/resources/assets/chaossuper/textures/entity/comet_robot.png"
GROUPS = ["head", "body", "arms", "legs", "back", "trim", "joints", "glow"]
TEX_W, TEX_H = 128, 128

# bones: name -> (parent, pivot x, y, z)  (model space: y points down, the feet are at y = 24)
BONES = {
    "body": (None, 0, 12, 0),
    "head": ("body", 0, -9, 0),
    "back": ("body", 0, 0, 0),
    "right_arm": ("body", -5.5, -8, 0),
    "right_fore": ("right_arm", 0, 5, 0),
    "left_arm": ("body", 5.5, -8, 0),
    "left_fore": ("left_arm", 0, 5, 0),
    "right_leg": (None, -2.2, 14, 0),
    "right_shin": ("right_leg", 0, 4, 0),
    "left_leg": (None, 2.2, 14, 0),
    "left_shin": ("left_leg", 0, 4, 0),
}

# cuboids: (bone, group, tag, x, y, z, w, h, d, style)
# tag: None (always) or "slot:v1,v2" (only with those parts). Left-side limbs are mirrored from the right.
C = []
def add(bone, group, tag, x, y, z, w, h, d, style="plate"):
    C.append((bone, group, tag, x, y, z, w, h, d, style))

# ---- body
add("body", "body", None, -4, -9, -2.5, 8, 9, 5, "torso")
add("body", "trim", None, -3, -8, -3, 6, 4, 1, "plate")          # chest plate
add("body", "glow", None, -1, -7, -3.5, 2, 2, 1, "glow")         # chest core
add("body", "joints", None, -2.5, 0, -2, 5, 2, 4, "piston")      # waist
add("body", "joints", None, -1.5, -10, -1.5, 3, 1, 3, "piston")  # neck
add("body", "trim", "core:1", -4.5, -6, -1, 1, 2, 2, "vent")     # overcharged: side vents
add("body", "glow", "core:1", 3.5, -6, -1, 1, 2, 2, "glow")
add("body", "trim", "core:2", -4.5, -9, -3, 9, 1, 6, "plate")    # armoured: collar plate
add("body", "glow", "core:3", -0.5, -4, -3.5, 1, 1, 1, "glow")   # repair: green-ish second light (tinted glow)
# ---- head
add("head", "head", None, -4, -7, -4, 8, 7, 8, "dome")
add("head", "glow", None, -3, -5, -4.5, 6, 1, 1, "glow")         # visor slit
add("head", "trim", None, -3, -2.5, -4.5, 6, 2, 1, "grille")     # mouth grille
add("head", "joints", None, -5, -5, -1, 1, 2, 2, "plate")        # ear discs
add("head", "joints", None, 4, -5, -1, 1, 2, 2, "plate")
add("head", "trim", "head:0", 2, -10, 0, 1, 3, 1, "plate")       # antenna
add("head", "glow", "head:0", 2, -11, 0, 1, 1, 1, "glow")
add("head", "trim", "head:1", -0.5, -10, -4, 1, 3, 8, "fin")     # crest
add("head", "trim", "head:2", -4, -10, -1, 1, 3, 1, "plate")     # horns
add("head", "trim", "head:2", 3, -10, -1, 1, 3, 1, "plate")
add("head", "trim", "head:2", -5, -9, -1, 1, 2, 1, "plate")
add("head", "trim", "head:2", 4, -9, -1, 1, 2, 1, "plate")
add("head", "head", "head:3", -4.5, -8, -4.5, 9, 2, 9, "plate")  # hood
add("head", "head", "head:3", -4.5, -6, 3.5, 9, 5, 1, "plate")
# ---- back
add("back", "back", "back:1", -3.5, -8, 2.5, 3, 6, 3, "tank")    # jetpack
add("back", "back", "back:1", 0.5, -8, 2.5, 3, 6, 3, "tank")
add("back", "glow", "back:1", -3, -2, 3, 2, 1, 2, "glow")
add("back", "glow", "back:1", 1, -2, 3, 2, 1, 2, "glow")
add("back", "trim", "back:1", -4, -7, 2.5, 8, 1, 1, "plate")
add("back", "back", "back:2", -3, -8, 2.5, 6, 6, 1, "disc")      # shield generator
add("back", "glow", "back:2", -1, -6, 3.5, 2, 2, 1, "glow")
add("back", "trim", "back:2", -3.5, -8.5, 2.5, 7, 1, 1, "plate")
add("back", "back", "back:3", -4, -9, 2.5, 1, 7, 4, "fin")       # fins
add("back", "back", "back:3", 3, -9, 2.5, 1, 7, 4, "fin")
add("back", "trim", "back:3", -4, -9, 6.5, 1, 3, 1, "plate")
add("back", "trim", "back:3", 3, -9, 6.5, 1, 3, 1, "plate")
# ---- right arm (left is mirrored)
add("right_arm", "trim", None, -2.5, -2, -2, 4, 3, 4, "pad")     # shoulder pad
add("right_arm", "joints", None, -1, 0, -1, 2, 5, 2, "piston")   # upper arm
add("right_fore", "arms", None, -1.5, 0, -1.5, 3, 4, 3, "plate") # forearm
add("right_fore", "joints", "arms:0", -1.5, 4, -1.5, 3, 1, 3, "plate")  # claws
add("right_fore", "trim", "arms:0", -1.5, 5, -1.5, 1, 2, 1, "plate")
add("right_fore", "trim", "arms:0", 0.5, 5, -1.5, 1, 2, 1, "plate")
add("right_fore", "trim", "arms:0", -0.5, 5, 0.5, 1, 2, 1, "plate")
add("right_fore", "arms", "arms:1", -2.5, 4, -2.5, 5, 4, 5, "fist")     # heavy fist
add("right_fore", "trim", "arms:1", -2.5, 5, -3, 5, 1, 1, "plate")
add("right_fore", "arms", "arms:2", -1.5, 4, -1.5, 3, 4, 3, "barrel")   # blaster
add("right_fore", "trim", "arms:2", -2, 4, -2, 4, 1, 4, "plate")
add("right_fore", "glow", "arms:2", -1, 8, -1, 2, 1, 2, "glow")
# ---- right leg (left is mirrored)
add("right_leg", "joints", None, -1, 0, -1, 2, 4, 2, "piston")   # thigh
add("right_leg", "trim", None, -1.5, -0.5, -1.5, 3, 1, 3, "plate")
add("right_shin", "legs", None, -1.5, 0, -1.5, 3, 4, 3, "plate") # shin
add("right_shin", "trim", None, -1.5, -0.5, -2, 3, 1, 1, "plate")       # knee cap
add("right_shin", "legs", "legs:0,2", -2, 4, -3.5, 4, 2, 5, "foot")    # foot
add("right_shin", "trim", "legs:0,2", -2, 5, -4, 4, 1, 1, "plate")
add("right_shin", "legs", "legs:1", -2.5, 3, -3.5, 5, 3, 6, "boot")    # thruster boot
add("right_shin", "glow", "legs:1", -1.5, 4, 2.5, 3, 1, 1, "glow")
add("right_shin", "trim", "legs:2", -2, 1, -2, 4, 1, 4, "plate")       # spring coils
add("right_shin", "trim", "legs:2", -2, 2.5, -2, 4, 1, 4, "plate")

# mirror the right limbs to the left
for (bone, group, tag, x, y, z, w, h, d, style) in list(C):
    if bone.startswith("right_"):
        C.append((bone.replace("right_", "left_"), group, tag, -(x + w), y, z, w, h, d, style))


# ---------------------------------------------------------------- UV packing (shelf)
def net(w, h, d):
    return (2 * d + 2 * w, d + h)

placed = {}
x = y = row_h = 0
order = sorted(range(len(C)), key=lambda i: -net(*C[i][6:9])[1])
uv = [None] * len(C)
for i in order:
    bone, group, tag, cx, cy, cz, w, h, d, style = C[i]
    key = (w, h, d, style, bone.startswith("left_") and C[i][1] or None)
    nw, nh = net(w, h, d)
    if x + nw > TEX_W:
        x, y, row_h = 0, y + row_h, 0
    if y + nh > TEX_H:
        raise SystemExit("texture full")
    uv[i] = (x, y)
    x += nw
    row_h = max(row_h, nh)


# ---------------------------------------------------------------- texture: greyscale, painted per style
img = Image.new("RGBA", (TEX_W, TEX_H))
px = img.load()

def g(v, a=255):
    v = max(0, min(255, int(v)))
    return (v, v, v, a)

def face(x0, y0, w, h, kind, style, group):
    for yy in range(h):
        for xx in range(w):
            edge = xx == 0 or yy == 0 or xx == w - 1 or yy == h - 1
            if group == "glow":
                v = 255 if not edge or (w < 3 or h < 3) else 225
            elif style == "piston":
                v = 205 if (yy + (1 if kind == "top" else 0)) % 2 == 0 else 150
                if kind in ("top", "bottom"):
                    v = 175
            else:
                base = {"top": 238, "bottom": 140, "side": 200, "front": 215, "back": 185}[kind]
                v = base
                if edge and w >= 3 and h >= 3:
                    v = base - 45                           # panel outline
                if style in ("dome", "torso", "fist", "boot", "tank", "disc", "pad") and w >= 4 and h >= 4:
                    if (xx, yy) in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
                        v = base + 25                       # rivets
                if style == "torso" and kind == "front" and yy == h // 2:
                    v = base - 30                           # belt seam
                if style == "dome" and kind == "top" and (xx == w // 2):
                    v = base - 25                           # a seam over the dome
                if style == "dome" and kind in ("side", "back") and yy == 0:
                    v = base + 15
                if style == "grille" and kind == "front" and xx % 2 == 1 and 0 < yy < h:
                    v = 90                                  # vents
                if style == "vent" and yy % 2 == 1:
                    v = 90
                if style == "barrel" and kind == "bottom":
                    v = 40                                  # the bore
                if style == "tank" and kind in ("side", "front", "back") and yy in (1, h - 2):
                    v = base - 35                           # bands
                if style == "fist" and kind == "front" and xx in (1, 3) and yy >= 1:
                    v = base - 50                           # fingers
                if style == "boot" and kind in ("side", "front") and yy == h - 1:
                    v = 95                                  # sole
                if style == "foot" and yy == h - 1:
                    v = 95
                if style == "fin" and kind == "side" and xx == yy:
                    v = base + 20
            px[x0 + xx, y0 + yy] = g(v)

for i, (bone, group, tag, cx, cy, cz, w, h, d, style) in enumerate(C):
    u, v = uv[i]
    # Minecraft's cube net: top at (u+d, v), bottom at (u+d+w, v), then east, north(front), west, south(back)
    face(u + d, v, w, d, "top", style, group)
    face(u + d + w, v, w, d, "bottom", style, group)
    face(u, v + d, d, h, "side", style, group)
    face(u + d, v + d, w, h, "front", style, group)
    face(u + d + w, v + d, d, h, "side", style, group)
    face(u + 2 * d + w, v + d, w, h, "back", style, group)
img.save(OUT_TEX)


# ---------------------------------------------------------------- Java
def f(n):
    s = repr(float(n))
    return s + "f"

leaves = {}  # (bone, group, tag) -> [cuboid index]
for i, c in enumerate(C):
    leaves.setdefault((c[0], c[1], c[2]), []).append(i)

lines = []
lines.append("package dev.chaossuper.client;")
lines.append("")
lines.append("import net.minecraft.client.model.ModelData;")
lines.append("import net.minecraft.client.model.ModelPartBuilder;")
lines.append("import net.minecraft.client.model.ModelPartData;")
lines.append("import net.minecraft.client.model.ModelTransform;")
lines.append("import net.minecraft.client.model.TexturedModelData;")
lines.append("")
lines.append("/** GENERATED by tools/gen_robot.py: the Comet robot's bones and part pieces. Don't edit by hand. */")
lines.append("final class RobotModelData {")
lines.append("    private RobotModelData() {}")
lines.append("")
lines.append("    /** Each piece: child name, bone path, group index, and the part slot/values it needs (slot -1 = always). */")
lines.append("    record Leaf(String name, String[] path, int group, int slot, int[] values) {}")
lines.append("")
bone_path = {}
def path(b):
    p = []
    while b:
        p.insert(0, b)
        b = BONES[b][0]
    return p
SLOT = {"head": 0, "arms": 1, "legs": 2, "back": 3, "core": 4}
leaf_names = []
lines.append("    static final Leaf[] LEAVES = {")
for k, (bone, group, tag) in enumerate(leaves):
    name = f"p{k}"
    slot, vals = -1, []
    if tag:
        s, v = tag.split(":")
        slot, vals = SLOT[s], [int(x) for x in v.split(",")]
    pth = ", ".join(f'"{b}"' for b in path(bone))
    vv = ", ".join(str(x) for x in vals)
    lines.append(f'        new Leaf("{name}", new String[]{{{pth}}}, {GROUPS.index(group)}, {slot}, new int[]{{{vv}}}),')
    leaf_names.append((name, bone, group, tag))
lines.append("    };")
lines.append("")
lines.append("    static TexturedModelData create() {")
lines.append("        ModelData md = new ModelData();")
lines.append("        ModelPartData root = md.getRoot();")
created = {}
def mk(b):
    if b in created:
        return
    parent, x, y, z = BONES[b]
    if parent:
        mk(parent)
    pv = created[parent] if parent else "root"
    var = "b_" + b
    lines.append(f'        ModelPartData {var} = {pv}.addChild("{b}", ModelPartBuilder.create(), ModelTransform.pivot({f(x)}, {f(y)}, {f(z)}));')
    created[b] = var
for b in BONES:
    mk(b)
for k, (key, idx) in enumerate(leaves.items()):
    bone = key[0]
    parts = []
    for i in idx:
        _, _, _, cx, cy, cz, w, h, d, _ = C[i]
        u, v = uv[i]
        parts.append(f".uv({u}, {v}).cuboid({f(cx)}, {f(cy)}, {f(cz)}, {w}, {h}, {d})")
    lines.append(f'        {created[bone]}.addChild("p{k}", ModelPartBuilder.create(){"".join(parts)}, ModelTransform.NONE);')
lines.append(f"        return TexturedModelData.of(md, {TEX_W}, {TEX_H});")
lines.append("    }")
lines.append("}")
open(OUT_JAVA, "w").write("\n".join(lines) + "\n")
print(f"robot: {len(C)} cuboids in {len(leaves)} pieces")
