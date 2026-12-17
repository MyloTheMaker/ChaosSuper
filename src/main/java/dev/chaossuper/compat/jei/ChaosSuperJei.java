package dev.chaossuper.compat.jei;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.time.Aging;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** JEI: an "Aging" category showing what time does to each item in a Time Capsule. Optional: only loads with JEI. */
@JeiPlugin
public class ChaosSuperJei implements IModPlugin {
    /** One item going in, what comes out, and whether it's down to chance (several outcomes). */
    public record AgingRecipe(ItemStack input, List<ItemStack> output, boolean chance) {}

    public static final RecipeType<AgingRecipe> AGING = RecipeType.create(ChaosSuper.MOD_ID, "aging", AgingRecipe.class);

    @Override
    public Identifier getPluginUid() {
        return ChaosSuper.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        IDrawable icon = reg.getJeiHelpers().getGuiHelper().createDrawableItemStack(new ItemStack(ModBlocks.TIME_CAPSULE));
        reg.addRecipeCategories(new Category(icon, reg.getJeiHelpers().getGuiHelper().createBlankDrawable(150, 40)));
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        List<AgingRecipe> list = new ArrayList<>();
        for (Item item : Registries.ITEM) {
            ItemStack in = new ItemStack(item);
            if (in.isEmpty()) continue;
            try {
                List<List<ItemStack>> outs = Aging.outcomes(in);
                for (List<ItemStack> o : outs) list.add(new AgingRecipe(in, o, outs.size() > 1));
            } catch (RuntimeException ignored) {
                // an item that can't be aged in isolation: leave it out of the list
            }
        }
        reg.addRecipes(AGING, list);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        reg.addRecipeCatalyst(new ItemStack(ModBlocks.TIME_CAPSULE), AGING);
    }

    static final class Category implements IRecipeCategory<AgingRecipe> {
        private final IDrawable icon, background;

        Category(IDrawable icon, IDrawable background) {
            this.icon = icon;
            this.background = background;
        }

        @SuppressWarnings({"deprecation", "removal"})
        public IDrawable getBackground() {
            return background;
        }

        @Override
        public RecipeType<AgingRecipe> getRecipeType() {
            return AGING;
        }

        @Override
        public Text getTitle() {
            return Text.translatable("jei.chaossuper.aging");
        }

        public int getWidth() {
            return 150;
        }

        public int getHeight() {
            return 40;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, AgingRecipe r, IFocusGroup focuses) {
            b.addSlot(RecipeIngredientRole.INPUT, 4, 4).addItemStack(r.input());
            for (int i = 0; i < r.output().size(); i++) {
                b.addSlot(RecipeIngredientRole.OUTPUT, 64 + (i % 4) * 20, 4 + (i / 4) * 18).addItemStack(r.output().get(i));
            }
        }

        @Override
        public void draw(AgingRecipe r, IRecipeSlotsView slots, DrawContext ctx, double mouseX, double mouseY) {
            var tr = MinecraftClient.getInstance().textRenderer;
            ctx.drawText(tr, Text.literal("\u2192"), 40, 8, 0xFF555555, false);
            ctx.drawText(tr, Text.translatable(r.chance() ? "jei.chaossuper.aging.chance" : "jei.chaossuper.aging.note"), 4, 28, 0xFF666666, false);
        }
    }
}
