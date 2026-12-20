package dev.chaossuper.robot;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Small comforts for bots: they patch themselves up with iron from their own inventory when hurt, warn you when
 * they're badly damaged, and say when their engine runs dry.
 */
public final class BotCare {
    private BotCare() {}

    private static final Map<CometBotEntity, Boolean> WARNED = new WeakHashMap<>();
    private static final Map<CometBotEntity, Boolean> DRY = new WeakHashMap<>();

    static void tick(CometBotEntity bot, ServerWorld w) {
        if (bot.age % 40 != 13) return;
        PlayerEntity owner = bot.ownerPlayer();
        float hp = bot.getHealth() / bot.getMaxHealth();
        // self-repair: an iron ingot from its own inventory whenever it's under half health
        if (hp < 0.5f) {
            for (int i = 0; i < bot.supplies.size(); i++) {
                if (bot.supplies.getStack(i).isOf(Items.IRON_INGOT)) {
                    bot.supplies.getStack(i).decrement(1);
                    bot.supplies.markDirty();
                    bot.heal(10f);
                    w.playSound(null, bot.getX(), bot.getY(), bot.getZ(), SoundEvents.ENTITY_IRON_GOLEM_REPAIR, SoundCategory.NEUTRAL, 0.8f, 1.3f);
                    hp = bot.getHealth() / bot.getMaxHealth();
                    break;
                }
            }
        }
        // a warning when it's badly hurt (once, until it's patched up)
        if (hp < 0.25f && !WARNED.containsKey(bot)) {
            WARNED.put(bot, true);
            if (owner instanceof ServerPlayerEntity sp) {
                sp.sendMessage(Text.translatable("message.chaossuper.bots.hurt", bot.getDisplayName(), Math.round(hp * 100)).formatted(Formatting.RED), false);
                sp.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.NEUTRAL, 1f, 0.6f);
            }
        } else if (hp > 0.5f) {
            WARNED.remove(bot);
        }
        // and when its engine runs dry
        boolean dry = BotPower.engine(bot.robotDesign().engine) != null && !BotPower.burning(bot);
        if (dry && !DRY.containsKey(bot) && bot.age > 200) {
            DRY.put(bot, true);
            if (owner instanceof ServerPlayerEntity sp && sp.squaredDistanceTo(bot) < 64 * 64) {
                sp.sendMessage(Text.translatable("message.chaossuper.bots.dry", bot.getDisplayName()).formatted(Formatting.GRAY), true);
            }
        } else if (!dry) {
            DRY.remove(bot);
        }
    }

    private static void serverTick(MinecraftServer s) {
        if (s.getTicks() % 20 != 0) return;
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            if (!MachineForm.isMachine(p)) BotPower.engineFlight(p, false); // no engine flight once you're not a machine
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BotCare::serverTick);
    }
}
