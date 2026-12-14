package dev.chaossuper.sonic;

import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Put the snowboard down where you're looking; right-click it to ride. */
public class SnowboardItem extends Item {
    public SnowboardItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        World world = ctx.getWorld();
        if (world.isClient) return ActionResult.SUCCESS;
        Vec3d hit = ctx.getHitPos();
        float yaw = ctx.getPlayer() != null ? ctx.getPlayer().getYaw() : 0f;
        SnowboardEntity b = SnowboardEntity.place(world, ctx.getBlockPos(), hit.x, hit.y + 0.05, hit.z, yaw);
        if (!world.isSpaceEmpty(b, b.getBoundingBox())) return ActionResult.FAIL;
        world.spawnEntity(b);
        b.serverPlaced((ServerWorld) world);
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().creativeMode) ctx.getStack().decrement(1);
        return ActionResult.CONSUME;
    }
}
