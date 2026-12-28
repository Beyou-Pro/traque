package dev.wyverncraft.client;

import dev.wyverncraft.damage.SharpnessColors;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/** The edge of a weapon as its owner knows it: the equipped one has what the skills reveal, the others only their own. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
record ShownEdge(Edge edge, int lost) {
    private static final int BAR_WIDTH = 13;

    static ShownEdge of(ItemStack weapon) {
        var player = Minecraft.getInstance().player;
        return player != null && Equipment.weapon(player) == weapon ? new ShownEdge(Weapons.edge(player), Weapons.edgeLost(player))
                : new ShownEdge(Weapons.edge(weapon), Weapons.edgeLost(weapon));
    }

    Sharpness level() {
        return edge.level(lost);
    }

    /** What is left of the present level, from 0 to 1. */
    float share() {
        return (float) edge.leftInLevel(lost) / edge.points().get(level().ordinal());
    }

    /** Under the icon, like the wear of a tool. */
    @SubscribeEvent
    static void onRegister(RegisterItemDecorationsEvent event) {
        // Whatever their family and their mod.
        BuiltInRegistries.ITEM.stream().filter(item -> item.components().has(Weapons.EDGE.get())).forEach(weapon ->
                event.register(weapon, (graphics, font, stack, x, y) -> {
                    bar(graphics, of(stack), x + 2, y + 13);
                    return false;
                }));
    }

    private static void bar(GuiGraphics graphics, ShownEdge edge, int x, int y) {
        graphics.fill(RenderType.guiOverlay(), x, y, x + BAR_WIDTH, y + 2, 0xFF000000);
        graphics.fill(RenderType.guiOverlay(), x, y, x + Mth.ceil(BAR_WIDTH * edge.share()), y + 1, 0xFF000000 | SharpnessColors.of(edge.level()));
    }
}
