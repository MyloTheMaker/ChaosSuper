package dev.chaossuper.client;

import java.util.*;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** The ChaosSuper wiki: searchable, with categories; the basics are written here, the rest is read from the code and the feature list. */
public class GuideScreen extends Screen {
    private record Page(String title, String body) {}

    private static final List<Page> PAGES = List.of(
        new Page("Welcome", "ChaosSuper turns you into Super Sonic and fills the world with Sonic stuff. Flip through to find it all. "
            + "Keys: H = transform (a wheel when you have several forms), Z = Chaos Control, B = homing attack, J = the menu. "
            + "Every key can be changed in Controls, and nearly everything can be switched off in the J menu."),
        new Page("Chaos Emeralds", "Mine Chaos ore (deep underground, and anywhere in other dimensions) for Chaos Shards. "
            + "Four shards make an emerald; there are seven colours. The Emerald Radar beeps faster the closer you are to one. "
            + "Emerald Shrines may hide one in their chest... or one of Eggman's fakes, which blows up if you try to transform with it. "
            + "Keep them together in an Emerald Pouch: one slot, they still count, and opening it shows exactly which you have."),
        new Page("Rings", "Rings fuel every form. Craft them from gold nuggets (1 nugget = 20 rings), break Ring Monitors, collect "
            + "floating rings, or wreck Motobugs. Loose rings fly to you when you're close. Get hit while not Super and up to 20 "
            + "of your rings scatter: grab them back before they blink out."),
        new Page("Super forms", "All 7 Chaos Emeralds: Super. Fewer: Hyper (weaker, scaling with how many you have). The Master Emerald "
            + "gives Master Super; Sol Emeralds, Burning Super; Dark Chaos Emeralds, Dark Super; and every other set of seven (Inverted, Cyber, Shards, Paradox, Void, World Rings, Wisp, Crystal) its own form. "
            + "Fractured Emeralds (seven of a set fused) give Omega, stronger with every set's you carry. With Super, Burning and a full Omega (all ten Fractured) you can go TRUE Super. "
            + "Copycats who biocopy a Super can go Neo. Pick two forms on the wheel to merge them. Nearby players with a full set "
            + "between them can go Team Super together. Super burns rings: run out and you revert."),
        new Page("Moving like Sonic", "Super: fly with dynamic Sonic-style flight, run on water, boost. Crouch and tap jump to rev a Spin Dash, "
            + "then let go of crouch. Speedy players get a lighter version of all this. Hold a snowboard to ride it down snowy slopes (no fall damage while you ride). "
            + "Springs and Dash Panels launch you; Warp Rings (linked with a Warp Linker) take you to their partner, and show you "
            + "what's on the other side."),
        new Page("Emerald power", "Emeralds spend their power while they keep you transformed (a full one lasts about 20 minutes). "
            + "A burned-out emerald doesn't count until it recharges: slowly in your inventory, in a few minutes on an Emerald Pedestal, "
            + "and much faster near a placed Master Emerald. In Hyper, every colour you carry gives an ability: green life, red "
            + "power, blue water, yellow speed, cyan jumps, purple chaos sense, white protection."),
        new Page("Chaos Control", "Z uses Chaos Control: stop time, warp to where you look, Time Warp, or the Phantom Ruby's illusions "
            + "(choose in the menu's Abilities tab). Sneak + Z is Chaos Blast. B is the homing attack: it locks onto the nearest "
            + "enemy in front of you."),
        new Page("Personalities", "Use the Personality Quiz book to find yours: Speedy, Clever, Tough, Edgy, Kind, Fiery, Psychic, Sly, "
            + "Easygoing, Mechanical or Copycat. Each gives a small taste of a Super gimmick. Copycats can't use Chaos Control; "
            + "instead they scan people's biodata to borrow their personality for a while."),
        new Page("Sonic gear", "Piko Piko Hammer: big knockback; hold use and let go to slam a shockwave, sneak to Hammer Jump. "
            + "Shovel Claws: dig stone and dirt alike, walk into walls to climb, hold jump in the air to glide. "
            + "Air Shoes: fast feet, jump in mid-air to air-dash, hold jump to hover. Inhibitor Ring: throw a Chaos Spear (costs rings). "
            + "Dummy Ring Bomb: a ring that explodes. Emerald Pouch: one slot for every gem."),
        new Page("Chaos Shard gear", "Chaos Shard tools and armor are netherite recut with chaos energy, a little stronger than diamond. They slowly mend themselves while "
            + "you're Super. Wear the full armor set to burn rings half as fast while Super, keep your rings when you're hit, "
            + "and move a little faster."),
        new Page("The world", "Look for Emerald Shrines, Green Hill Outposts, Snowy Lodges, Hidden Palace Altars (one emerald still on its pedestal), Chaos Crystal Geodes deep underground, Ruined Emerald Towers (is the emerald on top real?) the very rare Angel Island Altar, home of a Master Emerald, Eggman Badnik Bases, Giant Rings and, floating high in the sky, the Sky Sanctuary. A Zone Compass (or /chaossuper zone) points to the nearest one nobody has looted yet. Motobugs roll around grassy places in "
            + "the day: wreck one to free the animal inside. Break item monitors for Speed Shoes, a Shield, Invincibility or a 1-Up. "
            + "Touch a Star Post to set your checkpoint. Chili dogs make you fast."),
        new Page("From the movies", "Ring Bag: holds all your rings (billions of them) and sweeps them out of your inventory. Sneak-use to remember a spot, "
            + "then use to throw a ring that opens a "
            + "golden portal back there for 10 seconds. Sonic's Quill: a burst of blue lightning that strikes hostile mobs around you "
            + "and wrecks Badniks. Watch out for Eggman Drones in open country: when one's eye glows red, a laser is coming. "
            + "Donuts give a quick burst of speed. Eggman's Remote calls down the Chrome Comet: dodge the dash when it crouches, "
            + "the beam when it spreads its arms, and wait out its shield."),
        new Page("Comet robots", "Design your own robot at a Robot Workshop: pick a head, arms, legs, back and core, paint every part, "
            + "or give it a player's skin. Build a Bot Core and use it on the ground to deploy it. A Bot Remote gives orders: use it to "
            + "switch Follow, Stay and Guard; sneak-use at a creature to attack it, or on a block to send your bots there. Repair "
            + "bots with iron; sneak-right-click with an empty hand to pack one up. Import your own Blockbench parts with Import part... "
            + "(files go in your chaossuper_parts folder)."),
        new Page("Shields & bumpers", "Flame, Bubble and Lightning Shield monitors each take one hit for you. Press jump in midair: "
            + "Flame dashes forward, Bubble slams down and bounces high, Lightning double-jumps. Bumpers fling you away when you touch them."),
        new Page("Abilities", "You have three ability keys (V, B, N by default). Put any ability in each slot in Menu > Abilities > Ability "
            + "loadout: Boost (hold; drains the boost gauge, which rings, defeats, tricks, parries and Cyloops refill), Air Boost, Quick Step "
            + "(hold left or right as you press it), Slide (hold), Homing Attack, Stomp, Bounce, Trick Combos (after a spring, press it in "
            + "midair), Cyloop (hold and run a loop), Parry, Sonic Boom, Light Speed Attack (hold to charge), Blue Tornado, Drift (hold) "
            + "and Double Jump."),
        new Page("Ability combos", "Abilities feed each other. LAUNCHED enemies (Loop Kick, Cyloop, Blue Tornado, Stomp, Bounce, Wild Rush, Hammer "
            + "Spin, Psychokinesis) take 50% more from everything; Grand Slam and Spin Slash do double to them, and Spin Slash holds them up. "
            + "MARKED (glowing) enemies (Ring Toss, Sonic Boom, Sonic Wind, Spin Slash) take double from Chaos Spear and Chaos Snap, which "
            + "burst the mark on everything nearby. Time Break SLOWS enemies (+30%). Phantom Rush powers everything up for 8s. Shields: "
            + "Flame sets your hits alight, Aqua widens Stomp and Bounce, Thunder pulls rings and zaps attackers; press a shield again in "
            + "midair for Fire Dash, Bubble Bounce or Thunder Jump. Spring Jump and Orange Rocket count as launches for Trick Combos. Spin "
            + "Attack and Wild Rush hit harder the faster you go. Try: Loop Kick, Spin Slash, Grand Slam. Or: Ring Toss, Chaos Snap."),
        new Page("Levels & tracks", "Menu > Level Select lists every level on the server; Play warps you to its start and runs the act clock. "
            + "Build 2D levels in the 2D Level Editor (classic side-on, A/D and jump), or make 3D ones with /chaossuper level. An S rank earns a "
            + "Chaos Shard, and an S with 50+ rings a Chaos Drive. Track blocks carry you at boost speed (faster while Super); double-tap left "
            + "or right to quick-step. The Track Paver lays track as you run."),
        new Page("Eggman tech", "A Chaos Generator runs on Chaos Emeralds (never used up, but they can't make you Super while slotted in) or burning "
            + "Chaos Shards. In its reach: Egg Turrets laser monsters, Egg Warp Pads (placed in pairs) warp you, robot engines never run dry, "
            + "Virus Purifiers clean twice as far and the Sovereign Gauntlet recharges twice as fast."),
        new Page("The Metal Virus", "It spreads from infected creatures and metal ground, and evolves as it spreads: Prototype, Adaptive, Hive, Overlord. "
            + "Hives send Zombot hordes at night; Overlords grow Virus Cores (break one to set it back a generation). Fight it with a Virus "
            + "Purifier, Topaz Serum, a Warp Topaz, or by going Super."),
        new Page("The Shatterverse", "A Prism Shard tears a rift to the next shard (Neon, Maze, Sea, Barren); sneak-use it to go home. Each shard has "
            + "its own past and future: Time Stones move you along it. Shard Echoes wear real players' faces and drop Prism Shards, Chaos "
            + "Drives and Hyper-go-ons. Something terrible happened in the Barren Shard's future."),
        new Page("Heroes & Wardens", "Transforming plays a title card; land hard while Super (or sneaking) for a superhero landing. Hit the same enemy as "
            + "a friend (or your Comet Bots) to build a TEAM-UP combo; six hits is a Team Finisher. Three or more bots can combine into a Giga "
            + "Comet (look up and sneak-use the Bot Remote). Bend time too much and the Time Wardens come to prune you into the Void."),
        new Page("Gems", "Chaos Drives: drink for a boost or feed to a bot. Gaia Gems: light by day, dark by night, both for more. Hyper-go-ons: a random "
            + "Wisp burst. The Sovereign Gauntlet: bolts, a barrier and a decree."),
        new Page("Looks", "Give each form its own skin in the menu (Look > Form skins...). The Effects tab controls wind, speed lines, "
            + "sonic booms, landing impacts and water spray. Figura users: the mod exposes your form and personality as effects.")
    );


    private static final List<Page> NEWER = List.of(
        new Page("Habitats", "Type /habitat (or bind 'Habitat: pick') to choose where you come from: Land, Aquatic, Sky, Volcanic, Arctic, Forest or Cave. "
            + "Each gives perks and a drawback; see the Habitats category for the details. Aquatic players drown on land: wear any glass block on your head as a fish bowl."),
        new Page("Ice magic", "Put Iceshock in an ability slot to freeze what you look at. Keep a Thorn Ring (iron nuggets, sweet berries, blue ice) in your hotbar or offhand "
            + "and Iceshock becomes Snowgrave, a storm of ice that tears through everything around the target. The ring costs you health."),
        new Page("Proceed", "A player WITHOUT ice magic looks at an Iceshock mage and presses Proceed (X). The mage's ice grows permanently colder (10 levels), "
            + "they get Strength and Resistance, and for 30 seconds they cast at whatever the other player hits or looks at. Admins: /chaossuper selfproceed."),
        new Page("Cat Form", "Type /catform to become a cat: ears, a tail, glowing eyes, rim light and orbs in your colours. Night vision, no fall damage, "
            + "pounce (sneak + jump), climb (hold jump at a wall), purr to heal, nine lives a day, and meow with ;. Sit on a Yarn Ball."),
        new Page("Exo Suits", "Craft a Suit Core, then press I to suit up: the armor folds onto you (nano suits spread pixel by pixel). Suits use Super flight and unlock "
            + "suit powers like Micro Missiles and the Nano Blade. A Suit Station lets you pick or import skins."),
        new Page("Swing Line", "A web-swinging grapple: fire it at a block and swing. The line wraps around corners. Hold one in each hand to swing with two lines (works in VR too)."),
        new Page("Aura", "Farm aura by doing cool things. Charge it up and release it for a burst of power."),
        new Page("Universes and incursions", "Universe Keys and the Universe Forge take you to other universes, and admins can import whole worlds as new ones. "
            + "Admins can start an incursion: another world appears in the sky and closes in, gravity weakens, and both worlds take damage until it's sealed."),
        new Page("Holidays", "Something to find for every holiday of the year, on its real date: Christmas presents and decorations, New Year fireworks and more. Admins: /chaossuper holiday."),
        new Page("Classic Sonic", "Touch a Star Post with 25 or more rings for bonus stars and Blue Spheres. Try Drop Dash, Peel Out, Light Dash and Wall Jump abilities, and /classichud for the classic HUD.")
    );

    private record Cat(String name, List<Page> pages) {}
    private static List<Cat> cats;

    private static List<Cat> cats() {
        if (cats != null) return cats;
        List<Cat> l = new ArrayList<>();
        l.add(new Cat("Basics", PAGES));
        l.add(new Cat("Newer stuff", NEWER));
        List<Page> ab = new ArrayList<>();
        for (Loadout.Ability a : Loadout.Ability.values()) ab.add(new Page(a.title + "  (" + a.game + ")", a.desc));
        l.add(new Cat("Abilities", ab));
        List<Page> hb = new ArrayList<>();
        for (var h : dev.chaossuper.habitat.Habitats.Habitat.values())
            hb.add(new Page(h.title, "Perks: " + String.join("; ", h.perks) + (h.drawbacks.length > 0 ? ".  Drawbacks: " + String.join("; ", h.drawbacks) + "." : "")));
        l.add(new Cat("Habitats", hb));
        // the generated feature list: one category per section
        Set<String> skip = Set.of("CLIENT CONFIG OPTIONS", "ANIMATION SLOTS", "SCREENS");
        try (var in = GuideScreen.class.getResourceAsStream("/assets/chaossuper/wiki/features.txt")) {
            if (in != null) {
                List<String> lines = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList();
                String sec = null; List<Page> cur = null;
                for (int i = 0; i < lines.size(); i++) {
                    String ln = lines.get(i);
                    if (i + 1 < lines.size() && lines.get(i + 1).startsWith("===") && !ln.isBlank()) {
                        sec = ln.trim(); cur = skip.contains(sec) ? null : new ArrayList<>();
                        if (cur != null) {
                            String nice = sec.charAt(0) + sec.substring(1).toLowerCase(Locale.ROOT).replaceAll(" \\(.*", "");
                            l.add(new Cat(nice, cur));
                        }
                        continue;
                    }
                    if (cur != null && ln.startsWith("- ")) {
                        String t = ln.substring(2);
                        int c = t.indexOf(": ");
                        cur.add(c > 0 && c < 60 ? new Page(t.substring(0, c), t.substring(c + 2)) : new Page(t, ""));
                    }
                }
            }
        } catch (Exception ignored) {}
        return cats = l;
    }

    private int cat, scroll, catScroll, contentHeight;
    private TextFieldWidget search;
    private String query = "";

    public GuideScreen() {
        super(Text.literal("ChaosSuper Wiki"));
    }

    private List<Page> shown() {
        if (query.isBlank()) return cats().get(cat).pages();
        String q = query.toLowerCase(Locale.ROOT);
        List<Page> r = new ArrayList<>();
        for (Cat c : cats()) for (Page p : c.pages())
            if ((p.title() + " " + p.body()).toLowerCase(Locale.ROOT).contains(q)) r.add(new Page(p.title() + "  [" + c.name() + "]", p.body()));
        return r;
    }

    @Override
    protected void init() {
        search = new TextFieldWidget(textRenderer, 10, 30, 130, 18, Text.literal("Search"));
        search.setPlaceholder(Text.literal("Search...").formatted(Formatting.DARK_GRAY));
        search.setText(query);
        search.setChangedListener(s -> { query = s; scroll = 0; });
        addDrawableChild(search);
        List<Cat> all = cats();
        int rows = Math.max(1, (height - 90) / 20);
        catScroll = Math.max(0, Math.min(catScroll, all.size() - rows));
        for (int i = catScroll; i < Math.min(all.size(), catScroll + rows); i++) {
            int idx = i;
            Cat c = all.get(i);
            Text t = Text.literal((idx == cat && query.isBlank() ? "> " : "") + c.name() + " (" + c.pages().size() + ")");
            addDrawableChild(ButtonWidget.builder(t, b -> { cat = idx; scroll = 0; query = ""; clearAndInit(); }).dimensions(10, 52 + (i - catScroll) * 20, 130, 18).build());
        }
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(10, height - 26, 130, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (mx < 145) { catScroll -= (int) Math.signum(v); clearAndInit(); return true; }
        scroll = (int) Math.max(0, Math.min(Math.max(0, contentHeight - (height - 50)), scroll - v * 24));
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawTextWithShadow(textRenderer, title.copy().formatted(Formatting.GOLD, Formatting.BOLD), 10, 12, 0xFFFFFF);
        int x = 155, w = Math.min(420, width - x - 15), top = 30, bottom = height - 10;
        List<Page> pages = shown();
        String head = query.isBlank() ? cats().get(cat).name() : pages.size() + " result(s) for \"" + query + "\"";
        ctx.drawTextWithShadow(textRenderer, Text.literal(head).formatted(Formatting.YELLOW), x, 14, 0xFFFFFF);
        ctx.fill(x - 6, top - 2, x + w + 6, bottom, 0x88000000);
        ctx.enableScissor(x - 6, top, x + w + 6, bottom);
        int y = top + 4 - scroll;
        for (Page p : pages) {
            for (OrderedText line : textRenderer.wrapLines(Text.literal(p.title()).formatted(Formatting.AQUA, Formatting.BOLD), w)) {
                ctx.drawTextWithShadow(textRenderer, line, x, y, 0xFFFFFF); y += 11;
            }
            if (!p.body().isEmpty())
                for (OrderedText line : textRenderer.wrapLines(Text.literal(p.body()), w)) {
                    ctx.drawTextWithShadow(textRenderer, line, x, y, 0xE8E8E8); y += 10;
                }
            y += 7;
        }
        ctx.disableScissor();
        contentHeight = y + scroll - top;
        if (pages.isEmpty()) ctx.drawTextWithShadow(textRenderer, Text.literal("Nothing found.").formatted(Formatting.GRAY), x, top + 6, 0xFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
