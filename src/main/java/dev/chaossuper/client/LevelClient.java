package dev.chaossuper.client;

import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.level.Levels;
import dev.chaossuper.level.Track;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * The client side of levels and tracks: 2D mode (locked to a plane, a side-on camera, left and right to run), the
 * level list for the Level Select screen, and quick-steps on running tracks.
 */
public final class LevelClient {
    private LevelClient() {}

    private static int axis, dirX, dirZ;
    private static double coord;
    private static Perspective before;
    private static float faceYaw;
    static NbtCompound list = new NbtCompound();

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Levels.PlanePayload.ID, (p, ctx) -> setPlane(p.axis(), p.coord(), p.dirX(), p.dirZ()));
        ClientPlayNetworking.registerGlobalReceiver(Levels.ListPayload.ID, (p, ctx) -> {
            list = p.data();
            if (MinecraftClient.getInstance().currentScreen instanceof LevelSelectScreen s) s.refresh();
        });
        ClientTickEvents.END_CLIENT_TICK.register(LevelClient::tick);
    }

    public static boolean active() {
        return axis != 0;
    }

    private static void setPlane(int a, double c, int dx, int dz) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (a != 0 && axis == 0) {
            before = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else if (a == 0 && axis != 0 && before != null) {
            mc.options.setPerspective(before);
            before = null;
        }
        axis = a;
        coord = c;
        dirX = dx;
        dirZ = dz;
        faceYaw = yawOf(dx, dz);
    }

    private static float yawOf(double x, double z) {
        return (float) Math.toDegrees(Math.atan2(-x, z));
    }

    /** In 2D: left and right run along the level; the body turns to face the way you're running. */
    public static void capture(Input in) {
        if (axis == 0) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        boolean l = in.pressingLeft, r = in.pressingRight;
        if (r != l) faceYaw = r ? yawOf(dirX, dirZ) : yawOf(-dirX, -dirZ);
        in.pressingLeft = in.pressingRight = false;
        in.pressingForward = r != l;
        in.pressingBack = false;
        in.movementForward = r != l ? 1 : 0;
        in.movementSideways = 0;
        mc.player.setYaw(faceYaw);
        mc.player.setHeadYaw(faceYaw);
        mc.player.setBodyYaw(faceYaw);
        mc.player.setPitch(0);
    }

    /** True while the mouse shouldn't turn you (2D mode). */
    public static boolean lockLook(Entity e) {
        return axis != 0 && e == MinecraftClient.getInstance().player;
    }

    /** The side-on 2D camera: {yaw, pitch, x, y, z}, or null when not in 2D. */
    public static double[] camera(Entity e, float delta) {
        if (axis == 0 || e != MinecraftClient.getInstance().player) return null;
        double fx = dirZ, fz = -dirX; // the way into the level (away from the camera)
        Vec3d at = e.getLerpedPos(delta);
        return new double[]{yawOf(fx, fz), 8, at.x - fx * 11, at.y + 2.2, at.z - fz * 11};
    }

    private static final int[] lastTap = {-100, -100};
    private static final boolean[] was = new boolean[2];

    private static void tick(MinecraftClient mc) {
        var p = mc.player;
        if (p == null) {
            if (axis != 0) setPlane(0, 0, 0, 0);
            return;
        }
        if (axis != 0) {
            Vec3d v = p.getVelocity();
            if (axis == 1) {
                p.setVelocity(v.x, v.y, 0);
                if (Math.abs(p.getZ() - coord) > 0.001) p.setPosition(p.getX(), p.getY(), MathHelper.lerp(0.5, p.getZ(), coord));
            } else {
                p.setVelocity(0, v.y, v.z);
                if (Math.abs(p.getX() - coord) > 0.001) p.setPosition(MathHelper.lerp(0.5, p.getX(), coord), p.getY(), p.getZ());
            }
            return;
        }
        // quick-step: double-tap left or right while running on a track
        var below = p.getWorld().getBlockState(BlockPos.ofFloored(p.getX(), p.getY() - 0.2, p.getZ()));
        boolean onTrack = below.isOf(ModBlocks.TRACK);
        boolean[] now = {mc.options.leftKey.isPressed(), mc.options.rightKey.isPressed()};
        for (int i = 0; i < 2; i++) {
            if (now[i] && !was[i]) {
                if (onTrack && p.age - lastTap[i] <= 7) {
                    Direction d = below.get(Track.TrackBlock.FACING), side = i == 1 ? d.rotateYClockwise() : d.rotateYCounterclockwise();
                    p.addVelocity(side.getOffsetX() * 0.95, 0.12, side.getOffsetZ() * 0.95);
                    p.playSound(net.minecraft.sound.SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6f, 1.6f);
                    lastTap[i] = -100;
                } else lastTap[i] = p.age;
            }
            was[i] = now[i];
        }
    }
}
