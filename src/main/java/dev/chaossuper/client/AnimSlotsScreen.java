package dev.chaossuper.client;

import dev.chaossuper.sonic.Style;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Every custom animation slot beyond the Super six: moves, events, abilities and emotes. Cycle each slot through the
 * animations in your folder, preview it on yourself, and save to send them to everyone.
 */
public class AnimSlotsScreen extends Screen {
    private static final String[] CATS = {"Moves", "Events", "Abilities", "Emotes"};
    private final Screen parent;
    private static int cat, page;
    private final Map<String, String> picks = new HashMap<>();
    private static final int PER = 9;

    public AnimSlotsScreen(Screen parent) {
        super(Text.literal("Animation slots"));
        this.parent = parent;
        CustomAnims.reload();
        var me = net.minecraft.client.MinecraftClient.getInstance().player;
        for (String s : CustomAnims.ALL) {
            String p = CustomAnims.PICKED.get(s);
            if (p == null && me != null) {
                var c = CustomAnims.forPlayer(me, s);
                if (c != null) p = c.name;
            }
            if (p != null) picks.put(s, p);
        }
    }

    private List<String> slots() {
        List<String> out = new ArrayList<>();
        switch (cat) {
            case 0 -> out.addAll(List.of(AnimPlayer.MOVES));
            case 1 -> { out.addAll(List.of(AnimPlayer.EVENTS)); out.add("swing"); out.add("swing_release"); out.add("suit_fly"); }
            case 2 -> { for (var a : Loadout.Ability.values()) out.add(AnimPlayer.abilitySlot(a)); }
            default -> { for (int i = 1; i <= 8; i++) out.add("emote" + i); out.add("aura"); }
        }
        return out;
    }

    private static String label(String slot) {
        if (slot.startsWith("ab_")) {
            for (var a : Loadout.Ability.values()) if (AnimPlayer.abilitySlot(a).equals(slot)) return a.title;
        }
        if (slot.equals("aura")) return "Aura pose";
        if (slot.equals("swing")) return "Swinging";
        if (slot.equals("suit_fly")) return "Suit flight";
        if (slot.equals("swing_release")) return "Swing let-go";
        if (slot.startsWith("emote")) return "Emote " + slot.substring(5);
        return Character.toUpperCase(slot.charAt(0)) + slot.substring(1);
    }

    @Override
    protected void init() {
        int left = width / 2 - 100, y = 30;
        for (int i = 0; i < CATS.length; i++) {
            int c = i;
            addDrawableChild(ButtonWidget.builder(Text.literal(CATS[i]).formatted(i == cat ? Formatting.YELLOW : Formatting.WHITE), b -> { cat = c; page = 0; clearAndInit(); })
                .dimensions(left + i * 66 - 30, y, 62, 20).build());
        }
        List<String> slots = slots();
        int pages = Math.max(1, (slots.size() + PER - 1) / PER);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < PER; i++) {
            int idx = page * PER + i;
            if (idx >= slots.size()) break;
            String slot = slots.get(idx);
            List<CustomAnims.Clip> options = CustomAnims.LOCAL.getOrDefault(slot, List.of());
            String cur = picks.get(slot);
            int row = y + 26 + i * 22;
            String shown = cur == null ? "default" : (cur.startsWith(slot + ".") ? cur.substring(slot.length() + 1) : cur) + (BuiltinAnims.NAMES.contains(cur) ? " *" : "");
            addDrawableChild(ButtonWidget.builder(Text.literal(label(slot) + ": " + shown).formatted(cur == null ? Formatting.GRAY : Formatting.AQUA), b -> {
                // next animation (or back to default)
                int at = -1;
                for (int k = 0; k < options.size(); k++) if (options.get(k).name.equals(cur)) at = k;
                if (at + 1 >= options.size()) picks.remove(slot); else picks.put(slot, options.get(at + 1).name);
                if (picks.containsKey(slot)) { CustomAnims.PICKED.put(slot, picks.get(slot)); AnimPlayer.preview = slot; AnimPlayer.previewAt = System.currentTimeMillis(); }
                clearAndInit();
            }).dimensions(left - 30, row, 196, 20).tooltip(Tooltip.of(Text.literal("Slot \"" + slot + "\": name animations \"" + slot + ".something\" to offer them only here. "
                + options.size() + " in your folder fit."))).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("▶"), b -> {
                if (!picks.containsKey(slot)) return;
                CustomAnims.PICKED.put(slot, picks.get(slot));
                AnimPlayer.preview = slot;
                AnimPlayer.previewAt = System.currentTimeMillis();
            }).dimensions(left + 170, row, 20, 20).tooltip(Tooltip.of(Text.literal("Preview on yourself"))).build());
        }
        int by = height - 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page = Math.max(0, page - 1); clearAndInit(); }).dimensions(left - 30, by - 24, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page = Math.min(pages - 1, page + 1); clearAndInit(); }).dimensions(left - 6, by - 24, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Open folder"), b -> {
            CustomAnims.writeGuide();
            net.minecraft.util.Util.getOperatingSystem().open(CustomAnims.folder().toFile());
        }).dimensions(left + 20, by - 24, 80, 20).tooltip(Tooltip.of(Text.literal("Your animations folder (with ANIMATION_SLOTS.txt: every slot and feature)."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), b -> { CustomAnims.reload(); clearAndInit(); }).dimensions(left + 104, by - 24, 62, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Save").formatted(Formatting.GREEN), b -> save()).dimensions(left - 30, by, 96, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close()).dimensions(left + 70, by, 96, 20).build());
    }

    private void save() {
        var me = client.player;
        for (String s : CustomAnims.ALL) {
            if (List.of(CustomAnims.SLOTS).contains(s)) continue; // the Super six are saved from the Style screen
            String n = picks.get(s);
            CustomAnims.Clip c = n == null ? null : CustomAnims.local(s, n);
            String had = CustomAnims.PICKED.get(s);
            var mine = me == null ? null : CustomAnims.REMOTE.getOrDefault(me.getId(), Map.of()).get(s);
            if (c == null && mine == null && had == null) continue;
            String json = c == null ? "" : c.toJson();
            if (json.length() > 24000) json = "";
            ClientPlayNetworking.send(new Style.AnimPayload(0, s, json));
            if (me != null) {
                var map = CustomAnims.REMOTE.computeIfAbsent(me.getId(), k -> new HashMap<>());
                if (c == null) map.remove(s); else map.put(s, c);
            }
            if (c == null) CustomAnims.PICKED.remove(s); else CustomAnims.PICKED.put(s, c.name);
        }
        close();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ANIMATION SLOTS").formatted(Formatting.GOLD, Formatting.BOLD), width / 2, 12, 0xFFFFFF);
        if (!CustomAnims.lastError.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(CustomAnims.lastError).formatted(Formatting.RED), width / 2, height - 60, 0xFFFFFF);
        // you, previewing
        int px = width / 2 + 150;
        ctx.fill(px - 45, 56, px + 45, 210, 0x66000000);
        if (client.player != null) InventoryScreen.drawEntity(ctx, px - 45, 56, px + 45, 210, 50, 0.0625f, mx, my, client.player);
    }

    @Override
    public void close() {
        AnimPlayer.preview = null;
        client.setScreen(parent);
    }
}
