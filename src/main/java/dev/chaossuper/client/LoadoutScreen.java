package dev.chaossuper.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Pick the three abilities for your three ability keys. Click a slot, then an ability. */
public class LoadoutScreen extends Screen {
    private final Screen parent;
    private int selected;

    public LoadoutScreen(Screen parent) {
        super(Text.literal("Ability loadout"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        var c = ClientConfig.v;
        if (c.abilities == null || c.abilities.length != 3) c.abilities = new int[]{0, 1, 2};
        int cx = width / 2;
        for (int i = 0; i < 3; i++) {
            int slot = i;
            var a = Loadout.slot(i);
            String key = Loadout.KEYS[i].getBoundKeyLocalizedText().getString();
            ButtonWidget b = ButtonWidget.builder(Text.literal("[" + key + "] " + a.title).formatted(i == selected ? Formatting.YELLOW : Formatting.WHITE),
                bb -> { selected = slot; clearAndInit(); }).dimensions(cx - 189 + i * 128, 34, 122, 24).build();
            addDrawableChild(b);
        }
        var all = Loadout.Ability.values();
        for (int i = 0; i < all.length; i++) {
            var a = all[i];
            int col = i % 2, row = i / 2;
            int inSlot = -1;
            for (int s = 0; s < 3; s++) if (Loadout.slot(s) == a) inSlot = s;
            Text label = Text.literal(a.title + (inSlot >= 0 ? "  [" + Loadout.KEYS[inSlot].getBoundKeyLocalizedText().getString() + "]" : ""))
                .formatted(inSlot >= 0 ? Formatting.AQUA : Formatting.WHITE);
            ButtonWidget b = ButtonWidget.builder(label, bb -> {
                int[] ab = c.abilities;
                // picking one that's already in another slot swaps them
                for (int s = 0; s < 3; s++) if (s != selected && ab[s] == a.ordinal()) ab[s] = ab[selected];
                ab[selected] = a.ordinal();
                ClientConfig.save();
                selected = (selected + 1) % 3;
                clearAndInit();
            }).dimensions(cx - 155 + col * 160, 72 + row * 24, 150, 20)
                .tooltip(Tooltip.of(Text.literal(a.title + " (" + a.game + ")\n" + a.desc + (a.hold ? "\nHold the key." : "")))).build();
            addDrawableChild(b);
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), b -> {
            c.abilities = new int[]{0, 1, 2};
            ClientConfig.save();
            clearAndInit();
        }).dimensions(cx - 155, height - 28, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Change keys..."), b -> client.setScreen(
            new net.minecraft.client.gui.screen.option.KeybindsScreen(this, client.options))).dimensions(cx - 50, height - 28, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(cx + 55, height - 28, 100, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ABILITY LOADOUT").formatted(Formatting.GOLD, Formatting.BOLD), width / 2, 10, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Pick a slot, then an ability (hover for details). Tricks are always on.").formatted(Formatting.GRAY),
            width / 2, 21, 0xFFFFFF);
        var a = Loadout.slot(selected);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(a.desc).formatted(Formatting.DARK_AQUA), width / 2, height - 44, 0xFFFFFF);
    }

    @Override
    public void close() {
        ClientConfig.save();
        client.setScreen(parent);
    }
}
