package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.api.WeaponFamily;
import dev.wyverncraft.api.client.RegisterWeaponLooksEvent;
import dev.wyverncraft.api.client.WeaponLook;
import dev.wyverncraft.api.client.WeaponLook.Motion;
import dev.wyverncraft.api.client.WeaponLook.Pose;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** The look of each family of weapons, that of the greatswords filling what another one leaves out. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class WeaponLooks {
    private static final Map<WeaponFamily, WeaponLook> LOOKS = new HashMap<>();

    /** Every pose, the place on the back, and all the moves. From the end of a move into the next charge: 5 ticks. */
    private static final WeaponLook GREATSWORD = new WeaponLook()
            .pose(Pose.DRAW, ours("draw")).pose(Pose.SHEATHE, ours("sheathe"))
            .pose(Pose.IDLE, ours("idle")).pose(Pose.WALK, ours("walk"))
            .pose(Pose.GUARD, ours("guard")).pose(Pose.GUARD_HIT, ours("guard_hit"))
            .pose(Pose.DOWNED, ours("downed"))
            // The weapon on the back is under the hunter, who lies a little higher and on one side.
            .pose(Pose.DOWNED_ON_BACK, ours("downed_on_back"))
            // Shared with tools/make_animations.py, so that drawing starts exactly where the weapon hangs.
            .onBack(0.5f, 6.5f, 4.6f, 34, 2.2f)
            .move("charge", ours("charge"), 5).move("cleave", ours("cleave"), 2)
            .move("heavy_charge", ours("charge_heavy"), 5).move("heavy_cleave", ours("cleave_heavy"), 2)
            .move("last_charge", ours("charge_fall"), 5).move("mountainfall", ours("cleave_fall"), 2).shake("mountainfall", 1.6f)
            .move("sweep", ours("sweep"), 3).move("tackle", ours("tackle"), 3).move("late_tackle", ours("tackle"), 3).move("bound", ours("bound"), 3)
            // The blade is behind after a tackle.
            .linger("tackle", "heavy_charge", 8).linger("late_tackle", "last_charge", 8)
            .move("upswing_charge", ours("charge_upswing"), 4).move("upswing", ours("upswing"), 2)
            .move("kick", ours("kick"), 2);

    private WeaponLooks() {}

    private static ResourceLocation ours(String animation) {
        return Wyverncraft.id("great_sword_" + animation);
    }

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ModLoader.postEvent(new RegisterWeaponLooksEvent(LOOKS)));
    }

    @SubscribeEvent
    static void onRegister(RegisterWeaponLooksEvent event) {
        event.register(Greatswords.FAMILY, GREATSWORD);
    }

    /** Never null: without a weapon, or for a family that nobody described, that of a greatsword. */
    static WeaponLook of(Player player) {
        return LOOKS.getOrDefault(WeaponFamilies.of(Equipment.weapon(player)), GREATSWORD);
    }

    static ResourceLocation pose(Player player, Pose pose) {
        var own = of(player).pose(pose);
        return own != null ? own : GREATSWORD.pose(pose);
    }

    static Motion move(Player player, CombatState state) {
        var own = of(player).move(state.move());
        return own != null ? own : GREATSWORD.move(state.isCharging() ? "charge" : "sweep");
    }

    static WeaponLook.Place onBack(Player player) {
        return Objects.requireNonNullElseGet(of(player).onBack(), GREATSWORD::onBack);
    }
}
