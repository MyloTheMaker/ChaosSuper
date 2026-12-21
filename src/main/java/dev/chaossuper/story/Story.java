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
 * Progress is kept per player. {@code /chaossuper story} shows where you are.
 */
public final class Story {
    private Story() {}

    /** -1 = not started; 0..n-1 = working on that chapter; n = finished. */
    public static final AttachmentType<Integer> CHAPTER = AttachmentRegistry.<Integer>builder()
        .persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("story_chapter"));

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
            "...can you hear me? Good. I am Echo, the last spark of a shrine that fell long before your world had a name.",
            "Something is waking under the stone. It calls itself the Hollow, and it is hungry for Chaos energy.",
            "Find the light it hungers for first. Bind gems into a Chaos Emerald, and I will be able to speak more clearly."),
        new Chapter("zones", "Chapter 1: Old Roads", "Find one of the zones (/chaossuper zone helps).", adv("structure"), 3,
            "There! I feel it in the gem. Power, and a memory.",
            "The shrine-builders laid roads of speed across this land: loops, rails, springs. Most are buried now.",
            "Find one. Where the old roads still run, the emeralds are drawn together."),
        new Chapter("machines", "Chapter 2: The First Machines", "Wreck a Motobug.", adv("badnik"), 3,
            "Careful. Something has built machines on the old roads, with living creatures locked inside as batteries.",
            "Those are not the Hollow. Not yet. But it is learning from them.",
            "Break one open. Set the creature free."),
        new Chapter("seven", "Chapter 3: Seven Lights", "Gather all seven Chaos Emeralds.", adv("all_seven"), 5,
            "Freed. Good. The machines will remember your face now.",
            "One emerald is a spark. Seven together are a storm, and the Hollow cannot drink a storm.",
            "Gather all seven. The radar and the old zones will guide you."),
        new Chapter("gold", "Chapter 4: Golden Hour", "Go Super.", adv("super"), 5,
            "Seven lights, singing together. I had forgotten the sound.",
            "Now listen to them. Let them change you. Fifty rings, and the will to burn bright.",
            "Go Super."),
        new Chapter("guardian", "Chapter 5: The Guardian's Stone", "Make the Master Emerald.", adv("master_emerald"), 6,
            "Gold! Ha. You shine the way the shrine's heroes used to.",
            "But the Hollow felt that light too. It has stopped hiding.",
            "The seven need a keeper: a Master Emerald, to hold them steady. Make one."),
        new Chapter("hyper", "Chapter 6: Beyond Gold", "Go Hyper.", adv("hyper"), 6,
            "The keeper holds. And through it I can see further: the Hollow's roots run under every land.",
            "Gold will not be enough for what comes. The Master Emerald can lift you higher, into every color at once.",
            "Go Hyper."),
        new Chapter("dark", "Chapter 7: The Other Side", "Go Dark Super.", adv("dark"), 6,
            "Radiant. But I must be honest with you: light alone cannot reach the Hollow. It lives in the dark.",
            "There are emeralds that remember anger and grief. They are dangerous, and they are the only key.",
            "Find the Dark Emeralds, and go Dark Super. Come back to me afterwards. Please come back."),
        new Chapter("mirror", "Chapter 8: Through the Glass", "Go Mirror Super.", adv("mirror"), 8,
            "...you came back. You came back!",
            "The Hollow has a new trick: it copies. Faces, voices, power. Anything it touches, it can wear.",
            "Beat its copy of you, take the Inverted Emeralds, and turn its own mirror against it."),
        new Chapter("sky", "Chapter 9: Above the Sky", "Fly above y 5000.", Story::inSpace, 8,
            "The reflection broke, and in the shards I saw where the Hollow truly hides.",
            "Not under the stone. Above the sky. The shrine-builders went there once, among worlds that pull.",
            "Fly up. Keep going. Past the clouds, past y 5000. Bring air, or bring your glow."),
        new Chapter("worlds", "Chapter 10: Worlds That Pull", "Land on a planet.",
            p -> inSpace(p) && dev.chaossuper.space.GravityCore.fieldAt(p.getWorld(), p.getPos()) != null, 8,
            "Space. Cold and quiet. Do you feel the little worlds tugging at you?",
            "Every one of them was hung there by a Gravity Core, a shrine-builder's anchor. The Hollow is feeding on their cores.",
            "Land on one. Walk all the way around it. Show me it still turns."),
        new Chapter("omega", "Chapter 11: Every Light at Once", "Become Omega.", adv("omega"), 10,
            "It does. They still turn. And now the Hollow knows we are here.",
            "It is drinking every set of emeralds there is. So you must hold them all before it can: every light at once.",
            "Become Omega."),
        new Chapter("true", "Chapter 12: The True Light", "Wield the True Emeralds.", adv("true"), 15,
            "The Hollow is screaming. Do you hear it? It is afraid of you.",
            "There is one light it never learned to copy: the True Emeralds, the shrine's first and last.",
            "Take them. End this."),
        new Chapter("echo", "Epilogue: Echo", "The story is done. The world is yours.", p -> false, 0,
            "It is over. The Hollow is quiet, scattered back into the stone where it came from.",
            "I am fading back into the shrine-light. That is all right. I was only ever an echo.",
            "But you were never an echo. Keep running. And if the dark stirs again... I'll call.")
    );

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Story::tick);
    }

    public static int chapter(ServerPlayerEntity p) {
        Integer c = p.getAttached(CHAPTER);
        return c == null ? -1 : c;
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % 40 != 0) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            try {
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
