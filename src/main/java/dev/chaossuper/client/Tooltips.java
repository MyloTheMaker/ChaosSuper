package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Hover help: any ChaosSuper item with a "tooltip.chaossuper.<id>" line says what it does (hold Shift to read it). */
public final class Tooltips {
    private Tooltips() {}

    public static void init() {
        ItemTooltipCallback.EVENT.register((stack, ctx, type, lines) -> {
            var id = Registries.ITEM.getId(stack.getItem());
            if (!id.getNamespace().equals(ChaosSuper.MOD_ID)) return;
            String key = "tooltip.chaossuper." + id.getPath();
            if (!I18n.hasTranslation(key)) return;
            if (!net.minecraft.client.gui.screen.Screen.hasShiftDown()) {
                lines.add(Text.literal("Hold Shift for info").formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
                return;
            }
            for (String line : I18n.translate(key).split("\\n"))
                lines.add(Text.literal(line).formatted(Formatting.GRAY));
        });
    }
}
