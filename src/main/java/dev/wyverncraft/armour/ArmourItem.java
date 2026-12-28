package dev.wyverncraft.armour;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** A piece for one of the four armour slots of the game. Its worth is in its component. */
public final class ArmourItem extends ArmorItem {
    /** Its boxes are in the bones {@code <shape>_<part of the body>} of the geometry of its set. */
    public final String shape;
    /** Of the whole set. */
    public final Look look;

    public ArmourItem(Type type, String shape, Look look, Properties properties) {
        super(Armour.MATERIAL, type, properties);
        this.shape = shape;
        this.look = look;
    }

    /** What the armour of the game is worth means nothing here. */
    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        return ItemAttributeModifiers.EMPTY;
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        return look.texture();
    }
}
