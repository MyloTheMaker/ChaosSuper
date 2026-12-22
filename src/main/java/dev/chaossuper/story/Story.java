package dev.chaossuper.story;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.function.Predicate;

/**
 * The ChaosSuper storyline, "The Hollow Signal": chapters told by Echo, the last spark of an old Chaos shrine.
 * Each chapter has a goal; reaching it plays the next part of the story, gives a reward and sets the next goal.
 * Progress is kept per player. Off until found: crouch-use an emerald on amethyst.
 */
public final class Story {
    private Story() {}

    /** -1 = not started; 0..n-1 = working on that chapter; n = finished. */
    public static final AttachmentType<Integer> CHAPTER = AttachmentRegistry.<Integer>builder()
        .persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("story_chapter"));

    /** Off until the player finds the way in. */
    public static final AttachmentType<Boolean> ENABLED = AttachmentRegistry.<Boolean>builder()
        .persistent(com.mojang.serialization.Codec.BOOL).buildAndRegister(ChaosSuper.id("story_on"));

    public static boolean on(ServerPlayerEntity p) {
        return Boolean.TRUE.equals(p.getAttached(ENABLED));
    }

    public static void setOn(ServerPlayerEntity p, boolean on) {
        p.setAttached(ENABLED, on);
        p.sendMessage(Text.literal(on ? "Story on. Echo will talk to you." : "Story off. Your progress is kept.").formatted(Formatting.GOLD), false);
    }

    record Chapter(String id, String title, String goal, Predicate<ServerPlayerEntity> done, int xp, String... lines) {}

    private static Predicate<ServerPlayerEntity> adv(String name) {
        return p -> {
            var a = p.getServer().getAdvancementLoader().get(ChaosSuper.id(name));
            return a != null && p.getAdvancementTracker().getProgress(a).isDone();
        };
    }

    private static boolean inSpace(ServerPlayerEntity p) {
        return p.getWorld().getRegistryKey() == dev.chaossuper.space.Space.SPACE;
    }

    /** Lines play when the chapter STARTS; the goal is what ends it. */
    static final List<Chapter> CHAPTERS = List.of(
        new Chapter("spark", "Prologue: A Spark in the Dark", "Craft a Chaos Emerald.", adv("first_emerald"), 2,
            "Oh, hey. You can hear me? Huh. Nobody's heard me in about four thousand years.",
            "Name's Echo. I used to run the lights at a shrine around here. Long story, mostly about rocks.",
            "Something under the ground is eating Chaos energy, and I'd like it to stop. Make a Chaos Emerald and I'll explain."),
        new Chapter("zones", "Chapter 1: Old Roads", "Find one of the zones (/chaossuper zone helps).", adv("structure"), 3,
            "Oh, that's a real emerald. I can actually see through it now.",
            "The shrine folks built race tracks everywhere. Loops, rails, springs, the works. They liked going fast more than they liked anything.",
            "Some of the tracks are still standing. Go find one, emeralds like to turn up near them."),
        new Chapter("machines", "Chapter 2: The First Machines", "Wreck a Motobug.", adv("badnik"), 3,
            "Okay, bad news. Somebody's building robots on the old tracks and stuffing animals inside to power them.",
            "That's not the thing underground, but I think it's watching how they work.",
            "Smash one and let the little guy out."),
        new Chapter("seven", "Chapter 3: Seven Lights", "Gather all seven Chaos Emeralds.", adv("all_seven"), 5,
            "See, the animal's fine. They always are, they're tougher than they look.",
            "The thing underground, I've started calling it the Hollow, because it's basically a big empty stomach. It can't eat all seven emeralds at once. Too much for it.",
            "So get all seven before it gets any."),
        new Chapter("gold", "Chapter 4: Golden Hour", "Go Super.", adv("super"), 5,
            "That's all seven. Hear that humming? They do that.",
            "Here's the fun part. Grab fifty rings and let them do their thing.",
            "Go Super."),
        new Chapter("guardian", "Chapter 5: The Guardian's Stone", "Make the Master Emerald.", adv("master_emerald"), 6,
            "You're gold. That's going straight in the shrine records. Well, it would, if there was still a shrine.",
            "Problem is, the Hollow noticed. I think it can smell it.",
            "The emeralds need a keeper stone to stay steady. Make a Master Emerald."),
        new Chapter("hyper", "Chapter 6: Beyond Gold", "Go Hyper.", adv("hyper"), 6,
            "Through the Master Emerald I can see a lot further. The Hollow's roots go under everything. Every continent. It's kind of gross.",
            "Gold won't cut it. The keeper can push you past it.",
            "Go Hyper."),
        new Chapter("dark", "Chapter 7: The Other Side", "Go Dark Super.", adv("dark"), 6,
            "Okay, I need to tell you something and you're not going to love it.",
            "The Hollow lives in the dark, and bright stuff can't reach it. There's a set of emeralds that runs on anger instead. They'll take a bite out of you.",
            "Get the Dark Emeralds and go Dark Super. Then come back, alright? Actually come back."),
        new Chapter("mirror", "Chapter 8: Through the Glass", "Go Mirror Super.", adv("mirror"), 8,
            "You came back. Great. I wasn't worried. I was a bit worried.",
            "New problem. The Hollow figured out how to copy things. People, voices, powers, whatever it touches.",
            "It's going to copy you. Beat it, take the Inverted Emeralds, and show it how mirrors work."),
        new Chapter("sky", "Chapter 9: Above the Sky", "Fly into space (past the build limit).", Story::inSpace, 8,
            "When your copy shattered, I saw where the Hollow's actually been this whole time. The underground stuff was just roots.",
            "It's up. Way up, past the sky. The shrine folks went up there once and never really talked about it after.",
            "Fly up past the clouds and keep going. Wear a glass block on your head or stay Super, there's no air up there."),
        new Chapter("worlds", "Chapter 10: Worlds That Pull", "Land on a planet.",
            p -> inSpace(p) && dev.chaossuper.space.GravityCore.fieldAt(p.getWorld(), p.getPos()) != null, 8,
            "Wow. It's very quiet up here. I don't like it.",
            "See all the little planets? Each one has a Gravity Core inside holding it together, and the Hollow's been sucking on them like juice boxes.",
            "Land on one and run around it a few times. I want to see if it's still spinning right."),
        new Chapter("omega", "Chapter 11: Every Light at Once", "Become Omega.", adv("omega"), 10,
            "It is. Nice. Also, the Hollow definitely knows where we are now, so that's fun.",
            "It's eating every kind of emerald it can find. If you're holding all of them, it can't.",
            "Become Omega."),
        new Chapter("true", "Chapter 12: The True Light", "Wield the True Emeralds.", adv("true"), 15,
            "Did you hear that? That was the Hollow. I think it's scared of you.",
            "There's one more set, the True Emeralds. The shrine folks made them first and hid them last, and the Hollow never managed to copy them.",
            "Take them and finish it."),
        new Chapter("echo", "Epilogue: Echo", "The story is done. The world is yours.", p -> false, 0,
            "It's done. The Hollow broke up into dust, and the dust fell back into the rocks, which honestly is where it belongs.",
            "I'm getting pretty faint. Don't feel bad, four thousand years is a long shift.",
            "Thanks for listening to an old shrine light ramble. If anything starts eating emeralds again, I'll yell.")
    );

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Story::tick);
        // no command: crouch and use any emerald on a block of amethyst to wake (or quiet) the voice
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((pl, w, hand, hit) -> {
            if (w.isClient || !(pl instanceof ServerPlayerEntity p) || !p.isSneaking()) return net.minecraft.util.ActionResult.PASS;
            var b = w.getBlockState(hit.getBlockPos()).getBlock();
            if (b != net.minecraft.block.Blocks.AMETHYST_BLOCK && b != net.minecraft.block.Blocks.BUDDING_AMETHYST) return net.minecraft.util.ActionResult.PASS;
            var id = net.minecraft.registry.Registries.ITEM.getId(p.getStackInHand(hand).getItem());
            if (!id.getNamespace().equals(ChaosSuper.MOD_ID) || !id.getPath().contains("emerald")) return net.minecraft.util.ActionResult.PASS;
            boolean now = !on(p);
            p.setAttached(ENABLED, now);
            if (now) replay(p);
            else p.sendMessage(Text.literal("Echo: ").formatted(Formatting.AQUA).append(Text.literal("Alright, I'll be quiet. Knock again if you want me.").formatted(Formatting.GRAY, Formatting.ITALIC)), false);
            p.playSoundToPlayer(SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1f, now ? 1.4f : 0.7f);
            return net.minecraft.util.ActionResult.SUCCESS;
        });
    }

    public static int chapter(ServerPlayerEntity p) {
        Integer c = p.getAttached(CHAPTER);
        return c == null ? -1 : c;
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % 40 != 0) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            try {
                if (!on(p)) continue;
                int c = chapter(p);
                if (c < 0) { start(p, 0); continue; }
                int last = CHAPTERS.size() - 1;
                if (c >= last) continue;
                // catch up in one go if goals were met before the story reached them
                int n = c;
                while (n < last && CHAPTERS.get(n).done().test(p)) {
                    p.addExperienceLevels(CHAPTERS.get(n).xp());
                    n++;
                }
                if (n != c) start(p, n);
            } catch (Exception e) {
                ChaosSuper.LOGGER.warn("Story tick failed for {}", p.getName().getString(), e);
            }
        }
    }

    private static void start(ServerPlayerEntity p, int n) {
        p.setAttached(CHAPTER, n);
        Chapter ch = CHAPTERS.get(n);
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 70, 20));
        p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal(ch.title()).formatted(Formatting.GOLD)));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(ch.goal()).formatted(Formatting.YELLOW)));
        p.sendMessage(Text.literal("— " + ch.title() + " —").formatted(Formatting.GOLD, Formatting.BOLD), false);
        for (String line : ch.lines())
            p.sendMessage(Text.literal("Echo: ").formatted(Formatting.AQUA).append(Text.literal(line).formatted(Formatting.GRAY, Formatting.ITALIC)), false);
        if (n < CHAPTERS.size() - 1)
            p.sendMessage(Text.literal("Goal: ").formatted(Formatting.YELLOW).append(Text.literal(ch.goal()).formatted(Formatting.WHITE)), false);
        p.playSoundToPlayer(SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1f, 1.2f);
    }

    /** For /chaossuper story. */
    public static void show(ServerPlayerEntity p) {
        if (!on(p)) return;
        int c = Math.max(0, chapter(p));
        Chapter ch = CHAPTERS.get(Math.min(c, CHAPTERS.size() - 1));
        p.sendMessage(Text.literal(ch.title() + "  (" + Math.min(c, CHAPTERS.size() - 1) + "/" + (CHAPTERS.size() - 1) + ")").formatted(Formatting.GOLD), false);
        p.sendMessage(Text.literal("Echo: ").formatted(Formatting.AQUA).append(Text.literal(ch.lines()[ch.lines().length - 1]).formatted(Formatting.GRAY, Formatting.ITALIC)), false);
        p.sendMessage(Text.literal("Goal: ").formatted(Formatting.YELLOW).append(Text.literal(ch.goal()).formatted(Formatting.WHITE)), false);
    }

    /** Replays the current chapter's scene. */
    public static void replay(ServerPlayerEntity p) {
        start(p, Math.max(0, Math.min(chapter(p), CHAPTERS.size() - 1)));
    }

    public static void reset(ServerPlayerEntity p) {
        p.setAttached(CHAPTER, -1);
    }
}
