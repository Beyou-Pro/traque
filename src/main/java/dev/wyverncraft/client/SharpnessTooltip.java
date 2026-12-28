package dev.wyverncraft.client;

import com.mojang.datafixers.util.Either;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.SharpnessColors;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

/** The whole edge of a weapon, right under the line that names its level. The part already lost is dark. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class SharpnessTooltip {
    /** Translation key of the line above. */
    static final String LINE = "tooltip.wyverncraft.sharpness";

    private static final int WIDTH = 100, HEIGHT = 5, BELOW = 4;

    private record Bar(Edge edge, int left) implements TooltipComponent {}

    private SharpnessTooltip() {}

    @SubscribeEvent
    static void onRegister(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(Bar.class, Drawn::new);
    }

    @SubscribeEvent
    static void onTooltip(RenderTooltipEvent.GatherComponents event) {
        if (!WeaponFamilies.isWeapon(event.getItemStack())) {
            return;
        }
        var lines = event.getTooltipElements();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).left().filter(SharpnessTooltip::isOurLine).isPresent()) {
                ShownEdge shown = ShownEdge.of(event.getItemStack());
                lines.add(i + 1, Either.right(new Bar(shown.edge(), shown.edge().left(shown.lost()))));
                return;
            }
        }
    }

    private static boolean isOurLine(FormattedText text) {
        return text instanceof Component line && line.getContents() instanceof TranslatableContents words && words.getKey().equals(LINE);
    }

    private record Drawn(Bar bar) implements ClientTooltipComponent {
        @Override
        public int getHeight() {
            return HEIGHT + 2 + BELOW;
        }

        @Override
        public int getWidth(Font font) {
            return WIDTH + 2;
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            int max = bar.edge.max(), before = 0;
            graphics.fill(x, y, x + WIDTH + 2, y + HEIGHT + 2, 0xFF000000);
            for (int i = 0; i < bar.edge.points().size(); i++) {
                int after = before + bar.edge.points().get(i);
                if (after > before) {
                    int color = SharpnessColors.of(Sharpness.values()[i]);
                    int from = at(x, before, max), to = at(x, after, max) - (after < max ? 1 : 0);
                    int kept = Math.clamp(at(x, bar.left, max), from, to);
                    graphics.fill(from, y + 1, to, y + 1 + HEIGHT, 0xFF000000 | SharpnessColors.shade(color, 0.25f));
                    graphics.fill(from, y + 1, kept, y + 1 + HEIGHT, 0xFF000000 | color);
                }
                before = after;
            }
        }

        private static int at(int x, int points, int max) {
            return x + 1 + Math.round((float) WIDTH * points / max);
        }
    }
}
