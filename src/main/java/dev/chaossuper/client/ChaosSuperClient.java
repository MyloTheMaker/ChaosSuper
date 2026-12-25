package dev.chaossuper.client;

import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.net.Net;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class ChaosSuperClient implements ClientModInitializer {
    private static KeyBinding superKey, chaosKey, homingKey, menuKey, levelKey, sonicCamKey, abilityKey, timeBackKey, timeForwardKey;

    public static List<KeyBinding> keys() {
        return List.of(superKey, chaosKey, homingKey, menuKey, MachineClient.key, MachineClient.menuKey, MachineClient.boostKey, MachineClient.timelineKey);
    }

    /** The natural line of time, oldest first. Side eras count as the step they branch from. */
    private static final int[] NATURAL = {dev.chaossuper.time.TimeTravel.DAWN_ERA, dev.chaossuper.time.TimeTravel.PRIMORDIAL_ERA,
        dev.chaossuper.time.TimeTravel.PAST_ERA, dev.chaossuper.time.TimeTravel.PRESENT_ERA, dev.chaossuper.time.TimeTravel.FUTURE_ERA};

    private static int naturalStep(int era) {
        for (int i = 0; i < NATURAL.length; i++) if (NATURAL[i] == era) return i;
        return switch (era) {
            case dev.chaossuper.time.TimeTravel.KINGDOM_ERA -> 2;
            case dev.chaossuper.time.TimeTravel.VOLCANIC_ERA -> 1;
            case dev.chaossuper.time.TimeTravel.SHATTERED_ERA, dev.chaossuper.time.TimeTravel.NIGHTFALL_ERA -> 3;
            case -1 -> 3;
            default -> 4; // the other Futures
        };
    }

    /** Quick keys: one step along the natural timeline, back or forward (the usual time-travel rules apply). */
    private static void timeStep(MinecraftClient mc, int dir) {
        if (mc.world == null || mc.player == null) return;
        int cur = dev.chaossuper.time.TimeTravel.eraOf(mc.world.getRegistryKey());
        if (dev.chaossuper.multiverse.Shatterverse.isShardEra(cur)) { // a shard's own timeline
            int t = dev.chaossuper.multiverse.Shatterverse.timeOfEra(cur) + dir;
            if (t < 0 || t > 2) mc.player.sendMessage(Text.literal(dir < 0 ? "There's no further back to go." : "There's no further forward to go.").formatted(Formatting.GRAY), true);
            else ClientPlayNetworking.send(new dev.chaossuper.time.TimeTravel.TimeJumpPayload(cur + dir));
            return;
        }
        int now = naturalStep(cur);
        int to = now + dir;
        if (to < 0 || to >= NATURAL.length) {
            mc.player.sendMessage(Text.literal(dir < 0 ? "There's no further back to go." : "There's no further forward to go.").formatted(Formatting.GRAY), true);
            return;
        }
        ClientPlayNetworking.send(new dev.chaossuper.time.TimeTravel.TimeJumpPayload(NATURAL[to]));
    }

    private static void openStyle(int tab, int preview, int variant) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.send(() -> {
            StyleScreen screen = new StyleScreen(null, tab);
            if (variant == dev.chaossuper.sonic.Style.CUSTOM && preview > 0) { // your first custom animation for that slot
                String slot = CustomAnims.SLOTS[preview - 1];
                var list = CustomAnims.LOCAL.getOrDefault(slot, java.util.List.of());
                if (!list.isEmpty()) CustomAnims.PICKED.put(slot, list.get(0).name);
                StyleScreen.set(new int[]{0, 6, 7, 8, 9, 10, 5}[preview], variant);
            } else if (variant >= 0 && preview > 0) StyleScreen.set(new int[]{0, 6, 7, 8, 9, 10, 5}[preview], variant);
            if (variant >= 0 && preview == 0) StyleScreen.set(1, variant); // the Look tab: try a trail
            mc.setScreen(screen);
            if (preview > 0) { StyleClient.previewAnim = preview; StyleClient.previewStart = StyleClient.ticks(); }
        });
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper." + name, InputUtil.Type.KEYSYM, code, "key.categories.chaossuper"));
    }

    @Override
    public void onInitializeClient() {
        dev.chaossuper.client.ModelCompat.init();
        ClientConfig.load();
        superKey = key("transform", GLFW.GLFW_KEY_H);
        chaosKey = key("chaos_control", GLFW.GLFW_KEY_Z);
        homingKey = key("homing", GLFW.GLFW_KEY_UNKNOWN); // the Homing Attack is an ability slot now (B by default)
        menuKey = key("menu", GLFW.GLFW_KEY_J);
        levelKey = key("level_select", GLFW.GLFW_KEY_L);
        sonicCamKey = key("sonic_camera", GLFW.GLFW_KEY_M);
        abilityKey = key("form_ability", GLFW.GLFW_KEY_GRAVE_ACCENT);
        timeBackKey = key("time_back", GLFW.GLFW_KEY_LEFT_BRACKET);
        timeForwardKey = key("time_forward", GLFW.GLFW_KEY_RIGHT_BRACKET);
        MachineClient.key = key("machine", GLFW.GLFW_KEY_G);
        MachineClient.menuKey = key("machine_menu", GLFW.GLFW_KEY_K);
        MachineClient.boostKey = key("machine_boost", GLFW.GLFW_KEY_R);
        MachineClient.timelineKey = key("timeline", GLFW.GLFW_KEY_Y);
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.robot.Bodies.BodyListPayload.ID, (p, ctx) -> ctx.client().setScreen(new BodiesScreen(p)));
        // robot bodies and remote piloting
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.robot.RobotNet.MachinePayload.ID, (p, ctx) -> MachineClient.receive(p));
        net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry.registerCloudRenderer(dev.chaossuper.space.Space.SPACE, ctx -> {}); // no clouds in space
        net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry.registerDimensionEffects(
            dev.chaossuper.ChaosSuper.id("future"), new FutureEffects());
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.sonic.Themes.ThemePayload.ID, (p, ctx) -> ThemeClient.receive(p));
        ClientTickEvents.END_CLIENT_TICK.register(ThemeClient::tick);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> ThemeClient.sendPrefs());
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.sonic.Skid.SkidStatePayload.ID, (p, ctx) -> {
            if ((p.flags() & dev.chaossuper.sonic.Skid.SKIDDING) != 0) ClientState.SKIDDING.add(p.entityId());
            else ClientState.SKIDDING.remove(p.entityId());
            if ((p.flags() & dev.chaossuper.sonic.Skid.SKYDIVING) != 0) ClientState.SKYDIVING.add(p.entityId());
            else ClientState.SKYDIVING.remove(p.entityId());
            int wall = (p.flags() & dev.chaossuper.sonic.Skid.WALL_LEFT) != 0 ? -1 : (p.flags() & dev.chaossuper.sonic.Skid.WALL_RIGHT) != 0 ? 1 : 0;
            if (wall != 0) ClientState.WALL_RUN.put(p.entityId(), wall);
            else ClientState.WALL_RUN.remove(p.entityId());
            if ((p.flags() & dev.chaossuper.sonic.Skid.PEEL_OUT) != 0) ClientState.PEEL_OUT.add(p.entityId());
            else ClientState.PEEL_OUT.remove(p.entityId());
        });
        ClientTickEvents.END_CLIENT_TICK.register(SuperMovement::otherSkids);
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.robot.RobotNet.HackPayload.ID, (p, ctx) -> HackClient.onStart(p));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.robot.RobotNet.HackResultPayload.ID, (p, ctx) -> HackClient.onResult(p));
        ClientTickEvents.START_CLIENT_TICK.register(HackClient::tick);
        Tooltips.init();
        HudRenderCallback.EVENT.register(HackClient::hud);
        HudRenderCallback.EVENT.register(TimeWarpClient::hud);
        HudRenderCallback.EVENT.register(RobotHud::hud);
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.sonic.EmeraldRadar.RadarPayload.ID, (p, ctx) -> RobotHud.radar(p));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.sonic.GemScan.ScanPayload.ID, (p, ctx) -> RobotHud.scan(p));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.robot.BotPower.GaugePayload.ID, (p, ctx) -> RobotHud.gauge(p));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.robot.Bodies.SwitchPayload.ID, (p, ctx) -> SwitchCam.start(p.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.time.Timeline.StatePayload.ID, (p, ctx) -> TimelineScreen.receive(p));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.time.TimeTravel.TimeWarpPayload.ID, (p, ctx) -> TimeWarpClient.onStart(p));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.robot.RobotNet.SignalPayload.ID, (p, ctx) -> MachineClient.onSignal(p));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.robot.RobotNet.PilotStatePayload.ID, (p, ctx) -> PilotClient.onState(p.botId()));
        dev.chaossuper.robot.RobotWorkshopBlock.selfDesign = MachineClient::selfNbt;
        ClientTickEvents.END_CLIENT_TICK.register(MachineClient::tick);
        ClientTickEvents.END_CLIENT_TICK.register(PilotClient::tick);
        HudRenderCallback.EVENT.register(PilotClient::hud);
        HudRenderCallback.EVENT.register(MachineClient::hud);

        for (Block b : ModBlocks.CUTOUT) BlockRenderLayerMap.INSTANCE.putBlock(b, RenderLayer.getCutout());
        // Fluid Metal: water's shapes, tinted steel
        net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry.INSTANCE.register(dev.chaossuper.artifact.MetalFluid.STILL,
            dev.chaossuper.artifact.MetalFluid.FLOWING, new net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler(
                net.minecraft.util.Identifier.ofVanilla("block/water_still"), net.minecraft.util.Identifier.ofVanilla("block/water_flow"), 0xFF8E98AC));
        BlockRenderLayerMap.INSTANCE.putFluids(RenderLayer.getTranslucent(), dev.chaossuper.artifact.MetalFluid.STILL, dev.chaossuper.artifact.MetalFluid.FLOWING);

        ClientPlayNetworking.registerGlobalReceiver(Net.FormPayload.ID, (p, ctx) -> ClientState.onForm(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.ActionPayload.ID, (p, ctx) -> {
            if (p.action() == Net.ACTION_REVERT) RevertBurst.start(p.entityId());
            ClientState.onAction(p);
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.PersonalityPayload.ID, (p, ctx) -> ClientState.onPersonality(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.PersonalityOfPayload.ID, (p, ctx) -> ClientState.onPersonalityOf(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.WarpViewPayload.ID, (p, ctx) -> WarpViewClient.receive(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.FormSkinPayload.ID, (p, ctx) -> FormSkinsClient.receive(p));
        // the Zone Compass's needle (like a lodestone compass)
        net.minecraft.client.item.ModelPredicateProviderRegistry.register(dev.chaossuper.item.ModItems.ZONE_COMPASS, net.minecraft.util.Identifier.ofVanilla("angle"),
            new net.minecraft.client.item.CompassAnglePredicateProvider((world, stack, entity) -> {
                var t = stack.get(net.minecraft.component.DataComponentTypes.LODESTONE_TRACKER);
                return t == null ? null : t.target().orElse(null);
            }));
        dev.chaossuper.gear.GuideBookItem.openScreen = player -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new GuideScreen());
        dev.chaossuper.item.QuizBookItem.openScreen = player -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new QuizScreen());
        RevertBurst.register();
        TrueSwirl.register();
        ClientParts.init();
        PoseTracker.register();
        dev.chaossuper.robot.RobotWorkshopBlock.openScreen = (pos, design) ->
            net.minecraft.client.MinecraftClient.getInstance().setScreen(new RobotWorkshopScreen(pos, design));
        net.minecraft.client.gui.screen.ingame.HandledScreens.register(dev.chaossuper.gear.PouchScreenHandler.TYPE, PouchScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(Net.TeamPayload.ID, (p, ctx) -> TeamFx.start(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.FormChoicesPayload.ID, (p, ctx) -> ctx.client().setScreen(new FormWheelScreen(p)));
        TeamFx.register();
        ClientPlayNetworking.registerGlobalReceiver(Net.MovePayload.ID, (p, ctx) -> ClientState.move = p);
        ClientPlayNetworking.registerGlobalReceiver(Net.TimeStopPayload.ID, (p, ctx) -> ClientState.onTimeStop(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.CooldownPayload.ID, (p, ctx) -> ClientState.onCooldown(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.ConfigDataPayload.ID, (p, ctx) -> ServerConfigScreen.receive(p.keys(), p.values()));
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
            HoloMapRenderer.clear();
            GrindClient.clear();
            MimicClient.clear();
            ClientState.clear();
            WarpViewClient.clear();
            FormSkinsClient.clear();
            MachineClient.clear();
            PilotClient.clear();
            HackClient.clear();
            ClientState.SKIDDING.clear();
            ClientState.SKYDIVING.clear();
            ThemeClient.clear();
        });

        ClientTickEvents.START_CLIENT_TICK.register(GravityFrames.local(SuperMovement::tick)::accept);
        ClientTickEvents.START_CLIENT_TICK.register(GravityFrames.local(SpinDashClient::tick)::accept);
        ClientTickEvents.START_CLIENT_TICK.register(GravityFrames.local(GearClient::tick)::accept);
        ClientTickEvents.START_CLIENT_TICK.register(GravityFrames.local(BoardClient::tick)::accept);
        ClientTickEvents.START_CLIENT_TICK.register(GravityFrames.local(ShieldClient::tick)::accept);
        ClientTickEvents.END_CLIENT_TICK.register(BoardClient::track);
        ClientTickEvents.START_CLIENT_TICK.register(mc -> dev.chaossuper.sonic.SnowboardEntity.clientJump = mc.player != null
            && mc.player.getVehicle() instanceof dev.chaossuper.sonic.SnowboardEntity && mc.options.jumpKey.isPressed());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ClientState.ticks++;
            WarpViewClient.tick(mc);
            boolean connected = mc.player != null && ClientPlayNetworking.canSend(Net.TogglePayload.ID);
            while (menuKey.wasPressed()) mc.setScreen(new ChaosMenuScreen(mc.currentScreen));
            while (levelKey.wasPressed()) mc.setScreen(new LevelSelectScreen(mc.currentScreen));
            if (!ClientConfig.v.loadoutMigrated) { // old saves had homing on B and the camera on N: free them for the ability slots
                ClientConfig.v.loadoutMigrated = true;
                for (KeyBinding k : new KeyBinding[]{homingKey, sonicCamKey}) for (KeyBinding s : Loadout.KEYS)
                    if (s != null && k.equals(s) && k.getBoundKeyTranslationKey().equals(s.getBoundKeyTranslationKey()))
                        k.setBoundKey(k == sonicCamKey ? InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_M) : InputUtil.UNKNOWN_KEY);
                KeyBinding.updateKeysByCode();
                mc.options.write();
                ClientConfig.save();
            }
            while (sonicCamKey.wasPressed()) SonicCam.toggle();
            while (timeBackKey.wasPressed()) if (connected) timeStep(mc, -1);
            while (timeForwardKey.wasPressed()) if (connected) timeStep(mc, 1);
            while (superKey.wasPressed()) if (connected) ClientPlayNetworking.send(new Net.TogglePayload());
            while (chaosKey.wasPressed()) {
                if (!connected) continue;
                // a Mimic sneaking: pick a made-up identity instead
                if (mc.player.isSneaking() && ClientState.chosenPersonality == dev.chaossuper.personality.Personality.MIMIC) {
                    mc.setScreen(new MimicScreen());
                    continue;
                }
                boolean blast = mc.player.isSneaking();
                int m = ClientConfig.v.chaosControlMode;
                int mode = blast ? 2 : (m == 1 || m == 3 || m == 4 ? m : 0);
                if (mode == 1 || mode == 3) SuperMovement.lock(4);
                ClientPlayNetworking.send(new Net.ChaosControlPayload(mode));
            }
            while (abilityKey.wasPressed()) {
                if (connected && ClientPlayNetworking.canSend(dev.chaossuper.power.FormAbilities.UsePayload.ID))
                    ClientPlayNetworking.send(new dev.chaossuper.power.FormAbilities.UsePayload());
            }
            while (homingKey.wasPressed()) {
                if (!connected) continue;
                SuperMovement.lock(22);
                ClientPlayNetworking.send(new Net.HomingPayload());
            }
        });

        HudRenderCallback.EVENT.register(dev.chaossuper.client.fx.SonicFx::speedLines);
        HudRenderCallback.EVENT.register(SuperHud::render);
        ClientTickEvents.END_CLIENT_TICK.register(dev.chaossuper.client.fx.SonicFx::tick);
        var fxParticles = net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance();
        fxParticles.register(dev.chaossuper.ModParticles.WIND, sprites -> (type, world, x, y, z, vx, vy, vz) -> {
            var p = new dev.chaossuper.client.fx.WindParticle(world, x, y, z, vx, vy, vz);
            p.pick(sprites);
            return p;
        });
        fxParticles.register(dev.chaossuper.ModParticles.SPRAY, sprites -> (type, world, x, y, z, vx, vy, vz) -> {
            var p = new dev.chaossuper.client.fx.SprayParticle(world, x, y, z, vx, vy, vz, false);
            p.pick(sprites);
            return p;
        });
        fxParticles.register(dev.chaossuper.ModParticles.MIST, sprites -> (type, world, x, y, z, vx, vy, vz) -> {
            var p = new dev.chaossuper.client.fx.SprayParticle(world, x, y, z, vx, vy, vz, true);
            p.pick(sprites);
            return p;
        });
        fxParticles.register(dev.chaossuper.ModParticles.SHOCKWAVE, sprites -> (type, world, x, y, z, vx, vy, vz) -> {
            var p = new dev.chaossuper.client.fx.RingParticle(world, x, y, z, vx, vy, vz);
            p.pick(sprites);
            return p;
        });
        dev.chaossuper.client.model.GemModels.register();
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(ModBlocks.PEDESTAL_ENTITY, PedestalRenderer::new);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(ModBlocks.METAL_SHELL_ENTITY, MetalShellRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback.EVENT.register(ctx ->
            ctx.register(dev.chaossuper.ChaosSuper.id("metalized"), net.minecraft.client.render.VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
                prog -> MetalShellRenderer.SHADER = prog));
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(ModBlocks.WARP_RING_ENTITY, WarpRingRenderer::new);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(ModBlocks.RAIL_POST_ENTITY, RailRenderer::new);
        GrindClient.init();
        MimicClient.init();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(GravityClient::tick);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(GravityFrames.local(DropDash::tick)::accept);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(ParadoxTrail::tick);
        StyleClient.init();
        // /chaosstyle [tab] [preview]: opens the Style menu (handy for testing and the CI screenshots)
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(GravityDebug::tick);
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, reg) -> d.register(
            net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("chaosgravdebug").executes(c -> { GravityDebug.on = !GravityDebug.on; return 1; })));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, reg) -> d.register(
            net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("chaosstyle")
                .executes(c -> { openStyle(0, 0, -1); return 1; })
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("trail").executes(c -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    mc.send(() -> {
                        StyleScreen st = new StyleScreen(null, 0);
                        if (StyleClient.editing.trailSpec().isEmpty())
                            StyleClient.editing = StyleClient.editing.withTrailSpec("t=0;c=ff2a2a,ffd21a,3a7bff;m=1;s=16;w=4;d=2;h=1;p=2;n=0;v=1");
                        mc.setScreen(new TrailEditorScreen(st));
                    });
                    return 1;
                }))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("colour").executes(c -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    mc.send(() -> mc.setScreen(new ColorPickerScreen(new StyleScreen(null, 0), "Aura colour", 0xFF3AE0, true, v -> {})));
                    return 1;
                }))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("presets").executes(c -> { openPresets(false, false, false); return 1; })
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("save").executes(c -> { openPresets(true, false, false); return 1; }))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("online").executes(c -> { openPresets(false, true, false); return 1; }))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("upload").executes(c -> { openPresets(false, false, true); return 1; })))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("themes").executes(c -> { openThemes(false, false); return 1; })
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("upload").executes(c -> { openThemes(true, false); return 1; }))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("listen").executes(c -> { openThemes(false, true); return 1; })))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("gallery").executes(c -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    mc.send(() -> { GalleryScreen.autoPreview = true; mc.setScreen(new GalleryScreen(new StyleScreen(null, 1))); });
                    return 1;
                }).then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("upload").executes(c -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    mc.send(() -> { GalleryScreen.autoUpload = true; mc.setScreen(new GalleryScreen(new StyleScreen(null, 1))); });
                    return 1;
                })))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("template").executes(c -> {
                    try {
                        var out = CustomAnims.exportTemplate();
                        c.getSource().sendFeedback(Text.literal("Template saved: " + out));
                    } catch (Exception e) {
                        c.getSource().sendError(Text.literal("Couldn't save the template: " + e.getMessage()));
                    }
                    return 1;
                }))
                .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("tab", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 4))
                    .executes(c -> { openStyle(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "tab"), 0, -1); return 1; })
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("preview", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 6))
                        .executes(c -> { openStyle(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "tab"),
                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "preview"), -1); return 1; })
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("variant", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 99))
                            .executes(c -> { openStyle(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "tab"),
                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "preview"),
                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "variant")); return 1; }))))));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(StyleClient::tick);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.boss.MirrorDouble.TYPE, MirrorDoubleRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.multiverse.ShardEcho.TYPE, ShardEchoRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.hero.Wardens.TYPE, WardenRenderer::new);
        Cinematics.register();
        dev.chaossuper.client.fx.Visuals.register();
        LevelClient.register();
        SkyClient.register();
        Cutscenes.register();
        BoostClient.register();
        AnimPlayer.register();
        AuraClient.register();
        SwingClient.register();
        ExoClient.register();
        AssemblyFx.register();
        SuitSkinClient.register();
        IncursionClient.register();
        UniverseClient.register();
        SonicExtras.register();
        WorldUploadClient.register();
        ManiaClient.register();
        HolidayClient.register();
        CatClient.register();
        HabitatClient.register();
        MagicClient.register();
        InfoHud.register();
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, reg) -> d.register(
            net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("infohud").executes(c -> { InfoHud.on = !InfoHud.on; return 1; })));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, reg) -> d.register(
            net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("wiki").executes(c -> {
                var mc = net.minecraft.client.MinecraftClient.getInstance();
                mc.send(() -> mc.setScreen(new GuideScreen()));
                return 1;
            })));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, reg) -> d.register(
            net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("habitat").executes(c -> {
                var mc = net.minecraft.client.MinecraftClient.getInstance();
                mc.send(() -> mc.setScreen(new HabitatScreen()));
                return 1;
            })));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, reg) -> d.register(
            net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("catform").executes(c -> {
                var mc = net.minecraft.client.MinecraftClient.getInstance();
                mc.send(() -> mc.setScreen(new CatFormScreen()));
                return 1;
            })));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, reg) -> d.register(
            net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("classichud").executes(c -> { ManiaClient.toggle(); return 1; })));
        dev.chaossuper.exo.SuitStation.opener = () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new SuitStationScreen());
        ClientTickEvents.START_CLIENT_TICK.register(GravityFrames.local(BoostClient::tick)::accept);
        dev.chaossuper.client.fx.WindFx.register();
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(ModBlocks.RING_PICKUP_ENTITY, RingPickupRenderer::new);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(ModBlocks.HOLOMAP_ENTITY, HoloMapRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.holo.HoloMap.DataPayload.ID, (p, ctx) -> HoloMapRenderer.receive(p));
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.time.BranchBlock.SetupPayload.ID, (p, ctx) ->
            ctx.client().setScreen(new BranchSetupScreen(p.pos(), p.name())));
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(HoloMapRenderer::drawAll);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.sonic.Sonic.SNOWBOARD, SnowboardRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(MotobugModel.LAYER, MotobugModel::getTexturedModelData);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.sonic.Sonic.MOTOBUG, MotobugRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(DroneModel.LAYER, DroneModel::getTexturedModelData);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.movie.Movie.DRONE, DroneRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(RobotModel.LAYER, RobotModel::getTexturedModelData);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.movie.Movie.CHROME_COMET, RobotRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.movie.Movie.COMET_BOT, RobotRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.movie.Movie.PORTAL_RING, PortalRingRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.robot.Emp.GRENADE,
            net.minecraft.client.render.entity.FlyingItemEntityRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.chaossuper.gear.Gear.RING_BOMB,
            net.minecraft.client.render.entity.FlyingItemEntityRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(dev.chaossuper.artifact.MetalVirus.SkinPayload.ID, (p, ctx) -> {
            if (p.progress() < 0) MetalSkinFeature.PROGRESS.remove(p.entityId());
            else MetalSkinFeature.PROGRESS.put(p.entityId(), p.progress());
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> MetalSkinFeature.PROGRESS.clear());
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer pr) {
                helper.register(new MetalSkinFeature(pr));
                helper.register(new RobotBodyFeature(pr));
                helper.register(new SuperAuraFeature(pr));
                helper.register(new SnowboardFeature(pr));
                helper.register(new SuitSkinClient.Feature(pr));
                helper.register(new CatClient.Feature(pr));
            }
        });
    }

    private static void openPresets(boolean save, boolean online, boolean upload) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.send(() -> {
            PresetScreen.autoSave = save;
            PresetScreen.autoOnline = online;
            PresetScreen.autoUpload = upload;
            mc.setScreen(new PresetScreen(new StyleScreen(null, 0)));
        });
    }

    private static void openThemes(boolean upload, boolean listen) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.send(() -> {
            ThemeGalleryScreen.autoUpload = upload;
            ThemeGalleryScreen.autoListen = listen;
            mc.setScreen(new ThemeGalleryScreen(new StyleScreen(null, 4)));
        });
    }

}
