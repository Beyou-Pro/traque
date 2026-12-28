package dev.wyverncraft.client.forge;

import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * The hunter with something else on. It is in no world and on no server: only the forge knows it, to draw it and to add up what it wears with the
 * same rules as for anybody. The hunter's own equipment is never touched.
 */
final class Mannequin extends RemotePlayer {
    private static final List<EquipmentSlot> ARMOUR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final float DEGREES_PER_PIXEL = 2;
    /** How many blocks have to fit, for the weapon on the back and for what it is turned to. */
    private static final float TALL = 2.3f, WIDE = 1.65f;

    private final LocalPlayer hunter;
    private float turn = -25;

    Mannequin(LocalPlayer hunter) {
        super(hunter.clientLevel, hunter.getGameProfile());
        this.hunter = hunter;
        setMainArm(hunter.getMainArm());
    }

    static boolean canWear(ItemStack stack, Player player) {
        return !stack.isEmpty() && (Place.of(stack) != null || ARMOUR.contains(player.getEquipmentSlotForItem(stack)));
    }

    /** What the hunter wears, with these instead of what is at the same places. */
    void dress(List<ItemStack> tried) {
        ARMOUR.forEach(slot -> setItemSlot(slot, hunter.getItemBySlot(slot).copy()));
        for (Place place : Place.values()) {
            Equipment.of(this).set(place, Equipment.of(hunter).get(place).copy());
        }
        for (ItemStack stack : tried) {
            Place place = Place.of(stack);
            if (place != null) {
                Equipment.of(this).set(place, stack.copy());
            } else if (canWear(stack, hunter)) {
                setItemSlot(hunter.getEquipmentSlotForItem(stack), stack.copy());
            }
        }
        tickCount++;
    }

    void turn(double pixels) {
        turn -= (float) pixels * DEGREES_PER_PIXEL;
    }

    void draw(GuiGraphics graphics, int left, int top, int right, int bottom) {
        yBodyRot = yHeadRot = 180 + turn;
        yBodyRotO = yHeadRotO = yBodyRot;
        setYRot(yBodyRot);
        graphics.enableScissor(left, top, right, bottom);
        graphics.pose().pushPose();
        // So that no part of it goes behind the panel.
        graphics.pose().translate(0, 0, 100);
        InventoryScreen.renderEntityInInventory(graphics, (left + right) / 2f, (top + bottom) / 2f, Math.min((bottom - top) / TALL, (right - left) / WIDE),
                new Vector3f(0, getBbHeight() / 2, 0), new Quaternionf().rotateZ((float) Math.PI), null, this);
        graphics.pose().popPose();
        graphics.disableScissor();
    }

    @Override
    public boolean isModelPartShown(PlayerModelPart part) {
        return hunter.isModelPartShown(part);
    }

    /** Only asked for its name, which it does not show. */
    @Override
    public boolean isInvisibleTo(Player player) {
        return true;
    }
}
