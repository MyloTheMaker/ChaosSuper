package dev.chaossuper;

import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.command.SuperCommands;
import dev.chaossuper.compat.Compat;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import dev.chaossuper.power.Abilities;
import dev.chaossuper.power.SuperForms;
import dev.chaossuper.power.TimeStop;
import dev.chaossuper.world.OreGen;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** ChaosSuper: the Chaos Emeralds, the Master Emerald, Super and Hyper forms, Chaos Control and some Sonic-flavoured blocks. */
public class ChaosSuper implements ModInitializer {
    public static final String MOD_ID = "chaossuper";
    public static final Logger LOGGER = LoggerFactory.getLogger("ChaosSuper");

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    /** Grants one of the code-triggered advancements (criterion "go"). */
    public static void grant(net.minecraft.server.network.ServerPlayerEntity p, String name) {
        if (p.getServer() == null) return;
        net.minecraft.advancement.AdvancementEntry a = p.getServer().getAdvancementLoader().get(id(name));
        if (a != null) p.getAdvancementTracker().grantCriterion(a, "go");
    }

    @Override
    public void onInitialize() {
        Config.init();
        ModEffects.init();
        ModParticles.init();
        dev.chaossuper.artifact.MetalFluid.register();
        ModBlocks.init();
        dev.chaossuper.item.Charge.init();
        ModItems.init();
        dev.chaossuper.sonic.Sonic.init();
        dev.chaossuper.sonic.Showcase.init();
        dev.chaossuper.sonic.Comfort.init();
        dev.chaossuper.sonic.Style.init();
        dev.chaossuper.gear.KnightBladeItem.init();
        dev.chaossuper.skin.FormSkins.init();
        dev.chaossuper.sonic.Sfx.init();
        dev.chaossuper.sonic.Themes.init();
        Net.init();
        dev.chaossuper.sonic.Skid.init();
        dev.chaossuper.time.TimeTravel.init();
        dev.chaossuper.power.StoneTheft.init();
        dev.chaossuper.holo.HoloMap.init();
        SuperForms.init();
        dev.chaossuper.power.MasterCharge.init();
        dev.chaossuper.power.EmeraldPower.init();
        dev.chaossuper.gear.PouchScreenHandler.init();
        Abilities.init();
        TimeStop.init();
        dev.chaossuper.power.TimeControlLink.init();
        OreGen.init();
        SuperCommands.init();
        Compat.init();
        dev.chaossuper.personality.Personalities.init();
        dev.chaossuper.power.TeamSuper.init();
        dev.chaossuper.item.TrueEmeralds.init();
        // last: its death handler must run after the ones that can cancel a death (1-Up, Super invulnerability)
        dev.chaossuper.movie.Movie.init();
        dev.chaossuper.robot.RobotWorkshop.init();
        dev.chaossuper.robot.CustomParts.init();
        dev.chaossuper.sonic.Shields.init();
        dev.chaossuper.level.Acts.init();
        dev.chaossuper.sonic.SafeWarp.init();
        dev.chaossuper.personality.Mimic.init();
        dev.chaossuper.boss.MirrorDouble.init();
        dev.chaossuper.multiverse.Shatterverse.init();
        dev.chaossuper.hero.HeroMoments.init();
        dev.chaossuper.artifact.NewGems.init();
        dev.chaossuper.artifact.VirusWar.init();
        dev.chaossuper.level.Levels.init();
        dev.chaossuper.eggman.EggTech.init();
        dev.chaossuper.level.SkyProjector.init();
        dev.chaossuper.block.RingPickupBlock.init();
        dev.chaossuper.sonic.BoostMoves.init();
        dev.chaossuper.sonic.AuraFarm.init();
        dev.chaossuper.gear.WebLine.init();
        dev.chaossuper.exo.ExoSuit.init();
        dev.chaossuper.exo.SuitSkins.init();
        dev.chaossuper.multiverse.Incursion.init();
        dev.chaossuper.multiverse.Universes.init();
        dev.chaossuper.multiverse.IncursionAnchor.init();
        dev.chaossuper.multiverse.WorldUpload.init();
        dev.chaossuper.festive.Festive.init();
        dev.chaossuper.festive.Christmas.init();
        dev.chaossuper.festive.Holidays.init();
        dev.chaossuper.oc.CatForm.init();
        dev.chaossuper.habitat.Habitats.init();
        dev.chaossuper.magic.IceMagic.init();
        dev.chaossuper.winter.Winter.init();
        dev.chaossuper.sonic.BlueSpheres.init();
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> dev.chaossuper.multiverse.Incursion.refresh(p));
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((h, snd, srv) -> srv.execute(() -> dev.chaossuper.multiverse.Incursion.refresh(h.player)));
        dev.chaossuper.exo.ExtraPowers.init();
        dev.chaossuper.sonic.MoreAbilities.init();
        dev.chaossuper.power.FormAbilities.init();
        dev.chaossuper.artifact.MetalVirus.init();
        dev.chaossuper.artifact.VirusEvolution.init();
        dev.chaossuper.space.GravityCore.init();
        dev.chaossuper.space.Space.init();
        dev.chaossuper.story.Story.init();
        dev.chaossuper.space.GravityLink.init();
        dev.chaossuper.artifact.VirusBuilds.init();
        dev.chaossuper.level.GrindNet.init();
        dev.chaossuper.gear.Gear.init();
        LOGGER.info("[ChaosSuper] The servers are the seven Chaos. Ready.");
    }
}
