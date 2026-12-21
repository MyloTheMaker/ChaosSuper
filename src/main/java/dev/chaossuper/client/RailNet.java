package dev.chaossuper.client;

import dev.chaossuper.level.RailPost;
import dev.chaossuper.level.Spline;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The client's copy of the loaded rail network: posts, and the spline segments between linked pairs. */
public final class RailNet {
    private RailNet() {}

    private static final Map<BlockPos, Spline.Node> NODES = new HashMap<>();
    private static final Map<Long, Spline.Segment> SEGS = new HashMap<>();
    private static final Map<BlockPos, List<Spline.Segment>> AT = new HashMap<>();
    private static boolean dirty;

    public static void init() {
        RailPost.Hooks.onUpdate = e -> { NODES.put(e.getPos().toImmutable(), e.node()); dirty = true; };
        RailPost.Hooks.onRemove = e -> { if (NODES.remove(e.getPos()) != null) dirty = true; };
    }

    public static void clear() {
        NODES.clear();
        SEGS.clear();
        AT.clear();
    }

    private static void rebuild() {
        if (!dirty) return;
        dirty = false;
        SEGS.clear();
        AT.clear();
        for (Spline.Node n : NODES.values()) {
            for (BlockPos l : n.links()) {
                if (l.asLong() < n.pos().asLong() || !NODES.containsKey(l)) continue;
                Spline.Segment s = new Spline.Segment(n.pos(), l, NODES);
                SEGS.put(Spline.key(n.pos(), l), s);
                AT.computeIfAbsent(n.pos(), k -> new ArrayList<>()).add(s);
                AT.computeIfAbsent(l, k -> new ArrayList<>()).add(s);
            }
        }
    }

    public static Iterable<Spline.Segment> all() {
        rebuild();
        return SEGS.values();
    }

    public static Spline.Segment get(BlockPos a, BlockPos b) {
        rebuild();
        return SEGS.get(Spline.key(a, b));
    }

    public static List<Spline.Segment> at(BlockPos node) {
        rebuild();
        return AT.getOrDefault(node, List.of());
    }

    public static List<Spline.Segment> near(Vec3d p, double r) {
        rebuild();
        List<Spline.Segment> out = new ArrayList<>();
        for (Spline.Segment s : SEGS.values()) if (s.near(p, r)) out.add(s);
        return out;
    }

    /** Segments starting at this post (it's the lower end), for its renderer. */
    public static List<Spline.Segment> owned(BlockPos post) {
        rebuild();
        List<Spline.Segment> out = new ArrayList<>();
        for (Spline.Segment s : AT.getOrDefault(post, List.of())) if (s.a.equals(post)) out.add(s);
        return out;
    }
}
