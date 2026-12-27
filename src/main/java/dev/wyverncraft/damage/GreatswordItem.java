package dev.wyverncraft.damage;

import dev.wyverncraft.client.SharpnessColors;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Shows its edge under its icon, like the wear of a tool: the points left in the present level. */
public final class GreatswordItem extends Item {
    public GreatswordItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        var edge = Weapons.edge(stack);
        int lost = Weapons.edgeLost(stack);
        return Mth.ceil((float) MAX_BAR_WIDTH * edge.leftInLevel(lost) / edge.points().get(edge.level(lost).ordinal()));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return SharpnessColors.of(Weapons.sharpness(stack));
    }

    /** Losing a point must not lower the weapon and raise it again in the first person. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(before, after);
    }
}
