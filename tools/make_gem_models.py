"""Generates gem meshes in the style of the hand-made ones (FancyEmerald, TwistedEmerald...): low-poly, flat-shaded,
Blockbench units (girdle about 8 out), pointing down. Each is saved as a real .bbmodel in tools/gem_models/, so it can
be opened and tweaked in Blockbench, then picked up by gen_gem_shapes.py like any hand-made one."""
import json
import math
import random
import uuid

DIR = "tools/gem_models/"


class Mesh:
    def __init__(self, name, origin=(0, 0, 0), rotation=(0, 0, 0)):
        self.name, self.origin, self.rotation = name, list(origin), list(rotation)
        self.verts, self.faces = {}, []

    def v(self, x, y, z):
        k = f"v{len(self.verts)}"
        self.verts[k] = [round(x, 5), round(y, 5), round(z, 5)]
        return k

    def tri(self, a, b, c):
        self.faces.append([a, b, c])

    def quad(self, a, b, c, d):
        self.faces.append([a, b, c, d])

    def ring(self, n, r, y, offset=0.0, radii=None, dy=None, shift=(0, 0)):
        out = []
        for i in range(n):
            a = math.radians(offset + 360 * i / n)
            rr = radii[i] if radii else r
            yy = y + (dy(math.sin(a) * rr, math.cos(a) * rr) if dy else 0)
            out.append(self.v(shift[0] + math.sin(a) * rr, yy, shift[1] + math.cos(a) * rr))
        return out

    def band(self, lo, hi, quads=False):
        n = len(lo)
        for i in range(n):
            j = (i + 1) % n
            if quads:
                self.quad(lo[i], lo[j], hi[j], hi[i])
            else:
                self.tri(lo[i], lo[j], hi[j])
                self.tri(lo[i], hi[j], hi[i])

    def fan(self, ring, tip):
        n = len(ring)
        for i in range(n):
            self.tri(ring[i], ring[(i + 1) % n], tip)

    def element(self):
        faces = {}
        for f in self.faces:
            faces[uuid.uuid4().hex[:8]] = {"uv": {k: [0, 0] for k in f}, "vertices": f}
        return {"name": self.name, "color": 7, "origin": self.origin, "rotation": self.rotation, "shading": "flat", "export": True,
                "visibility": True, "locked": False, "render_order": "default", "scope": 0, "allow_mirror_modeling": True,
                "vertices": self.verts, "faces": faces, "type": "mesh", "uuid": str(uuid.uuid4())}


def save(name, meshes):
    els = [m.element() for m in meshes]
    model = {"meta": {"format_version": "5.0", "model_format": "free", "box_uv": False}, "name": name, "model_identifier": "",
             "visible_box": [1, 1, 0], "resolution": {"width": 16, "height": 16}, "elements": els, "groups": [],
             "outliner": [e["uuid"] for e in els], "textures": []}
    with open(DIR + name + ".bbmodel", "w") as fh:
        json.dump(model, fh)


def shard():
    """A broken-off piece: eight uneven sides, the top snapped off at a slant, the point off-centre."""
    rnd = random.Random(7)
    m = Mesh("shard")
    radii = [rnd.uniform(5.5, 8.2) for _ in range(8)]
    gird = m.ring(8, 0, 0, 10, radii)
    top = m.ring(8, 0, 2.5, 10, [r * 0.62 for r in radii], dy=lambda x, z: 0.32 * x)
    m.band(gird, top)
    c = m.v(0, 2.5, 0)
    m.fan(top, c)
    m.fan(gird[::-1], m.v(1.5, -8.5, 0.8))
    return [m]


def prism():
    """A long six-sided prism crystal, pointed at both ends."""
    m = Mesh("prism")
    lo = m.ring(6, 4.6, -4.5, 30)
    hi = m.ring(6, 4.6, 4.5, 30)
    m.band(lo, hi, quads=True)
    m.fan(hi, m.v(0, 10, 0))
    m.fan(lo[::-1], m.v(0, -10, 0))
    return [m]


def orb():
    """A faceted orb: five staggered 12-sided bands closing to points top and bottom."""
    m = Mesh("orb")
    rings = [m.ring(12, r, y, 15 * k) for k, (r, y) in enumerate(((3.8, -5.5), (6.6, -3), (8, 0), (6.6, 3), (3.8, 5.5)))]
    for a, b in zip(rings, rings[1:]):
        m.band(a, b)
    m.fan(rings[-1], m.v(0, 6.6, 0))
    m.fan(rings[0][::-1], m.v(0, -6.6, 0))
    return [m]


def flame():
    """A wisp of energy: a round base drawing up into a flame-like tip that curls to one side."""
    m = Mesh("flame")
    spec = ((3.5, -6.5, 0), (6.4, -4, 0), (7.4, -1, 0.3), (6.2, 2, 0.9), (4.2, 4.8, 1.7), (2.2, 7.2, 2.6))
    rings = [m.ring(12, r, y, 15 * (k % 2), shift=(sx, 0)) for k, (r, y, sx) in enumerate(spec)]
    for a, b in zip(rings, rings[1:]):
        m.band(a, b)
    m.fan(rings[-1], m.v(4.2, 10, 0))
    m.fan(rings[0][::-1], m.v(0, -7.4, 0))
    return [m]


def cluster():
    """A crystal cluster: one tall hex crystal with two smaller ones leaning out of its base."""
    out = []
    for name, origin, rot, r, h, tip in (("main", (0, -6, 0), (0, 0, 0), 3.4, 10, 5),
                                       ("left", (-2.5, -6, 1), (18, 0, 28), 2.3, 6, 3.5),
                                       ("right", (2.4, -6, -1.4), (-22, 0, -24), 2.0, 5, 3)):
        m = Mesh(name, origin, rot)
        lo = m.ring(6, r, 0, 30)
        hi = m.ring(6, r, h, 30)
        m.band(lo, hi, quads=True)
        m.fan(hi, m.v(0, h + tip, 0))
        m.fan(lo[::-1], m.v(0, -1.2, 0))
        out.append(m)
    return out


if __name__ == "__main__":
    for name, fn in (("shard", shard), ("prism", prism), ("orb", orb), ("flame", flame), ("cluster", cluster)):
        save(name, fn())
    print("gem models written")
