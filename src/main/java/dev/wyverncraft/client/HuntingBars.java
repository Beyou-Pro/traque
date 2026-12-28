package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.content.Supplies;
import dev.wyverncraft.vitals.Recovery;
import dev.wyverncraft.vitals.rules.Vitals;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Health and stamina, in the top left corner. The length of each frame tells its maximum: a meal makes both longer. Under them
 * comes {@link SharpnessBar}, then the time left to the meal, then {@link SkillMarks}.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class HuntingBars {
    static final int LEFT = 8;
    private static final int HEALTH_TOP = 8, HEALTH_HEIGHT = 10, STAMINA_TOP = HEALTH_TOP + HEALTH_HEIGHT + 4, STAMINA_HEIGHT = 5;
    static final int SHARPNESS_TOP = STAMINA_TOP + 11;
    private static final int MEAL_TOP = SHARPNESS_TOP + 14;
    /** For the 150 of a meal. */
    private static final int LONGEST = 126;
    /** Half a boss bar and some air: at a big scale, the middle of the screen comes close to the corner. */
    private static final int KEPT_FOR_BOSSES = 95;

    private static final int FRAME = 0xD0101010, EMPTY = 0xB02A2A2E;
    private static final int HEALTH = 0xFF3FA34D, HEALTH_LIGHT = 0xFF6CCB72, LOW = 0xFFC98A2B, LOW_LIGHT = 0xFFE8B65A;
    private static final int RED = 0xFFB3392F, ABSORPTION = 0xFFF2C94C;
    private static final int READY = 0xFFE0B040, TOO_LOW = 0xFFB04030, WORN = 0xFF4A3426, WORN_LINE = 0xFF6B4A34;
    private static final float LOW_SHARE = 0.3f;
    private static final int TICKS_PER_MINUTE = 1200;

    private HuntingBars() {}

    /** Our bar replaces the hearts. The armour of the game comes down to where they were. */
    @SubscribeEvent
    static void onLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH) && isMortal()) {
            event.setCanceled(true);
        }
    }

    /** Where {@link SkillMarks} begins. */
    static int marksTop(LocalPlayer player) {
        return MEAL_TOP + (Recovery.get(player).mealTicks() > 0 ? 15 : 0);
    }

    private static boolean isMortal() {
        var mode = Minecraft.getInstance().gameMode;
        return mode != null && mode.canHurtPlayer();
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        if (isMortal()) {
            health(graphics, mc.player);
        }
        CombatState state = Combat.get(mc.player);
        if (isMortal() || !Combat.isResting(state)) {
            stamina(graphics, state.stamina(), Skills.handling(mc.player).rollCost());
        }
        int meal = Recovery.get(mc.player).mealTicks();
        if (meal > 0) {
            meal(graphics, mc.player, meal);
        }
    }

    /** Pixels for this much health or stamina. */
    private static int length(GuiGraphics graphics, float amount) {
        int longest = Math.min(LONGEST, graphics.guiWidth() / 2 - KEPT_FOR_BOSSES - LEFT);
        return Mth.ceil(longest * amount / Stamina.MEAL);
    }

    /** Of a bar without meal, the same for the sharpness. */
    static int width(GuiGraphics graphics) {
        return length(graphics, Stamina.BASE);
    }

    private static void health(GuiGraphics graphics, LocalPlayer player) {
        float most = player.getMaxHealth(), health = Math.min(player.getHealth(), most), red = Recovery.get(player).red().amount();
        // Somebody who chose another base for this player still gets a bar that fits.
        int width = length(graphics, Math.min(most, Vitals.BASE_HEALTH + Vitals.MEAL_HEALTH)), bottom = HEALTH_TOP + HEALTH_HEIGHT;
        int filled = Mth.ceil(width * health / most), back = Math.min(width, Mth.ceil(width * (health + red) / most));
        boolean low = health < most * LOW_SHARE;
        graphics.fill(LEFT - 1, HEALTH_TOP - 1, LEFT + width + 1, bottom + 1, FRAME);
        graphics.fill(LEFT, HEALTH_TOP, LEFT + width, bottom, EMPTY);
        graphics.fill(LEFT + filled, HEALTH_TOP, LEFT + back, bottom, RED);
        graphics.fill(LEFT, HEALTH_TOP, LEFT + filled, bottom, low ? LOW : HEALTH);
        graphics.fill(LEFT, HEALTH_TOP, LEFT + filled, HEALTH_TOP + 2, low ? LOW_LIGHT : HEALTH_LIGHT);
        var font = Minecraft.getInstance().font;
        // The last breath is not 0.
        graphics.drawString(font, Mth.ceil(health) + "/" + Mth.ceil(most), LEFT + 3, HEALTH_TOP + 1, 0xFFFFFFFF);
        float absorption = player.getAbsorptionAmount();
        if (absorption > 0) {
            String text = "+" + Mth.ceil(absorption);
            graphics.drawString(font, text, LEFT + width - 2 - font.width(text), HEALTH_TOP + 1, ABSORPTION);
            graphics.fill(LEFT, bottom - 2, LEFT + Math.min(width, Mth.ceil(width * absorption / most)), bottom, ABSORPTION);
        }
    }

    private static void stamina(GuiGraphics graphics, Stamina stamina, float roll) {
        int width = length(graphics, stamina.nominal()), bottom = STAMINA_TOP + STAMINA_HEIGHT;
        int cap = length(graphics, stamina.cap()), filled = length(graphics, stamina.current());
        graphics.fill(LEFT - 1, STAMINA_TOP - 1, LEFT + width + 1, bottom + 1, FRAME);
        graphics.fill(LEFT, STAMINA_TOP, LEFT + cap, bottom, EMPTY);
        graphics.fill(LEFT, STAMINA_TOP, LEFT + filled, bottom, stamina.current() >= roll ? READY : TOO_LOW);
        if (cap < width) {
            // Out of reach until a ration.
            graphics.fill(LEFT + cap, STAMINA_TOP, LEFT + width, bottom, WORN);
            for (int x = LEFT + cap; x < LEFT + width; x += 4) {
                graphics.fill(x, STAMINA_TOP, x + 1, bottom, WORN_LINE);
            }
        }
    }

    private static void meal(GuiGraphics graphics, LocalPlayer player, int ticks) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(LEFT - 1, MEAL_TOP, 0);
        pose.scale(0.75f, 0.75f, 1);
        graphics.renderItem(player, Supplies.CAMP_MEAL.toStack(), 0, 0, 0);
        pose.popPose();
        // Rounded up: the last minute is not 0.
        graphics.drawString(Minecraft.getInstance().font, Component.translatable("hud.wyverncraft.minutes", Mth.positiveCeilDiv(ticks, TICKS_PER_MINUTE)),
                LEFT + 14, MEAL_TOP + 3, 0xFFE8E0D0);
    }
}
