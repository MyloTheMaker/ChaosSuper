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
            faces[f"f{len(faces)}"] = {"uv": {k: [0, 0] for k in f}, "vertices": f}
        return {"name": self.name, "color": 7, "origin": self.origin, "rotation": self.rotation, "shading": "flat", "export": True,
                "visibility": True, "locked": False, "render_order": "default", "scope": 0, "allow_mirror_modeling": True,
                "vertices": self.verts, "faces": faces, "type": "mesh", "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "chaossuper/" + self.name))}


def save(name, meshes):
    els = [m.element() for m in meshes]
    model = {"meta": {"format_version": "5.0", "model_format": "free", "box_uv": False}, "name": name, "model_identifier": "",
             "visible_box": [1, 1, 0], "resolution": {"width": 16, "height": 16}, "elements": els, "groups": [],
             "outliner": [e["uuid"] for e in els], "textures": []}
    with open(DIR + name + ".bbmodel", "w") as fh:
        json.dump(model, fh)


def shard():
    """A broken-off piece: eight sides of two alternating widths, the top snapped into a V on both sides (two-fold
    symmetric, like the hand-made ones)."""
    m = Mesh("shard")
    radii = [8.0, 6.0, 7.2, 5.6] * 2
    gird = m.ring(8, 0, 0, 10, radii)
    top = m.ring(8, 0, 2.4, 10, [r * 0.62 for r in radii], dy=lambda x, z: 0.3 * abs(x) - 0.8)
    m.band(gird, top, quads=True)
    m.fan(top, m.v(0, 1.2, 0))
    m.fan(gird[::-1], m.v(0, -8.5, 0))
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
    """A faceted orb: three eight-sided bands closing to points top and bottom (kept low-poly)."""
    m = Mesh("orb")
    rings = [m.ring(8, r, y, 22.5) for r, y in ((5.2, -4.2), (8, 0), (5.2, 4.2))]
    for a, b in zip(rings, rings[1:]):
        m.band(a, b, quads=True)
    m.fan(rings[-1], m.v(0, 6.8, 0))
    m.fan(rings[0][::-1], m.v(0, -6.8, 0))
    return [m]


def flame():
    """A wisp of energy: a round base drawing up into a flame tip, its bands twisting as they rise (eight-fold
    symmetric, low-poly)."""
    m = Mesh("flame")
    spec = ((5, -4.5), (7.2, -1), (4.8, 3), (2.2, 6.4))
    rings = [m.ring(8, r, y, 22.5 + 12 * k) for k, (r, y) in enumerate(spec)]
    for a, b in zip(rings, rings[1:]):
        m.band(a, b, quads=True)
    m.fan(rings[-1], m.v(0, 10.5, 0))
    m.fan(rings[0][::-1], m.v(0, -7, 0))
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
