package dev.chaossuper.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.chaossuper.ChaosSuper;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The server's gameplay settings (config/chaossuper.json). Ops edit them in-game from the ChaosSuper menu's Server tab,
 * with {@code /chaossuper config}, or in the file (then {@code /chaossuper config reload}). Never throws: a bad file or
 * value is logged and the default kept.
 */
public final class Config {
    private Config() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Path file;
    private static Values values = new Values();
    /** Bumped on every change, so the network layer knows to resync movement settings. */
    public static int revision = 0;

    public static final class Values {
        /** Settings format version (for migrating old files). */
        public int version = 0;
        public Forms forms = new Forms();
        public Rings rings = new Rings();
        public Power power = new Power();
        public Movement movement = new Movement();
        public ChaosControl chaosControl = new ChaosControl();
        public Homing homing = new Homing();
        public ChaosBlast chaosBlast = new ChaosBlast();
        public World world = new World();
        public Compat compat = new Compat();
        public Personality personality = new Personality();
        public TrueEmeralds trueEmeralds = new TrueEmeralds();
        public Sonic sonic = new Sonic();
        public Skins skins = new Skins();
        public Gear gear = new Gear();
        public Robots robots = new Robots();
        public VirusDimensions virusDimensions = new VirusDimensions();
    }

    /**
     * Where the Metal Virus may spread, dimension by dimension. Every dimension the server has is added here
     * automatically (off), including ones mods create while the game runs; switch each on as you like.
     */
    public static final class VirusDimensions {
        public java.util.Map<String, Boolean> enabled = new java.util.TreeMap<>();
    }

    public static VirusDimensions virusDimensions() { return values.virusDimensions; }

    /** Adds a dimension to the virus list (off) if it isn't there yet. */
    public static synchronized void knowDimension(String id) {
        if (values.virusDimensions == null) values.virusDimensions = new VirusDimensions();
        if (values.virusDimensions.enabled == null) values.virusDimensions.enabled = new java.util.TreeMap<>();
        if (values.virusDimensions.enabled.putIfAbsent(id, false) == null) {
            revision++;
            save();
        }
    }

    /** Comet Bots: robots you design at a Robot Workshop. */
    public static final class Robots {
        public boolean enabled = true;
        /** What building a new Bot Core costs (creative is free). */
        public int costIronIngots = 8;
        public int costRedstone = 4;
        public int costChaosShards = 1;
        /** Most bots one player can have out at once. */
        public int maxPerPlayer = 24;
        public double baseHealth = 40.0;
        public double baseDamage = 5.0;
        /** How far a Bot Remote reaches to give orders. */
        public double remoteRange = 128.0;
        /** Custom parts: Blockbench models imported at a Robot Workshop and stored on the server. */
        public boolean customParts = true;
        /** Who can import parts: 0 = everyone, 2 = operators only. */
        public int importPermissionLevel = 0;
        /** Largest part file accepted (KB), most parts kept on the server, and most parts one player can import. */
        public int maxPartKilobytes = 512;
        public int maxParts = 200;
        public int maxPartsPerPlayer = 20;
        /** Players can become their robots (sneak-use a Bot Core) and hop between bot bodies. */
        public boolean machineForm = true;
        /** Players can pilot their bots remotely (sneak-use a Bot Remote on one). */
        public boolean piloting = true;
        /** How far a projection can stray from its Data Core before its timer starts. */
        public double dataCoreRange = 96.0;
        /** Minutes a projection can stay out of its Data Core's range before it's torn back. */
        public int projectionMinutes = 49;
    }

    public static final class Gear {
        /** Piko Piko Hammer: shockwave damage at a medium charge (scales 0.75x - 1.5x with charge). */
        public double hammerShockwaveDamage = 7.0;
        /** Sneak while releasing the hammer to Hammer Jump. */
        public boolean hammerJump = true;
        /** Inhibitor Ring: Chaos Spear damage (doubled while Super) and its ring cost (free while Super). */
        public double chaosSpearDamage = 7.0;
        public int chaosSpearRingCost = 2;
        /** Dummy Ring Bomb explosion size, and whether it breaks blocks. */
        public double ringBombPower = 1.6;
        public boolean ringBombBreaksBlocks = false;
        /** Air Shoes: extra walking speed (0.35 = +35%), and no fall damage while you wear them. */
        public double airShoesSpeed = 0.35;
        public boolean airShoesNoFallDamage = true;
        /** No fall damage while riding the snowboard (and for a moment after stepping off). */
        public boolean snowboardNoFallDamage = true;
        /** Full Chaos Shard armor: Super burns rings this many times slower (and rings don't scatter when you're hit). */
        public double chaosArmorDrainMultiplier = 2.0;
        /** Loose rings within this many blocks fly to you (doubled while Super or in Chaos armor). 0 = off. */
        public double ringMagnetRange = 3.5;
        /** Keep your gems (and Emerald Pouch) when you die: they come back when you respawn. */
        public boolean keepEmeraldsOnDeath = true;
        /** Hand new players the ChaosSuper Field Guide. */
        public boolean giveGuideOnJoin = true;
    }

    public static final class Skins {
        /** Players may give each of their forms a custom skin (a 64x64 PNG they upload from the menu). */
        public boolean enabled = true;
        /** Largest skin file accepted, in kilobytes (the network caps it at 30). */
        public int maxKilobytes = 30;
    }

    public static final class Sonic {
        /** Every 100 rings you hold (counting up from your last life) earns an extra life that saves you from one death. */
        public boolean extraLives = true;
        /** Loose rings drift to you from this many blocks away (0 = off). */
        public double ringMagnet = 3.0;
        /** While Super, warn (sound + text) when you're down to 10 rings or fewer. */
        public boolean lowRingWarning = true;
        /** Dropping out of a form in mid-air gives a few seconds of slow falling. */
        public boolean safeRevert = true;
        /** Tell players where they died (click to copy the coordinates). */
        public boolean deathPoint = true;
        /** Unlock every ChaosSuper recipe in the recipe book when a player joins. */
        public boolean unlockRecipes = true;
        /** Most extra lives you can bank. */
        public int maxLives = 9;
        /** Homing attacks chained without touching the ground build a combo that pays out rings. */
        public boolean homingCombos = true;
        /** Rare Chaos Storms that rain rings, shards and the odd gem around a player outdoors. */
        public boolean chaosStorms = true;
        /** Average in-game days between Chaos Storms for each player. */
        public double stormDays = 3.0;
        /** Shatter Rifts: cracks into other worlds that open near a player, let mobs from elsewhere through, then seal and leave shards. */
        public boolean shatterRifts = true;
        /** Average in-game days between Shatter Rifts for each player. */
        public double riftDays = 4.0;
        /** Classic ring loss: when you're hit (and not transformed) your rings scatter, and the hit is softened. Turn off to keep your rings. */
        public boolean ringLoss = true;
        /** The most rings one hit can knock loose. */
        public int ringLossMax = 20;
        /** How much damage gets through when you drop rings (0.5 = half). */
        public double ringLossDamageMultiplier = 0.5;
        /** Seconds before dropped rings blink out. */
        public int ringLossSeconds = 8;
        /** Ring loss from other players' hits too. */
        public boolean ringLossFromPlayers = true;
        /** Warp Rings teleport things that pass through them. */
        public boolean warpRings = true;
        /** Warp Rings may be linked across dimensions. */
        public boolean warpRingsCrossDimension = true;
        /** Linked Warp Rings show a hologram of the other side. */
        public boolean warpRingProjection = true;
        /** Spin Dash: crouch, tap jump to rev, let go of crouch to launch (Speedy players and every Super form). */
        public boolean spinDash = true;
        /** Spin Dash damage (multiplied by form power while Super). */
        public double spinDashDamage = 6.0;
        /** Motobug Badniks roam grassy biomes in the day. Smash one and it frees an animal. */
        public boolean badniks = true;
        /** How far the Emerald Radar can sense Chaos Emeralds (blocks). Chaos ore shows up at half this range. */
        public int radarRange = 64;
        /** Fake Chaos Emeralds blow up when you try to transform with one (off: they just fizzle). */
        public boolean fakeEmeraldsExplode = true;
        public double fakeEmeraldExplosionPower = 2.0;
        /** Movie extras: the Ring Bag's portals stay open this many seconds. */
        public int ringBagPortalSeconds = 10;
        /** Throwing portal rings from the Ring Bag. Off for now (the bag still stores rings). */
        public boolean ringBagPortals = false;
        /** Ring Bag portals may lead to another dimension. */
        public boolean ringBagCrossDimension = true;
        /** Sonic's Quill: blue lightning damage, radius (blocks) and cooldown (seconds). */
        public double quillDamage = 6.0;
        public double quillRadius = 8.0;
        public int quillCooldownSeconds = 10;
        /** Eggman's drones (from the movies) fly around open country and fire lasers. */
        public boolean drones = true;
        public double droneLaserDamage = 4.0;
        /** The Chrome Comet (a robot boss you call down with Eggman's Remote). */
        public boolean robotBoss = true;
    }

    public static final class Personality {
        /** The personality system (Personality Quiz book, perks, Copycat). */
        public boolean enabled = true;
        /** New players get a Personality Quiz book the first time they join. */
        public boolean giveQuizOnJoin = true;
        /** Players may retake the quiz and change personality. */
        public boolean allowRetake = true;
        /** Everyone (not just ops) may skip the quiz and pick a personality from the list. */
        public boolean anyoneCanPickDirectly = false;
        /** Speedy's running: this fraction of Super's Sonic-style running. */
        public double speedyStrength = 0.35;
        /** Copycat: how far a biodata scan reaches, how long a copy lasts and the scan cooldown (ticks). */
        public double scanRange = 16.0;
        public int copyTicks = 3600;
        public int scanCooldown = 400;
        /** Copycats can scan some mobs too (a fox is Sly, a blaze Fiery...). */
        public boolean copycatCanScanMobs = true;
        /** Copycats sense nearby Super players and anyone carrying emeralds. */
        public boolean copycatAlerts = true;
        public double copycatAlertRange = 48.0;
        /** Ticks before the same player is reported again. */
        public int copycatAlertCooldown = 1200;
        /** Edgy: Chaos Warp works without any emerald, at this range; Chaos Control recharges this much faster. */
        public double edgyWarpRange = 16.0;
        public double edgyCooldownMultiplier = 0.75;
    }

    public static final class Forms {
        /** Standing on a placed Master Emerald turns you Master Super (free of rings) for a while. */
        public boolean masterEmeraldStandEnabled = true;
        /** How long that lasts after you step off, in seconds. */
        public int masterEmeraldStandSeconds = 30;
        /** Master switch: can anyone transform at all. */
        public boolean superEnabled = true;
        /** Holding all seven Chaos Emeralds lets you go Super. */
        public boolean sevenEmeraldsGrantSuper = true;
        /** Holding the Master Emerald lets you go Super on its own. */
        public boolean masterEmeraldGrantsSuper = true;
        /** Hyper: the partial-set form you get with fewer than seven emeralds. */
        public boolean hyperEnabled = true;
        /** Chaos Emeralds and Dark Chaos Emeralds count together toward the seven. */
        public boolean allowMixedSets = true;
        /** Carrying the Master Emerald gives Master Super, stronger than Super. Its power relative to Super (1.0). */
        public double masterPower = 1.5;
        /** All seven Sol Emeralds give Burning Super (fire powers). */
        public boolean burningEnabled = true;
        public double burningPower = 1.25;
        /** Every set's Fractured Emerald gives Omega. */
        public boolean omegaEnabled = true;
        public double omegaPower = 10.0;
        /** How many different Fractured Emeralds open Omega (one per gem set: 10 now). Omega's power grows with each one
         * you carry, from 30% at none up to full omegaPower with every set's. */
        public int omegaFracturedRequired = 2;
        /** TRUE Super needs a full Omega (every set's Fractured Emerald) alongside Super and Burning. */
        public boolean trueNeedsEverySet = true;
        /** All seven Dark Chaos Emeralds give Dark Super (its own aura). */
        public boolean darkEnabled = true;
        public double darkPower = 1.3;
        /** All seven Inverted Emeralds give Mirror Super: stronger than Dark or Master, far below TRUE. Projectiles bounce
         * off you, and attackers take this fraction of the damage they deal you. */
        public boolean mirrorEnabled = true;
        public double mirrorPower = 3.0;
        public double mirrorReflect = 0.4;
        /** Mirror Super stays sealed until you defeat your Mirror Double (summoned by trying to go Super with all seven). */
        public boolean mirrorNeedsDouble = true;
        /** The newer seven-gem sets and their forms: Cyber Emeralds (glitch out of 30% of hits), Chaos Shards (getting
         * hit sprays shards at everything nearby), Paradox Prisms (hostiles near you slow down) and Void Emeralds (a
         * gravity well that drags hostiles to you). */
        public boolean extraFormsEnabled = true;
        public double cyberPower = 2.5, shardPower = 2.0, paradoxPower = 3.5, voidPower = 4.5;
        /** World Rings -> Darkspine (Strength and Haste), Wisp Cores -> Wisp (a random Color Power every 10 s), Chaos
         * Crystals -> Crystal (a regrowing crystal shield of absorption hearts). */
        public double darkspinePower = 5.0, wispPower = 3.0, crystalPower = 3.0;
        /** Paradox: how far out everything slows almost to a stop while you walk at normal speed. */
        public double paradoxRadius = 14.0;
        /** Paradox stops time for real (Time Control): the whole world freezes except you, while the form lasts. Off = the slow bubble. */
        public boolean paradoxUsesTimeControl = true;
        /** Fleetway: all seven Chaos Emeralds plus all seven Dark Chaos Emeralds. Hugely strong, but every 20-45 s the
         * rage takes over for this many ticks: you lose control and attack everything nearby. */
        public boolean fleetwayEnabled = true;
        public double fleetwayPower = 12.0;
        public int fleetwayRageTicks = 100;
        /** Neo: a Copycat who has biocopied someone in a Super form can go Super with no emeralds at all, burning rings
         * 7x faster (one step less per emerald colour carried). */
        public boolean neoEnabled = true;
        public double neoPower = 1.0;
        /** TRUE Super: with Super, Burning and a full Omega (every set's Fractured Emerald) available at once, become all of them together. */
        public boolean trueEnabled = true;
        public double truePower = 20.0;
        /** Emeralds hold a charge: they spend it while they keep you transformed and burn out when it's gone. */
        public boolean emeraldCharge = true;
        /** Minutes of transformation one full emerald lasts (all the gems a form uses drain together). */
        public double emeraldPowerMinutes = 20.0;
        /** Minutes for a burned-out emerald to fully recharge in your inventory (only while you're not transformed). */
        public double emeraldRechargeMinutes = 30.0;
        /** Minutes to fully recharge on an Emerald Pedestal. */
        public double pedestalRechargeMinutes = 3.0;
        /** Recharging goes this many times faster near a placed Master Emerald (pedestals within 8 blocks, or you within 4). */
        public double masterRechargeMultiplier = 6.0;
        /** In Hyper form each Chaos Emerald colour you carry gives its own ability. */
        public boolean hyperColorAbilities = true;
        /**
         * True Chaos Emeralds are this many times as good as normal ones: Super, Hyper and TRUE Super power, and how
         * long your rings last, scale with the share of your emeralds that are True (all seven True = this many times).
         */
        public double trueEmeraldMultiplier = 10.0;
        /** Team Super: players near each other who hold all seven colours between them transform together. */
        public boolean teamEnabled = true;
        /** How close teammates must be to be invited (blocks). */
        public double teamRange = 10.0;
        /** Seconds the others have to join. */
        public int teamInviteSeconds = 10;
        /** The team stays Super while everyone stays this close to the group (blocks) and the set is still complete. */
        public double teamKeepRange = 24.0;
        public double teamPower = 1.0;
        /** Merged forms: with two forms available, pick both on the form wheel (right-click two) to fuse them. */
        public boolean mergeEnabled = true;
        /** A merged form's power = (first + second) x this. */
        public double mergePowerMultiplier = 1.0;
        /** Movement (speed, flight, step) stops scaling past this much power, so Omega stays controllable. */
        public double movementPowerCap = 2.0;
        /** Fewest emeralds Hyper needs. */
        public int hyperMinEmeralds = 1;
        /** Hyper's power with six emeralds, as a fraction of Super's (it scales down with fewer). */
        public double hyperMaxPower = 0.5;
        /** Hyper's power never drops below this fraction of Super's. */
        public double hyperMinPower = 0.08;
        /** Lose the form if the emeralds that powered it leave your inventory. */
        public boolean requireEmeraldsWhileActive = true;
        /** Length of the transformation animation, in ticks (20 = 1 second). 0 = instant. */
        public int transformTicks = 40;
        /** You're untouchable while transforming. */
        public boolean invulnerableWhileTransforming = true;
        /** Ticks after reverting before you can transform again. */
        public int cooldownTicks = 60;
        /** Revert when you die (always) and also when you change dimension. */
        public boolean revertOnDimensionChange = false;
        /** Only ops can transform (for servers that want it as an admin power). */
        public boolean opsOnly = false;
    }

    public static final class Rings {
        /** Super burns rings; off = infinite Super. */
        public boolean drainEnabled = true;
        /** Rings needed to transform (Sonic's classic 50). */
        public int minRingsSuper = 50;
        public int minRingsHyper = 25;
        /** Ticks per ring burned (20 = one ring a second, like the games). */
        public int drainTicksSuper = 20;
        public int drainTicksHyper = 30;
        public int minRingsOmega = 100;
        public int minRingsNeo = 70;
        public int minRingsTrue = 200;
        /** Each member of a Team Super needs this many rings. */
        public int minRingsTeam = 20;
        /** Omega burns rings faster: one every this many ticks. */
        public int drainTicksOmega = 10;
        public int drainTicksTrue = 6;
        /** Creative-mode players don't burn rings. */
        public boolean creativeFreeRings = true;
    }

    public static final class Power {
        /** Rings are your health while Super: each hit destroys as many rings as the damage it would deal; run out and you drop out of Super. */
        public boolean ringHealth = true;
        /** Time strain step in minutes: the wait before your next time jump grows by this much every jump (5, 10, 15...,
         * up to 12 steps) and resets after resting twice the wait. Jumping early shatters a random Chaos Emerald or Time
         * Stone you carry. 0 turns it off. Being pulled back when your time runs out doesn't count. */
        public int timeStrainMinutes = 5;
        /** The Metal Virus: whether it can infect at all, and how many seconds each of its four stages takes. */
        public boolean metalVirus = true;
        /** Blocks the virus has no metal version of slowly turn to monochrome steel shells (and back when cured). */
        public boolean virusShells = true;
        public int virusStageSeconds = 60;
        /** The virus also turns living blocks (grass, dirt, logs, leaves...) to metal, and that metal keeps spreading. */
        public boolean virusBlockSpread = true;
        /** How fast metal spreads through living blocks: each metal block infects its neighbours every this-many ticks
         * (or up to twice that). */
        public int virusSpreadTicks = 40;
        /** The virus evolves as it spreads (4 generations, each faster and nastier). /chaossuper virus status | reset. */
        public boolean virusEvolution = true;
        /** Fraction of incoming damage you still take while Super (0 = none). Hyper scales toward 1. */
        public double damageTaken = 0.0;
        /** Out-of-world (void) and /kill damage still hurt you. */
        public boolean voidStillKills = true;
        /** Multiplier on all damage you deal while Super (Hyper scales toward 1). */
        public double damageDealtMultiplier = 5.0;
        /** Flat attack damage added while Super. */
        public double attackDamageBonus = 20.0;
        /** Extra attack speed. */
        public double attackSpeedBonus = 2.0;
        /** Fully healed every second while Super. */
        public boolean regenerate = true;
        public boolean noHunger = true;
        public boolean fireImmune = true;
        public boolean waterBreathing = true;
        public boolean clearBadEffects = true;
        public boolean noKnockback = true;
        /** Mining speed bonus (multiplier added to base). */
        public double miningSpeedBonus = 3.0;
        /** Extra reach, blocks. */
        public double reachBonus = 2.0;
        /** Ramming: running or flying fast into a mob hits it. */
        public boolean ramEnabled = true;
        /** Speed (blocks/tick) you need to be going to ram. */
        public double ramMinSpeed = 0.9;
        public double ramDamage = 14.0;
        /** Super lights up its surroundings with particles and glow. */
        public boolean glowing = false;
    }

    public static final class Movement {
        /** Flight while Super/Hyper. */
        public boolean flight = true;
        /** Allow the Sonic-style dynamic controls (each player can still pick creative-style flight in their own menu). */
        public boolean dynamicAllowed = true;
        /** Top cruising flight speed, blocks per tick (1 = 20 blocks/s). */
        public double flightSpeed = 1.6;
        /** Flight speed while holding sprint (boost). */
        public double boostSpeed = 3.2;
        /** Top running speed on the ground, blocks per tick. */
        public double runSpeed = 1.3;
        /** How fast you build up running speed (blocks/tick gained per tick). */
        public double runAcceleration = 0.035;
        /** Run across water when you're fast enough. */
        public boolean waterRunning = true;
        public double waterRunMinSpeed = 0.7;
        /** Creative-style flight speed (vanilla creative is 0.05). */
        public double creativeFlySpeed = 0.15;
        /** Extra step height so you can run up hills. */
        public double stepHeightBonus = 1.0;
        /** Extra jump strength. */
        public double jumpBonus = 0.35;
        /** Hard cap for any speed setting (the server kicks players moving over 10 blocks/tick). */
        public double speedCap = 6.0;
    }

    public static final class ChaosControl {
        public boolean enabled = true;
        /** Chaos Control works with just one Chaos Emerald held in your hand (like the games), not only while Super. */
        public boolean worksWithHeldEmerald = true;
        /** Time stop. */
        public boolean timeStopEnabled = true;
        public int timeStopTicksSuper = 140;
        public int timeStopTicksHeld = 60;
        public double timeStopRadius = 32.0;
        public boolean timeStopAffectsPlayers = true;
        public boolean timeStopFreezesProjectiles = true;
        /** Chaos Control stops time for real (Time Control): the whole world freezes except you. Off = the old freeze bubble. */
        public boolean useTimeControl = true;
        public int timeStopRingCost = 10;
        public int timeStopCooldown = 300;
        /** Warp (teleport where you look). */
        public boolean warpEnabled = true;
        public double warpRange = 64.0;
        public int warpRingCost = 3;
        public int warpCooldown = 30;
        /** Time Warp (needs all seven Time Stones, or Omega): rewind yourself this many ticks, position and health. */
        public boolean timeWarpEnabled = true;
        public int timeWarpTicks = 100;
        public int timeWarpCooldown = 400;
        /** Carrying all seven Time Stones: time stop lasts this much longer and recharges this much faster. */
        public double timeStonesDurationMultiplier = 2.0;
        public double timeStonesCooldownMultiplier = 0.5;
        /** Phantom Ruby illusion: nearby monsters turn on each other and you vanish. */
        public boolean phantomEnabled = true;
        public double phantomRadius = 20.0;
        public int phantomTicks = 200;
        public int phantomCooldown = 600;
    }

    public static final class Homing {
        public boolean enabled = true;
        /** Homing attack outside Super too. */
        public boolean withoutSuper = false;
        public double range = 18.0;
        public double damage = 16.0;
        public int cooldown = 12;
        /** Only lock on to hostile mobs (off = any creature, including players). */
        public boolean hostileOnly = false;
    }

    public static final class ChaosBlast {
        public boolean enabled = true;
        public double radius = 9.0;
        public double damage = 40.0;
        public int ringCost = 20;
        public int cooldown = 200;
        public boolean breaksBlocks = false;
    }

    public static final class World {
        /** Chaos ore in the Overworld (needs a restart). */
        public boolean chaosOre = true;
        /** Chaos ore in other mods' dimensions too (DeltaItems' Dark Worlds and any other modded biomes) (needs a restart). */
        public boolean chaosOreInModdedDimensions = true;
    }

    public static final class TrueEmeralds {
        /** Announce in chat when a True Chaos Emerald changes hands or is placed on / taken from a pedestal. */
        public boolean announce = true;
        /** Include the coordinates in pedestal announcements. */
        public boolean coordinates = true;
    }

    public static final class Compat {
        /** Soulbound: Turnbattle — being Super makes you stronger in turn-based battles: these stat points are added per
         * 1.0 of form power (Super 1, Master 1.5, Burning 1.25, Omega 10; Hyper less). */
        public boolean turnbattleStatBoost = true;
        public int turnbattleOffense = 25;
        public int turnbattleDefense = 20;
        public int turnbattleMagic = 25;
        public int turnbattleVitality = 20;
        public int turnbattleIq = 10;
        public int turnbattleLuck = 5;
        /** Rings don't drain while you're in a battle. */
        public boolean turnbattlePauseDrainInBattle = true;
        /** Off by default: you stay Super inside battles (and get the stat boost). On: you change back when a battle starts. */
        public boolean turnbattleRevertInBattle = false;
        /** Soulbound: Turnbattle — in a Dark World your rings drain half as fast (the Dark World feeds you). */
        public boolean turnbattleDarkWorldBonus = true;
        /** DeltaItems — its Dark World dimensions (the Cliffs, the Dark Expanse, the Deeper Depths) also count for the Dark World bonus. */
        public boolean deltaitemsDimensionsAreDarkWorlds = true;
    }

    public static Values get() {
        return values;
    }

    public static Forms forms() { return values.forms; }
    public static Rings rings() { return values.rings; }
    public static Power power() { return values.power; }
    public static Movement movement() { return values.movement; }
    public static ChaosControl chaosControl() { return values.chaosControl; }
    public static Homing homing() { return values.homing; }
    public static ChaosBlast blast() { return values.chaosBlast; }
    public static Sonic sonic() { return values.sonic; }

    public static void init() {
        file = FabricLoader.getInstance().getConfigDir().resolve("chaossuper.json");
        load();
    }

    public static synchronized void load() {
        try {
            if (file != null && Files.exists(file)) {
                Values v = GSON.fromJson(Files.readString(file), Values.class);
                if (v != null) values = sanitize(v);
            }
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("[ChaosSuper] config couldn't be read; keeping current values", e);
        }
        if (values.version < 2) values.version = 2;
        revision++;
        save();
    }

    private static Values sanitize(Values v) {
        Values d = new Values();
        if (v.forms == null) v.forms = d.forms;
        if (v.rings == null) v.rings = d.rings;
        if (v.power == null) v.power = d.power;
        if (v.movement == null) v.movement = d.movement;
        if (v.chaosControl == null) v.chaosControl = d.chaosControl;
        if (v.homing == null) v.homing = d.homing;
        if (v.chaosBlast == null) v.chaosBlast = d.chaosBlast;
        if (v.world == null) v.world = d.world;
        if (v.compat == null) v.compat = d.compat;
        if (v.personality == null) v.personality = d.personality;
        if (v.trueEmeralds == null) v.trueEmeralds = d.trueEmeralds;
        if (v.sonic == null) v.sonic = d.sonic;
        if (v.skins == null) v.skins = d.skins;
        if (v.gear == null) v.gear = d.gear;
        if (v.version < 2) {
            // 1.0.0 reverted you when a Turnbattle battle started; now Super makes you stronger in battle instead
            v.compat.turnbattleRevertInBattle = false;
            v.version = 2;
        }
        return v;
    }

    public static synchronized void save() {
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(values));
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("[ChaosSuper] config couldn't be saved", e);
        }
    }

    /** Every setting as "section.name" -> value, sorted. */
    public static Map<String, String> flatten() {
        Map<String, String> out = new TreeMap<>();
        for (Field section : Values.class.getFields()) {
            try {
                Object o = section.get(values);
                if (o instanceof VirusDimensions vd) { // one toggle per dimension
                    if (vd.enabled != null) for (var e : vd.enabled.entrySet()) out.put(section.getName() + "." + e.getKey(), String.valueOf(e.getValue()));
                    continue;
                }
                for (Field f : o.getClass().getFields()) out.put(section.getName() + "." + f.getName(), String.valueOf(f.get(o)));
            } catch (IllegalAccessException ignored) {
            }
        }
        return out;
    }

    /** Sets "section.name" from text. Returns an error message, or null when it worked. */
    public static synchronized String set(String path, String raw) {
        String[] parts = path.split("\\.", 2);
        if (parts.length != 2) return "No such setting: " + path;
        if (parts[0].equals("virusDimensions")) {
            if (values.virusDimensions == null || !values.virusDimensions.enabled.containsKey(parts[1])) return "No such dimension: " + parts[1];
            String r = raw.trim();
            if (!r.equalsIgnoreCase("true") && !r.equalsIgnoreCase("false")) return "'" + raw + "' isn't true or false.";
            values.virusDimensions.enabled.put(parts[1], Boolean.parseBoolean(r));
            revision++;
            save();
            return null;
        }
        try {
            Object section = Values.class.getField(parts[0]).get(values);
            Field f = section.getClass().getField(parts[1]);
            Class<?> t = f.getType();
            String r = raw.trim();
            if (t == boolean.class) {
                if (!r.equalsIgnoreCase("true") && !r.equalsIgnoreCase("false")) return "'" + raw + "' isn't true or false.";
                f.setBoolean(section, Boolean.parseBoolean(r));
            } else if (t == int.class) f.setInt(section, Integer.parseInt(r));
            else if (t == double.class) f.setDouble(section, Double.parseDouble(r));
            else f.set(section, raw);
            revision++;
            save();
            return null;
        } catch (NumberFormatException e) {
            return "'" + raw + "' isn't a number.";
        } catch (NoSuchFieldException e) {
            return "No such setting: " + path;
        } catch (Exception e) {
            return "Couldn't set " + path + ": " + e.getMessage();
        }
    }
}
