package dev.chaossuper.client;

import dev.chaossuper.personality.Personality;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Sonic-style movement for the local player. Movement is the client's job in Minecraft, so this runs at the start of
 * each client tick and steers the player's velocity:
 * <ul>
 *   <li>Super flight: you fly where you look, building up to cruising speed and gliding to a stop; hold sprint to boost.</li>
 *   <li>Running (Super, or a weaker version for Speedy): speed builds up the longer you run, carries through jumps,
 *   and runs across water when fast enough.</li>
 *   <li>Clever: Tails flight. Jump again in midair and hold it to fly up for a few seconds, then glide down.</li>
 *   <li>Tough: Knuckles' glide. Jump again in midair and hold it to glide.</li>
 * </ul>
 * The server's limits (ClientState.move) cap everything; each player can scale them down or turn it off in the menu.
 */
public final class SuperMovement {
    private SuperMovement() {}

    private static Vec3d flyVel = Vec3d.ZERO;
    private static double runSpeed;
    private static int lockTicks;
    private static int stamina;
    private static boolean jumpWasDown, airJump;
    public static final int TAILS_STAMINA = 60;
    /** Client-side "how fast am I going" for the HUD. */
    public static double speed;
    public static boolean boosting;

    public static void reset() {
        mom = Vec3d.ZERO;
        carrying = false;
        flyVel = Vec3d.ZERO;
        runSpeed = 0;
        lockTicks = 0;
        boosting = false;
    }

    /** Hand control to the server for a moment (homing attack, warp). */
    public static void lock(int ticks) {
        lockTicks = Math.max(lockTicks, ticks);
    }

    public static boolean locked() {
        return lockTicks > 0;
    }

    public static int stamina() {
        return stamina;
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        if (wallSprint(p, p.input)) {
            carrying = false;
            speed = p.getVelocity().length();
            return;
        }
        boolean walled = wallMoves(p, p.input);
        skydiveNow = !walled && skydive(p, p.input);
        updateSkid();
        speed = p.getVelocity().length();
        if (skydiveNow || walled) {
            carrying = false;
            return;
        }
        if (p.hasVehicle() || p.isSpectator()) {
            reset();
            return;
        }
        if (lockTicks > 0) {
            lockTicks--;
            flyVel = p.getVelocity();
            runSpeed = 0;
            return;
        }
        ClientState.FormInfo f = ClientState.local();
        if (f != null && f.active() && f.has(dev.chaossuper.power.SuperForms.PARADOX)) {
            // Paradox walks: no Super running or flight boosts, it's the world that slows down
            reset();
            return;
        }
        Input in = p.input;
        boolean jumpPressed = in.jumping && !jumpWasDown;
        jumpWasDown = in.jumping;
        if ((f == null || !f.active()) && p.getAbilities().flying && MachineClient.engined(p.getUuid()) && ClientConfig.v.dynamicFlight) {
            // an engine-powered machine: Super-style flight, just slower
            boosting = mc.options.sprintKey.isPressed() && in.movementForward > 0;
            double max = boosting ? 0.75 : 0.45;
            Vec3d look = p.getRotationVec(1f), left = left(p);
            Vec3d target = look.multiply(in.movementForward * max).add(left.multiply(in.movementSideways * max * 0.7));
            if (in.jumping) target = target.add(0, max * 0.5, 0);
            if (in.sneaking) target = target.add(0, -max * 0.5, 0);
            boolean steering = in.movementForward != 0 || in.movementSideways != 0 || in.jumping || in.sneaking;
            flyVel = flyVel.add(target.subtract(flyVel).multiply(steering ? 0.09 : 0.06));
            if (p.horizontalCollision) flyVel = new Vec3d(flyVel.x * 0.4, flyVel.y, flyVel.z * 0.4);
            if (flyVel.lengthSquared() < 1e-5) flyVel = Vec3d.ZERO;
            p.setVelocity(flyVel);
            return;
        }
        if ((f == null || !f.active()) && p.getAbilities().flying && dev.chaossuper.exo.ExoSuit.suited(p) && ClientConfig.v.dynamicFlight) {
            // an Exo Suit: Super flight, at the mark's speed (sprint for full thrust)
            float cap = dev.chaossuper.exo.ExoSuit.MARKS[dev.chaossuper.exo.ExoSuit.markOf(p)].cap();
            boosting = mc.options.sprintKey.isPressed() && in.movementForward > 0;
            double max = boosting ? cap * 0.6 : cap * 0.3;
            Vec3d look = p.getRotationVec(1f), left = left(p);
            Vec3d target = look.multiply(in.movementForward * max).add(left.multiply(in.movementSideways * max * 0.7));
            if (in.jumping) target = target.add(0, max * 0.55, 0);
            if (in.sneaking) target = target.add(0, -max * 0.55, 0);
            boolean steering = in.movementForward != 0 || in.movementSideways != 0 || in.jumping || in.sneaking;
            double a = steering ? MathHelper.clamp(ClientConfig.v.flightResponsiveness, 0.04f, 0.4f) : 0.07;
            if (boosting) a *= 0.8;
            flyVel = flyVel.add(target.subtract(flyVel).multiply(a));
            if (p.horizontalCollision) flyVel = new Vec3d(flyVel.x * 0.4, flyVel.y, flyVel.z * 0.4);
            if (p.verticalCollision) flyVel = new Vec3d(flyVel.x, flyVel.y * 0.3, flyVel.z);
            if (flyVel.lengthSquared() < 1e-5) flyVel = Vec3d.ZERO;
            p.setVelocity(flyVel);
            return;
        }
        if (f == null || !f.active()) {
            boosting = false;
            personality(mc, p, in, jumpPressed);
            return;
        }
        var ms = ClientState.move;
        if (!ms.dynamicAllowed()) return;
        ClientConfig.Values cfg = ClientConfig.v;
        double k = (0.45 + 0.55 * Math.min(f.power(), 2.0f)) * MathHelper.clamp(cfg.speedScale, 0.2f, 1.0f);
        float fwd = in.movementForward, side = in.movementSideways;
        boosting = mc.options.sprintKey.isPressed() && fwd > 0;
        Vec3d left = left(p);

        if (p.getAbilities().flying) {
            runSpeed = 0;
            if (!cfg.dynamicFlight) { flyVel = p.getVelocity(); return; }
            double max = Math.min(ms.cap(), (boosting ? ms.boostSpeed() : ms.flightSpeed()) * k);
            Vec3d look = p.getRotationVec(1f);
            Vec3d target = look.multiply(fwd * max).add(left.multiply(side * max * 0.7));
            if (in.jumping) target = target.add(0, max * 0.55, 0);
            if (in.sneaking) target = target.add(0, -max * 0.55, 0);
            boolean steering = fwd != 0 || side != 0 || in.jumping || in.sneaking;
            double a = steering ? MathHelper.clamp(cfg.flightResponsiveness, 0.04f, 0.4f) : 0.07;
            if (boosting) a *= 0.8;
            flyVel = flyVel.add(target.subtract(flyVel).multiply(a));
            if (p.horizontalCollision) flyVel = new Vec3d(flyVel.x * 0.4, flyVel.y, flyVel.z * 0.4);
            if (p.verticalCollision) flyVel = new Vec3d(flyVel.x, flyVel.y * 0.3, flyVel.z);
            if (flyVel.length() > ms.cap()) flyVel = flyVel.normalize().multiply(ms.cap());
            if (flyVel.lengthSquared() < 1e-5) flyVel = Vec3d.ZERO;
            p.setVelocity(flyVel);
            return;
        }
        flyVel = p.getVelocity();
        if (cfg.dynamicRunning) run(mc, p, in, k);
    }

    private static Vec3d left(ClientPlayerEntity p) {
        float yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(MathHelper.cos(yaw), 0, MathHelper.sin(yaw));
    }

    private static Vec3d forward(ClientPlayerEntity p) {
        float yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
    }

    /** The horizontal momentum the run is carrying (blocks per tick), kept apart from vanilla's ground friction. */
    private static Vec3d mom = Vec3d.ZERO;
    private static boolean carrying;
    private static int skidFx, lastRunAge = -10, coastTicks;

    /** Speed above which you can't stop dead or turn on the spot: you skid. */
    private static final double SKID_SPEED = 0.45;

    /**
     * Sonic running at strength k (1 = full Super), with momentum: speed builds up, carries through jumps and
     * slopes, and doesn't vanish when you let go. Let go and you slide to a stop (sneak to brake harder); the faster
     * you go, the wider you have to turn; reverse hard at speed and you plant your feet and skid before turning round.
     */
    private static void run(MinecraftClient mc, ClientPlayerEntity p, Input in, double k) {
        var ms = ClientState.move;
        ClientConfig.Values cfg = ClientConfig.v;
        double max = Math.min(ms.cap(), ms.runSpeed() * k * (mc.options.sprintKey.isPressed() ? 1.0 : 0.7));
        // you skid above half your run's top speed (so Speedy skids too, just from lower speeds)
        double skidAt = Math.max(0.3, Math.min(SKID_SPEED, 0.5 * ms.runSpeed() * k));
        boolean running = momentum(p, in, max, ms.runAccel() * k, skidAt, k, 0.6);
        if (ms.waterRun() && cfg.waterRunning && runSpeed >= ms.waterRunMin() * k && running) {
            BlockPos below = BlockPos.ofFloored(p.getX(), p.getY() - 0.1, p.getZ());
            boolean waterBelow = p.getWorld().getFluidState(below).isIn(FluidTags.WATER);
            if (p.isTouchingWater()) {
                p.setVelocity(p.getVelocity().x, Math.max(p.getVelocity().y, 0.25), p.getVelocity().z);
            } else if (waterBelow && p.getVelocity().y <= 0) {
                p.setVelocity(p.getVelocity().x, 0, p.getVelocity().z);
                p.setOnGround(true);
                p.fallDistance = 0;
                if (p.age % 2 == 0) p.getWorld().addParticle(ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 0, 0.1, 0);
            }
        }
    }

    /**
     * Ordinary running with momentum (everyone, outside Super and Speedy): the same feel at your normal speed. Your
     * top speed is what vanilla would give you (sprinting, Speed and Slowness all count), so only the handling
     * changes: you slide to a stop from a sprint and turn a bit wider. Off in water, on ladders, while flying, riding,
     * crawling or using an item.
     */
    private static void baseRun(ClientPlayerEntity p, Input in) {
        if (p.isTouchingWater() || p.isInLava() || p.isClimbing() || p.isUsingItem() || p.isCrawling() || p.isSwimming()
            || p.getAbilities().flying || p.isFallFlying() || p.hasVehicle() || p.isSneaking()) {
            carrying = false;
            mom = Vec3d.ZERO;
            return;
        }
        double attr = p.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
        double max = attr * 2.15;
        double skidAt = Math.max(0.24, 0.75 * max);
        momentum(p, in, max, 0.03, skidAt, 0, 1.0);
    }

    /** The momentum itself, shared by every kind of running. Returns whether you're pushing forward. */
    private static boolean momentum(ClientPlayerEntity p, Input in, double max, double accel, double skidAt, double k, double sideWeight) {
        float fwd = in.movementForward, side = in.movementSideways;
        Vec3d v = p.getVelocity();
        Vec3d real = new Vec3d(v.x, 0, v.z);
        boolean ground = p.isOnGround();
        double fr = ground ? slipperiness(p) * 0.91 : 0.91;
        // only carry momentum from one tick of running to the next (not across flight, dashes or leaving Super)
        if (p.age != lastRunAge + 1) carrying = false;
        lastRunAge = p.age;
        if (!carrying) {
            mom = real;
        } else if (real.length() > mom.length() * fr + 0.15) {
            // something pushed you faster (a spring, a dash panel, a hit): ride it
            mom = real.multiply(1 / fr);
        }
        if (p.horizontalCollision) mom = mom.multiply(0.35);
        if (p.isTouchingWater() && !ClientState.move.waterRun()) mom = mom.multiply(0.8);
        // soul sand, honey and the like slow you as usual
        double slow = speedFactor(p);
        if (slow < 1) {
            max *= slow;
            if (mom.length() > max) mom = mom.multiply(Math.max(slow, max / mom.length()));
        }

        boolean running = fwd > 0.1 && !in.sneaking;
        double sp = mom.length();
        boolean skidding = false;
        // slopes: downhill lets you go faster than your top speed, uphill holds you back
        double slope = ground && sp > 0.15 ? slope(p, mom.normalize()) : 0;
        if (slope < 0) max *= 1 + 0.6 * Math.min(1, -slope);
        else if (slope > 0) max *= 1 - 0.4 * Math.min(1, slope);

        if (running || !ground) coastTicks = 0;
        if (running) {
            Vec3d dir = forward(p).multiply(fwd).add(left(p).multiply(side * sideWeight));
            dir = dir.lengthSquared() > 1e-4 ? dir.normalize() : forward(p);
            if (sp < 0.22) {
                // getting going: straight to where you're heading
                mom = dir.multiply(Math.min(max, Math.max(sp, real.length()) + accel));
            } else {
                double ang = Math.toDegrees(Math.acos(MathHelper.clamp(mom.normalize().dotProduct(dir), -1, 1)));
                double top = Math.max(0.5, max);
                // grip: sharp at low speed, wide at top speed (and much less in the air)
                double grip = MathHelper.lerp(MathHelper.clamp(sp / top, 0, 1), 28.0, 6.0) * (ground ? 1 : 0.35);
                if (ground && sp > skidAt && ang > 110) {
                    // reversing at speed: dig in and skid, then turn round once you've slowed
                    double ns = Math.max(0, sp - 0.05 - 0.06 * k);
                    mom = ns < skidAt * 0.6 ? dir.multiply(ns) : mom.normalize().multiply(ns);
                    skidding = true;
                } else {
                    double turn = Math.min(ang, grip);
                    Vec3d h = rotateToward(mom.normalize(), dir, Math.toRadians(turn));
                    double ns = ground ? Math.min(max, sp + accel) : sp;
                    // cornering much harder than you can grip bleeds a little speed (no skid: turning never skids)
                    if (ground && ang > Math.max(45, grip * 3) && sp > skidAt) ns = Math.max(0.22, ns - 0.02 * (ang / 90.0));
                    if (ns > max) ns = Math.max(max, ns - 0.04); // over the cap (after a boost): ease back down
                    mom = h.multiply(ns);
                }
            }
        } else if (ground) {
            // let go: you don't stop dead, you slide (sneak brakes harder); speed over your top (after a boost) bleeds off fast
            double decel = in.sneaking ? 0.08 : 0.022 + 0.023 * k;
            if (sp > max) decel = Math.max(decel, 0.09);
            double ns = Math.max(0, sp - decel);
            mom = sp > 1e-4 ? mom.multiply(ns / sp) : Vec3d.ZERO;
            // only the first moments of a let-go read as a skid, not the whole coast
            skidding = sp > skidAt && sp <= max * 1.05 && coastTicks++ < 12;
        } else {
            mom = mom.multiply(0.99); // in the air your momentum carries
        }

        // gravity along the slope: speeds you up going down (even coasting), drags you going up
        if (slope != 0 && mom.lengthSquared() > 1e-4) {
            double g = MathHelper.clamp(-slope * 0.05, -0.05, 0.05);
            mom = mom.multiply(Math.max(0, mom.length() + g) / mom.length());
        }
        runSpeed = mom.length();
        carrying = running || runSpeed > 0.12;
        if (carrying) p.setVelocity(mom.x, v.y, mom.z);
        else mom = Vec3d.ZERO;
        if (skidding && ground) {
            skidThisTick = true;
            skidEffects(p);
        }
        return running;
    }

    // ------------------------------------------------------------------ skidding, as others see it

    private static boolean skidThisTick, skydiveNow;
    private static int shownFlags;

    public static boolean skydiving() {
        return skydiveNow;
    }

    // ------------------------------------------------------------------ wall running and wall jumping (outside Super)

    private static int wallSide, wallTicks, wallCooldown, wallJumpPulse;
    private static boolean jumpWas;
    /** The wall you last jumped off: you can't jump off (or run on) the same wall again until you land. */
    private static Vec3d lastWall;

    public static int wallSide() {
        return wallSide;
    }

    /** The wall within reach in a horizontal direction (its outward normal), or null. */
    private static Vec3d wallNormal(ClientPlayerEntity p, Vec3d dir, double reach) {
        Vec3d from = p.getPos().add(0, 0.9, 0);
        var hit = p.getWorld().raycast(new net.minecraft.world.RaycastContext(from, from.add(dir.multiply(reach)),
            net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, p));
        if (hit.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) return null;
        var n = hit.getSide().getVector();
        return n.getY() != 0 ? null : new Vec3d(n.getX(), 0, n.getZ());
    }

    /**
     * Wall running: sprint-jump alongside a wall (holding forward) and you run along it for up to two seconds, sinking
     * slowly. Wall jumping: press jump in mid-air next to a wall and you kick off it, up and away (chain them up a
     * shaft). Not in Super, flying, swimming or riding. Returns whether a wall run is in control this tick.
     */
    private static double climbSpeed;
    private static boolean climbJumpWas, looped;
    private static int climbTicks;
    /** The loop's plane: the heading you came in with (horizontal), and the surface normal you're running on. */
    private static Vec3d loopH, loopN;
    /** For the pose: how far round the loop you are (radians, 0 = upright), NaN when not on a wall or loop. */
    public static float loopAngle = Float.NaN;

    private static final Vec3d UP = new Vec3d(0, 1, 0);

    /** Direction of travel along the surface: the normal turned a quarter in the loop's plane. */
    private static Vec3d tangent(Vec3d n) {
        double s = n.dotProduct(loopH), y = n.y;
        return loopH.multiply(y).add(UP.multiply(-s)).normalize();
    }

    private static net.minecraft.util.hit.BlockHitResult cast(ClientPlayerEntity p, Vec3d from, Vec3d dir, double len) {
        var hit = p.getWorld().raycast(new net.minecraft.world.RaycastContext(from, from.add(dir.multiply(len)),
            net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, p));
        return hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK ? hit : null;
    }

    /** Keeps a vector in the loop's plane. */
    private static Vec3d inPlane(Vec3d v) {
        Vec3d side = loopH.crossProduct(UP);
        Vec3d out = v.subtract(side.multiply(v.dotProduct(side)));
        return out.lengthSquared() < 1e-6 ? v : out.normalize();
    }

    /**
     * Running up walls, and all the way round loops: hit a wall head-on fast enough while sprinting and you run up it,
     * following the surface wherever it curves (up the wall, along the ceiling upside down, down the far side) as long
     * as you keep your speed. Built loops, curves and stair-stepped walls all work: the surface is felt out with two
     * rays each tick. Over the top of a plain wall you vault onto the ledge; jump to kick off; too slow and you drop.
     */
    private static boolean wallSprint(ClientPlayerEntity p, Input in) {
        boolean jumpPressed = in.jumping && !climbJumpWas;
        climbJumpWas = in.jumping;
        if (!ClientConfig.v.wallMoves || p.getAbilities().flying || p.isFallFlying() || p.isTouchingWater() || p.hasVehicle() || p.isSpectator()) {
            return stopLoop();
        }
        Vec3d v = p.getVelocity();
        double horiz = Math.sqrt(v.x * v.x + v.z * v.z);
        var f = ClientState.form(p.getId());
        boolean superForm = f != null && f.active();
        if (climbSpeed <= 0) {
            if (in.movementForward <= 0.5) return false;
            Vec3d fwd = forward(p);
            Vec3d n = wallNormal(p, fwd, 0.6);
            boolean fast = horiz > 0.3 || speed > 0.34 || runSpeed > 0.34;
            if (n == null || !p.isSprinting() && runSpeed < 0.34 || !fast || n.dotProduct(fwd) > -0.75) return false;
            loopH = new Vec3d(fwd.x, 0, fwd.z).normalize();
            loopN = inPlane(n);
            climbSpeed = Math.min(2.4, Math.max(0.6, Math.max(horiz, runSpeed) * 1.1));
            climbTicks = 0;
            looped = false;
            p.getWorld().playSound(p, p.getX(), p.getY(), p.getZ(), net.minecraft.sound.SoundEvents.ENTITY_BREEZE_JUMP,
                net.minecraft.sound.SoundCategory.PLAYERS, 0.5f, 1.4f);
        }
        Vec3d c = p.getPos().add(0, p.getHeight() * 0.5, 0);
        Vec3d t = tangent(loopN);
        if (jumpPressed) {
            p.setVelocity(t.multiply(climbSpeed * 0.6).add(loopN.multiply(0.6)));
            wallCooldown = 10;
            return stopLoopKeep();
        }
        // feel out the surface under you with two rays (behind and ahead), and the one you're about to run into
        double reach = p.getHeight() * 0.5 + 0.9;
        var a = cast(p, c.add(t.multiply(0.45)), loopN.multiply(-1), reach);
        var b = cast(p, c.subtract(t.multiply(0.45)), loopN.multiply(-1), reach);
        var front = cast(p, c, t, 0.8);
        if (a == null && b == null) {
            if (Math.abs(loopN.y) < 0.6) {
                // over the top of a wall: vault onto the ledge
                p.setVelocity(loopH.x * 0.45, 0.45, loopH.z * 0.45);
            } else if (loopN.y < 0) {
                p.setVelocity(t.multiply(climbSpeed * 0.8));      // off the end of a ceiling: fly off it
            }
            return stopLoopKeep();
        }
        Vec3d nNew = loopN;
        if (a != null && b != null) {
            Vec3d tan = inPlane(a.getPos().subtract(b.getPos()));
            Vec3d cand = loopH.multiply(-tan.y).add(UP.multiply(tan.dotProduct(loopH)));   // the tangent turned back a quarter
            if (cand.dotProduct(c.subtract(a.getPos())) < 0) cand = cand.multiply(-1);
            nNew = inPlane(cand);
        } else {
            var hit = a != null ? a : b;
            nNew = inPlane(Vec3d.of(hit.getSide().getVector()));
        }
        if (front != null) nNew = inPlane(nNew.add(Vec3d.of(front.getSide().getVector()).multiply(1.5)));   // a corner coming up: turn into it
        loopN = inPlane(loopN.multiply(0.45).add(nNew.multiply(0.55)));
        t = tangent(loopN);
        if (loopN.y < -0.5) looped = true;
        // back on the floor after going round: the loop's done, carry on running
        if (looped && loopN.y > 0.8) {
            p.setVelocity(t.multiply(climbSpeed));
            return stopLoopKeep();
        }
        climbSpeed -= 0.07 * t.y;                                    // gravity along the track
        climbSpeed *= superForm ? 0.998 : 0.99;
        if (in.movementForward > 0.5 && superForm) climbSpeed = Math.max(climbSpeed, 0.9);
        if (climbSpeed < 0.3 || ++climbTicks > 300) {
            // out of momentum: fall away from the surface
            p.setVelocity(loopN.multiply(0.25).add(0, -0.1, 0));
            wallCooldown = 12;
            return stopLoopKeep();
        }
        p.setVelocity(t.multiply(climbSpeed).subtract(loopN.multiply(0.12)));
        p.fallDistance = 0;
        loopAngle = (float) Math.atan2(loopN.dotProduct(loopH) * -1, loopN.y);
        if (climbTicks % 3 == 0) p.getWorld().addParticle(net.minecraft.particle.ParticleTypes.CLOUD,
            c.x - loopN.x * 0.9, c.y - loopN.y * 0.9, c.z - loopN.z * 0.9, 0, 0, 0);
        return true;
    }

    private static boolean stopLoop() {
        climbSpeed = 0;
        loopAngle = Float.NaN;
        return false;
    }

    private static boolean stopLoopKeep() {
        climbSpeed = 0;
        loopAngle = Float.NaN;
        return true;
    }

    private static boolean wallMoves(ClientPlayerEntity p, Input in) {
        boolean jumpPressed = in.jumping && !jumpWas;
        jumpWas = in.jumping;
        if (wallCooldown > 0) wallCooldown--;
        if (wallJumpPulse > 0) wallJumpPulse--;
        if (p.isOnGround()) lastWall = null;
        var f = ClientState.form(p.getId());
        if (!ClientConfig.v.wallMoves || p.isOnGround() || p.getAbilities().flying || p.isFallFlying() || p.isTouchingWater()
            || p.isClimbing() || p.hasVehicle() || p.isSpectator() || f != null && f.active()) {
            wallSide = 0;
            wallTicks = 0;
            return false;
        }
        Vec3d right = left(p).multiply(-1);
        Vec3d nl = wallNormal(p, left(p), 0.75), nr = wallNormal(p, right, 0.75);
        Vec3d v = p.getVelocity();
        // wall jump: only off a wall you're touching and pushing toward (or running on), on the way down (or at the
        // top of a jump), and never the same wall twice before you land, so you can bounce between two walls but
        // not climb one
        Vec3d jumpOff = wallSide < 0 ? nl : wallSide > 0 ? nr : null;
        if (jumpOff == null) {
            Vec3d input = forward(p).multiply(in.movementForward).add(left(p).multiply(in.movementSideways));
            for (Vec3d d : new Vec3d[]{forward(p), left(p), right, forward(p).multiply(-1)}) {
                Vec3d n = wallNormal(p, d, 0.5);
                if (n != null && input.dotProduct(n.multiply(-1)) > 0.3) { jumpOff = n; break; }
            }
        }
        boolean sameWall = jumpOff != null && lastWall != null && jumpOff.dotProduct(lastWall) > 0.9;
        if (jumpPressed && jumpOff != null && !sameWall && wallCooldown == 0 && (v.y < 0.2 || wallSide != 0)) {
            Vec3d along = new Vec3d(v.x, 0, v.z);
            along = along.subtract(jumpOff.multiply(along.dotProduct(jumpOff))).multiply(0.6);
            p.setVelocity(jumpOff.x * 0.55 + along.x, 0.62, jumpOff.z * 0.55 + along.z);
            p.fallDistance = 0;
            lastWall = jumpOff;
            wallSide = 0;
            wallTicks = 0;
            wallCooldown = 10;
            wallJumpPulse = 3;
            p.getWorld().playSound(p, p.getX(), p.getY(), p.getZ(), net.minecraft.sound.SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                net.minecraft.sound.SoundCategory.PLAYERS, 0.5f, 1.6f);
            return false;
        }
        // wall run: moving fast, holding forward, wall on one side
        Vec3d wall = wallSide < 0 ? nl : wallSide > 0 ? nr : null;
        double horiz = Math.sqrt(v.x * v.x + v.z * v.z);
        if (wallSide == 0 && wallCooldown == 0 && in.movementForward > 0.5 && horiz > 0.2 && v.y < 0.25) {
            if (nl != null && (lastWall == null || nl.dotProduct(lastWall) < 0.9)) { wallSide = -1; wall = nl; }
            else if (nr != null && (lastWall == null || nr.dotProduct(lastWall) < 0.9)) { wallSide = 1; wall = nr; }
            wallTicks = 0;
        }
        if (wallSide == 0) return false;
        if (wall == null || in.movementForward <= 0.1 || ++wallTicks > 40) {
            // off the end of the wall, let go, or out of steam
            wallSide = 0;
            wallTicks = 0;
            wallCooldown = 8;
            return false;
        }
        // run along the wall: keep the speed you came in with, hug it, and sink slowly as it wears on
        Vec3d along = new Vec3d(v.x, 0, v.z).subtract(wall.multiply(new Vec3d(v.x, 0, v.z).dotProduct(wall)));
        double speed = Math.max(0.3, Math.max(horiz, along.length()));
        Vec3d dir = along.lengthSquared() > 1e-4 ? along.normalize() : forward(p);
        double vy = wallTicks < 15 ? Math.max(v.y, 0.0) * 0.6 : -0.03 * (wallTicks - 14);
        p.setVelocity(dir.x * speed - wall.x * 0.05, Math.max(vy, -0.5), dir.z * speed - wall.z * 0.05);
        p.fallDistance = 0;
        return true;
    }

    /**
     * Skydiving: in a long freefall you steer with your movement keys. Forward tucks into a dive (falling faster),
     * back arches you out flat (falling slower), and side keys bank you round. Fall damage still applies.
     */
    private static boolean skydive(ClientPlayerEntity p, Input in) {
        if (!ClientConfig.v.skydiving || p.isOnGround() || p.getAbilities().flying || p.isFallFlying() || p.isTouchingWater()
            || p.isInLava() || p.isClimbing() || p.hasVehicle() || p.isSpectator()) return false;
        var f = ClientState.form(p.getId());
        if (f != null && f.active()) return false;
        Vec3d v = p.getVelocity();
        // start once you're properly falling; carry on until you land
        if (!skydiveNow && (v.y > -0.6 || p.fallDistance < 4)) return false;
        float fwd = in.movementForward, side = in.movementSideways;
        // steered with the mouse: look where you want to go. Look down to dive (fast, steep), look ahead to glide
        // (slower fall, more distance); hold forward to fly toward where you're looking, back to arch and brake
        double g = MathHelper.clamp((90 - p.getPitch()) / 90.0, 0, 1);
        boolean push = fwd > 0.1, brake = fwd < -0.1;
        double hMax = brake ? 0.1 : push ? 0.15 + 0.6 * g : 0.25 * g;
        Vec3d target = forward(p).multiply(hMax).add(left(p).multiply(side * 0.2));
        Vec3d h = new Vec3d(v.x, 0, v.z);
        h = h.add(target.subtract(h).multiply(0.07));
        double terminal = brake ? -1.1 : -(1.25 + 1.95 * (1 - g));
        if (in.sneaking) terminal = -3.4;
        p.setSprinting(false); // sprinting in the air set off the flip animations
        double vy = v.y < terminal ? v.y + (terminal - v.y) * 0.15 : v.y;
        p.setVelocity(h.x, vy, h.z);
        return true;
    }
    private static int skidHold;

    /** Whether the local player is skidding (held a few ticks so the pose doesn't flicker). */
    public static boolean skidding() {
        return skidHold > 0;
    }

    /** Turns this tick's skidding into the shown state, and tells the server when it changes. */
    private static void updateSkid() {
        if (skidThisTick) skidHold = 4;
        else if (skidHold > 0) skidHold--;
        skidThisTick = false;
        int flags = (skidHold > 0 ? dev.chaossuper.sonic.Skid.SKIDDING : 0) | (skydiveNow ? dev.chaossuper.sonic.Skid.SKYDIVING : 0)
            | (ClientConfig.v.peelOut ? dev.chaossuper.sonic.Skid.PEEL_OUT : 0)
            | (wallSide < 0 ? dev.chaossuper.sonic.Skid.WALL_LEFT : wallSide > 0 ? dev.chaossuper.sonic.Skid.WALL_RIGHT : 0)
            | (wallJumpPulse > 0 ? dev.chaossuper.sonic.Skid.WALL_JUMP : 0);
        if (flags != shownFlags && net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(dev.chaossuper.sonic.Skid.SkidPayload.ID)) {
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new dev.chaossuper.sonic.Skid.SkidPayload(flags));
        }
        shownFlags = flags;
    }

    /** Dust under other players who are skidding. */
    public static void otherSkids(MinecraftClient mc) {
        if (mc.world == null || ClientState.SKIDDING.isEmpty()) return;
        for (int id : ClientState.SKIDDING) {
            if (mc.world.getEntityById(id) instanceof net.minecraft.entity.player.PlayerEntity o && o != mc.player && o.isOnGround()) skidEffects(o);
        }
    }

    /** The ground's slope along dir (rise over run; negative = downhill), from the ground height here and 1.5 blocks on. */
    private static double slope(ClientPlayerEntity p, Vec3d dir) {
        double here = groundY(p, p.getX(), p.getZ()), ahead = groundY(p, p.getX() + dir.x * 1.5, p.getZ() + dir.z * 1.5);
        if (Double.isNaN(here) || Double.isNaN(ahead)) return 0; // a ledge: not a slope
        return MathHelper.clamp((ahead - here) / 1.5, -1, 1);
    }

    private static double groundY(ClientPlayerEntity p, double x, double z) {
        Vec3d from = new Vec3d(x, p.getY() + 1.6, z), to = new Vec3d(x, p.getY() - 2.6, z);
        var hit = p.getWorld().raycast(new net.minecraft.world.RaycastContext(from, to, net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
            net.minecraft.world.RaycastContext.FluidHandling.NONE, p));
        return hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS ? Double.NaN : hit.getPos().y;
    }

    private static double speedFactor(ClientPlayerEntity p) {
        var w = p.getWorld();
        float a = w.getBlockState(p.getBlockPos()).getBlock().getVelocityMultiplier();
        if (a != 1f) return a;
        BlockPos below = BlockPos.ofFloored(p.getX(), p.getY() - 0.5000001, p.getZ());
        return w.getBlockState(below).getBlock().getVelocityMultiplier();
    }

    private static double slipperiness(ClientPlayerEntity p) {
        BlockPos below = BlockPos.ofFloored(p.getX(), p.getY() - 0.5000001, p.getZ());
        return p.getWorld().getBlockState(below).getBlock().getSlipperiness();
    }

    /** Turns unit vector a toward unit vector b by at most maxRad (horizontal). */
    private static Vec3d rotateToward(Vec3d a, Vec3d b, double maxRad) {
        double ta = Math.atan2(a.z, a.x), tb = Math.atan2(b.z, b.x);
        double d = MathHelper.wrapDegrees(Math.toDegrees(tb - ta));
        double step = Math.max(-Math.toDegrees(maxRad), Math.min(Math.toDegrees(maxRad), d));
        double t = ta + Math.toRadians(step);
        return new Vec3d(Math.cos(t), 0, Math.sin(t));
    }

    /** Dust kicked up from the ground under your feet, and the scrape of it. */
    private static void skidEffects(net.minecraft.entity.player.PlayerEntity p) {
        var w = p.getWorld();
        BlockPos below = BlockPos.ofFloored(p.getX(), p.getY() - 0.2, p.getZ());
        var state = w.getBlockState(below);
        if (!state.isAir()) {
            var dust = new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, state);
            for (int i = 0; i < 3; i++) {
                w.addParticle(dust, p.getX() + (p.getRandom().nextDouble() - 0.5) * 0.6, p.getY() + 0.05,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5) * 0.6, 0, 0.15, 0);
            }
        }
        if (p.age % 2 == 0) w.addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 0, 0.02, 0);
        if (++skidFx % 4 == 0 && !state.isAir()) {
            w.playSound(p.getX(), p.getY(), p.getZ(), dev.chaossuper.sonic.Sfx.event("skid"), net.minecraft.sound.SoundCategory.PLAYERS,
                0.5f, dev.chaossuper.sonic.Sfx.pitch("skid", 1.6f), false);
        }
    }

    /** Movement perks of your personality, outside Super. */
    private static boolean acroUsed;

    private static void personality(MinecraftClient mc, ClientPlayerEntity p, Input in, boolean jumpPressed) {
        Personality per = ClientState.personality;
        if (p.isOnGround() || p.isTouchingWater() || p.isClimbing()) {
            stamina = TAILS_STAMINA;
            airJump = false;
            acroUsed = false;
        } else if (jumpPressed && !ShieldClient.claimsJump(p)) {
            airJump = true; // a second jump in midair starts the Clever flight / Tough glide / Acrobatic flip
        }
        if (p.getAbilities().flying || p.isFallFlying()) {
            runSpeed = 0;
            return;
        }
        // a Booster Mod runs like a Speedy, while the machine stays a Copycat
        boolean booster = per != Personality.SPEEDY && MachineClient.boosted(p.getUuid());
        if (booster) {
            if (ClientConfig.v.dynamicRunning) run(mc, p, in, MathHelper.clamp(ClientState.speedyStrength, 0, 1));
        } else if (per != Personality.SPEEDY && ClientConfig.v.dynamicRunning && ClientConfig.v.everyoneMomentum) baseRun(p, in);
        switch (per) {
            case SPEEDY -> {
                if (ClientConfig.v.dynamicRunning) run(mc, p, in, MathHelper.clamp(ClientState.speedyStrength, 0, 1));
            }
            case CLEVER -> {
                if (!airJump || !in.jumping) break;
                Vec3d v = p.getVelocity();
                if (stamina > 0) {
                    stamina--;
                    p.setVelocity(v.x, Math.min(v.y + 0.12, 0.32), v.z);
                    if (p.age % 2 == 0) p.getWorld().addParticle(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 0, -0.05, 0);
                } else {
                    p.setVelocity(v.x, Math.max(v.y, -0.12), v.z); // tired: glide down
                }
            }
            case ACROBATIC -> {
                // one extra jump in midair, with a flip
                if (airJump && !acroUsed) {
                    acroUsed = true;
                    Vec3d v = p.getVelocity();
                    Vec3d push = forward(p).multiply(in.movementForward > 0 ? 0.12 : 0);
                    p.setVelocity(v.x + push.x, 0.52, v.z + push.z);
                    p.fallDistance = 0;
                    PoseTracker.flip(p.getId());
                    p.getWorld().addParticle(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 0, -0.1, 0);
                }
            }
            case TOUGH -> {
                Vec3d v = p.getVelocity();
                if (airJump && in.jumping && v.y < 0) {
                    Vec3d push = forward(p).multiply(0.32);
                    Vec3d h = new Vec3d(v.x, 0, v.z);
                    h = h.add(push.subtract(h).multiply(0.15));
                    p.setVelocity(h.x, Math.max(v.y, -0.1), h.z);
                }
            }
            default -> runSpeed = 0;
        }
    }
}
