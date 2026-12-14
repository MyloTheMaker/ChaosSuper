package dev.chaossuper.client;

import dev.chaossuper.net.Net;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Op-only: every server setting, grouped by section. Click a true/false to flip it; click a number to edit it below. */
public class ServerConfigScreen extends Screen {
    private static final List<String> KEYS = new ArrayList<>();
    private static final List<String> VALUES = new ArrayList<>();
    private static final int PER_PAGE = 8;

    private final Screen parent;
    private boolean requested;
    private String section;
    private int page;
    private String selected;
    private TextFieldWidget field;

    public ServerConfigScreen(Screen parent) {
        super(Text.literal("ChaosSuper - Server Settings"));
        this.parent = parent;
    }

    public static void receive(List<String> keys, List<String> values) {
        KEYS.clear();
        KEYS.addAll(keys);
        VALUES.clear();
        VALUES.addAll(values);
        if (MinecraftClient.getInstance().currentScreen instanceof ServerConfigScreen s) s.clearAndInit();
    }

    @Override
    protected void init() {
        if (!requested) {
            ClientPlayNetworking.send(new Net.ConfigRequestPayload());
            requested = true;
        }
        int cx = width / 2;
        Set<String> sections = new LinkedHashSet<>();
        for (String k : KEYS) sections.add(k.substring(0, k.indexOf('.')));
        if (section == null && !sections.isEmpty()) section = sections.iterator().next();
        int sx = cx - 200, sy = 22;
        for (String s : sections) {
            int w = textRenderer.getWidth(s) + 12;
            if (sx + w > cx + 200) { sx = cx - 200; sy += 22; }
            final String sec = s;
            addDrawableChild(ButtonWidget.builder(Text.literal(s).formatted(s.equals(section) ? Formatting.GOLD : Formatting.WHITE),
                b -> { section = sec; page = 0; selected = null; clearAndInit(); }).dimensions(sx, sy, w, 20).build());
            sx += w + 2;
        }
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < KEYS.size(); i++) if (KEYS.get(i).startsWith(section + ".")) shown.add(i);
        int pages = Math.max(1, (shown.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        int y = sy + 28;
        for (int j = page * PER_PAGE; j < Math.min(shown.size(), (page + 1) * PER_PAGE); j++) {
            int i = shown.get(j);
            String key = KEYS.get(i), val = VALUES.get(i);
            boolean bool = val.equals("true") || val.equals("false");
            Formatting vc = bool ? (val.equals("true") ? Formatting.GREEN : Formatting.RED) : Formatting.AQUA;
            Text label = Text.literal(key.substring(key.indexOf('.') + 1) + " = ").formatted(Formatting.GRAY).append(Text.literal(val).formatted(vc));
            addDrawableChild(ButtonWidget.builder(label, b -> {
                if (bool) ClientPlayNetworking.send(new Net.ConfigSetPayload(key, val.equals("true") ? "false" : "true"));
                else { selected = key; clearAndInit(); }
            }).dimensions(cx - 160, y, 320, 18).build());
            y += 20;
        }
        if (selected != null) {
            field = new TextFieldWidget(textRenderer, cx - 160, height - 76, 250, 20, Text.literal("value"));
            int idx = KEYS.indexOf(selected);
            if (idx >= 0) field.setText(VALUES.get(idx));
            addDrawableChild(field);
            addDrawableChild(ButtonWidget.builder(Text.literal("Set").formatted(Formatting.GREEN),
                b -> ClientPlayNetworking.send(new Net.ConfigSetPayload(selected, field.getText()))).dimensions(cx + 96, height - 76, 64, 20).build());
        }
        if (pages > 1) {
            final int pc = pages;
            addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { if (page > 0) { page--; clearAndInit(); } }).dimensions(cx - 160, height - 52, 40, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal((page + 1) + "/" + pages), b -> {}).dimensions(cx - 20, height - 52, 40, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { if (page < pc - 1) { page++; clearAndInit(); } }).dimensions(cx + 120, height - 52, 40, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(cx - 100, height - 26, 200, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, getTitle(), width / 2, 8, 0xFFFFD23C);
        if (KEYS.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Asking the server... (operators only)"), width / 2, height / 2, 0xFFAAAAAA);
        }
        if (selected != null) {
            ctx.drawTextWithShadow(textRenderer, Text.literal("Editing " + selected).formatted(Formatting.YELLOW), width / 2 - 160, height - 88, 0xFFFFFF55);
        }
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }
}
