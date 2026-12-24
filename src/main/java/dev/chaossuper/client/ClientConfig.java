package dev.chaossuper.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.chaossuper.ChaosSuper;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Each player's own look-and-feel settings (config/chaossuper-client.json), edited from the ChaosSuper menu. */
public final class ClientConfig {
    private ClientConfig() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path file;
    public static Values v = new Values();

    public static final class Values {
        // look
        public boolean aura = true;
        public float auraOpacity = 0.85f;
        public boolean goldTint = true;
        public boolean hyperRainbow = true;
        public boolean transformOrbit = true;
        public boolean orbitWhileActive = false;
        public boolean screenFlash = true;
        /** Super poses: flying, boosting, running, homing, Chaos Control... */
        public boolean poses = true;
        /** Lean your whole body into the direction you fly. */
        public boolean flightLean = true;
        /** Use the brilliant-cut 3D gem (Emerald.bbmodel) for every gem, not just the Chaos and Dark Chaos Emeralds. */
        public boolean brilliantForAll = false;
        /** Gems show as their 3D model in inventories too, not the flat sprite. */
        public boolean gems3dInInventory = true;
        public boolean timeStopOverlay = true;
        /** Show players' custom form skins. */
        public boolean formSkins = true;
        /** Still tint custom form skins gold (off: they show exactly as drawn). */
        public boolean tintCustomSkins = false;
        // effects
        public boolean windFx = true;
        public boolean speedLines = true;
        public boolean fovKick = true;
        public boolean superVignette = true;
        public boolean impactFrames = true;
        public boolean gemBeams = true;
        public boolean cinematicCamera = true;
        public boolean windStreaks = true;
        public boolean webSwapButtons = false, exoHud = true;
        public int exoBody = -1, exoTrim = -1;
        public String exoSkin = "";
        public boolean festiveSnow = true, classicHud = false, holidayFx = true;
        public int catFur = 0x0E1018, catRim = 0x3CD7FF, catAccent = 0xFF3C9A, catFlags = 15;
        public int auraStyle = 0, auraPose = 0;
        public boolean auraCam = true, auraBars = true, auraSound = true, auraHud = true;
        public boolean windSound = true;
        public boolean soundBarrier = true;
        public boolean cutscenes = true;
        public boolean boostMoves = true, boostGauge = true;
        /** Ability loadout: three slots (Loadout.Ability ordinals). */
        public int[] abilities = {0, 1, 2};
        public boolean loadoutMigrated;
        // HUD layout (hudX < 0: use the corner)
        public float hudX = -1, hudY = -1, hudScale = 1f, hudBackdrop = 0f;
        // fine-tuning
        public float shakeScale = 1f, fovScale = 1f, letterboxScale = 1f, cardScale = 1f, shotScale = 1f, glowScale = 1f;
        public float streakAmount = 1f, streakLength = 1f, barrierSpeed = 1.6f;
        /** 0 white, 1 aura colour, 2 custom. */
        public int streakColorMode = 0, streakColor = 0x9FE7FF;
        /** 0 the moment's colour, 1 white, 2 custom. */
        public int cardColorMode = 0, cardColor = 0xFFD24A;
        /** 0 dark, 1 light, 2 off. */
        public int impactStyle = 0;
        /** Drop Dash: jump, hold jump again in the air, land holding it to rocket off. */
        public boolean dropDash = true;
        /**
         * Where the online animation gallery lives. Point it at any public GitHub repo ("owner/name") and branch that has
         * an index.json (see the "animations" branch of MyloTheMaker/ChaosSuper for the layout). Sharing opens that
         * repo's "Share an animation" issue form.
         */
        /** GitHub: "owner/repo". GitLab: "gitlab:owner/project". */
        public String galleryRepo = "MyloTheMaker/ChaosSuper";
        public String galleryBranch = "animations";
        /**
         * Optional: a full web address for the gallery's index.json on any other free host (GitLab, Codeberg, GitHub
         * Pages, a CDN like jsDelivr...). File paths in the index are relative to it. Empty = use galleryRepo/galleryBranch.
         */
        public String galleryIndexUrl = "";
        /** Optional: the web page Upload opens on such a host (empty = send it straight from the game, below). */
        public String galleryShareUrl = "";
        /** Fetch other players' gallery themes automatically so you hear them. */
        public boolean downloadThemes = true;
        /**
         * Where in-game uploads are sent: a free ntfy.sh topic the gallery's scheduled check reads from, so players
         * never need a GitHub account or to visit GitHub.
         */
        public String galleryUploadUrl = "https://ntfy.sh/chaossuper-gallery-39f953f0ff18";
        public boolean sonicBoom = true;
        public boolean impacts = true;
        public boolean waterFx = true;
        public boolean cameraShake = true;
        /** The 3D-Sonic chase camera (toggle key N). */
        public boolean sonicCamera = false;
        public boolean effectSounds = true;
        // hud
        public boolean hud = true;
        /** 0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right. */
        public int hudCorner = 0;
        public boolean emeraldTracker = true;
        public boolean cooldowns = true;
        // controls
        public boolean dynamicFlight = true;
        public boolean dynamicRunning = true;
        /** Sonic-style momentum (skids, wide turns) for ordinary running too, not just Super and Speedy. */
        public boolean everyoneMomentum = true;
        /** Super themes play at all; and whether you hear other players' themes. */
        public boolean superThemes = true;
        /** Freefall becomes a skydive: face-down pose, steering, dive and arch. */
        public boolean skydiving = true;
        /** Show your spin dash as a peel out (figure-8 legs) instead of a ball. */
        public boolean peelOut = false;
        /** Wall running and wall jumping (outside Super). */
        public boolean wallMoves = true;
        public boolean othersThemes = true;
        /** Form name -> theme ("off" = silence; missing = the default theme). */
        public java.util.Map<String, String> formThemes = new java.util.HashMap<>();
        public boolean waterRunning = true;
        /** Your own cap on the server's speeds (0.2 - 1.0). */
        public float speedScale = 1.0f;
        /** How quickly dynamic flight turns and reaches speed (0.04 - 0.4). */
        public float flightResponsiveness = 0.14f;
        /** What the Chaos Control key does: 0 = time stop, 1 = warp, 3 = Time Warp, 4 = Phantom Ruby. Sneak + key = Chaos Blast. */
        public int chaosControlMode = 0;
    }

    public static void load() {
        file = FabricLoader.getInstance().getConfigDir().resolve("chaossuper-client.json");
        try {
            if (Files.exists(file)) {
                Values loaded = GSON.fromJson(Files.readString(file), Values.class);
                if (loaded != null) v = loaded;
            }
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("[ChaosSuper] client config couldn't be read", e);
        }
        save();
    }

    public static void save() {
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(v));
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("[ChaosSuper] client config couldn't be saved", e);
        }
    }
}
