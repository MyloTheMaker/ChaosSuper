package dev.chaossuper.client;

import dev.chaossuper.gear.PouchScreenHandler;
import dev.chaossuper.item.Charge;
import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.GemItem;
import dev.chaossuper.item.GemSet;
import dev.chaossuper.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * The Emerald Pouch: a chest-style grid of everything inside, and beside it a checklist of each set (every colour
 * lit if you have it, dim if not, dark red if it's burned out) so you can tell at a glance what you've got.
 */
public class PouchScreen extends HandledScreen<PouchScreenHandler> {
    private static final Identifier TEXTURE = Identifier.ofVanilla("textures/gui/container/generic_54.png");
    private static final int PANEL_W = 124;

    public PouchScreen(PouchScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        backgroundHeight = 114 + PouchScreenHandler.ROWS * 18;
        playerInventoryTitleY = backgroundHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        // make room for the checklist on the right
        x = Math.max(4, (width - backgroundWidth - PANEL_W * 2 - 8) / 2);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        drawMouseoverTooltip(ctx, mouseX, mouseY);
    }

    @Override
    protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
        int rows = PouchScreenHandler.ROWS;
        ctx.drawTexture(TEXTURE, x, y, 0, 0, backgroundWidth, rows * 18 + 17);
        ctx.drawTexture(TEXTURE, x, y + rows * 18 + 17, 0, 126, backgroundWidth, 96);
        checklist(ctx, x + backgroundWidth + 4, y);
    }

    /** What's in the pouch: one row per kind of gem (every set, Sol Emeralds, Time Stones), in two columns. */
    private void checklist(DrawContext ctx, int px, int py) {
        List<ItemStack> in = new ArrayList<>();
        for (int i = 0; i < handler.pouchInv.size(); i++) if (!handler.pouchInv.getStack(i).isEmpty()) in.add(handler.pouchInv.getStack(i));
        int rows = GemSet.values().length + 2, perCol = (rows + 1) / 2;
        int w = PANEL_W * 2 + 4, h = 17 + perCol * 22 + 24;
        ctx.fill(px, py, px + w, py + h, 0xE0101018);
        ctx.drawBorder(px, py, w, h, 0xFF4A4A60);
        ctx.drawTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.pouch.inside", in.size(), PouchScreenHandler.SIZE), px + 5, py + 5, 0xFFE0E0E0);
        int n = 0, top = py + 17;
        for (GemSet set : GemSet.values()) {
            int cx = px + (n / perCol) * (PANEL_W + 4), cy = top + (n % perCol) * 22;
            row(ctx, in, cx, cy, Text.translatable("gui.chaossuper.pouch." + set.id), c -> ModItems.SETS.get(set).get(c), GemItem.Kind.CHAOS, set);
            n++;
        }
        row(ctx, in, px + (n / perCol) * (PANEL_W + 4), top + (n % perCol) * 22, Text.translatable("gui.chaossuper.pouch.sol"), c -> ModItems.SOL.get(c), GemItem.Kind.SOL, null);
        n++;
        row(ctx, in, px + (n / perCol) * (PANEL_W + 4), top + (n % perCol) * 22, Text.translatable("gui.chaossuper.pouch.time"), c -> ModItems.TIME_STONES.get(c), GemItem.Kind.TIME, null);
        // the one-offs: every set's Fractured Emerald, the Master Emerald, the Phantom Ruby
        int ty = top + perCol * 22;
        ctx.drawTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.pouch.other"), px + 5, ty, 0xFFB0B0C0);
        ty += 10;
        int ix = px + 5;
        for (GemSet s : GemSet.values()) {
            icon(ctx, ModItems.FRACTURED.get(s), ix, ty, find(in, st -> st.getItem() == ModItems.FRACTURED.get(s)));
            ix += 16;
        }
        icon(ctx, ModItems.MASTER_EMERALD, ix, ty, find(in, st -> st.isOf(ModItems.MASTER_EMERALD)));
        ix += 16;
        icon(ctx, ModItems.PHANTOM_RUBY, ix, ty, find(in, st -> st.isOf(ModItems.PHANTOM_RUBY)));
    }

    private interface ByColour {
        Item get(EmeraldColor c);
    }

    private int row(DrawContext ctx, List<ItemStack> in, int px, int ty, Text label, ByColour item, GemItem.Kind kind, GemSet set) {
        int have = 0;
        ItemStack[] found = new ItemStack[7];
        for (EmeraldColor c : EmeraldColor.values()) {
            found[c.ordinal()] = find(in, st -> st.getItem() instanceof GemItem g && g.kind == kind && g.color == c && (set == null || g.set == set));
            if (found[c.ordinal()] != null) have++;
        }
        ctx.drawTextWithShadow(textRenderer, label.copy().append(" " + have + "/7"), px + 5, ty, have == 7 ? 0xFF60FF80 : 0xFFB0B0C0);
        ty += 10;
        for (EmeraldColor c : EmeraldColor.values()) icon(ctx, item.get(c), px + 5 + c.ordinal() * 16, ty, found[c.ordinal()]);
        return ty + 12;
    }

    /** A small gem icon: lit if present, dimmed if not, with a red tint if it's burned out. */
    private void icon(DrawContext ctx, Item item, int ix, int iy, ItemStack found) {
        if (item == null) return;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(ix, iy, 0);
        ctx.getMatrices().scale(0.75f, 0.75f, 1f);
        ctx.drawItem(found != null ? found : new ItemStack(item), 0, 0);
        ctx.getMatrices().pop();
        // overlays go above the item (items draw well forward in z)
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 300);
        if (found == null) ctx.fill(ix, iy, ix + 12, iy + 12, 0xC8101018);
        else if (Charge.burnedOut(found)) ctx.fill(ix, iy, ix + 12, iy + 12, 0x90800000);
        else if (Charge.chargeable(found) && Charge.spent(found) > 0) {
            float left = Charge.left(found);
            ctx.fill(ix, iy + 12, ix + Math.max(1, Math.round(12 * left)), iy + 13, 0xFF000000 | Charge.barColor(found));
        }
        ctx.getMatrices().pop();
    }

    private static ItemStack find(List<ItemStack> in, java.util.function.Predicate<ItemStack> test) {
        ItemStack best = null;
        for (ItemStack st : in) {
            if (!test.test(st)) continue;
            // prefer one that still works
            if (best == null || Charge.burnedOut(best) && !Charge.burnedOut(st)) best = st;
        }
        return best;
    }
}
