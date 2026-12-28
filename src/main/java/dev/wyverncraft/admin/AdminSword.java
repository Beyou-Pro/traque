package dev.wyverncraft.admin;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.folk.Townsfolk;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** For those who run the server: held like any sword of the game, it kills in one blow whatever creature it touches. */
public final class AdminSword extends SwordItem {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);
    public static final DeferredItem<Item> ITEM = ITEMS.registerItem("admin_sword", AdminSword::new, new Properties().rarity(Rarity.EPIC)
            .attributes(createAttributes(Tiers.DIAMOND, 3, -2.4F))
            .component(DataComponents.UNBREAKABLE, new Unbreakable(false))
            .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));

    private AdminSword(Properties properties) {
        super(Tiers.DIAMOND, properties);
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(ITEM);
            }
        });
    }

    /**
     * Both sides. Players, dummies and the people of the hub only get the blow of an ordinary sword.
     *
     * @return whether the game must not strike by itself
     */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        if (!((entity instanceof PartEntity<?> part ? part.getParent() : entity) instanceof Mob mob) || mob instanceof Townsfolk) {
            return false;
        }
        if (player instanceof ServerPlayer admin && mob.isAlive()) {
            if (admin.hasPermissions(Commands.LEVEL_GAMEMASTERS)) {
                kill(admin, mob);
            } else {
                admin.displayClientMessage(Component.translatable("message.wyverncraft.operators_only"), true);
            }
        }
        return true;
    }

    /** Like /kill, which nothing resists, but in the name of the player: they get what the creature drops and the hunt is theirs. */
    private static void kill(ServerPlayer admin, Mob mob) {
        mob.hurt(admin.damageSources().source(DamageTypes.GENERIC_KILL, admin), Float.MAX_VALUE);
        mob.level().playSound(null, admin.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, admin.getSoundSource());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wyverncraft.admin_sword.help").withStyle(ChatFormatting.GRAY));
    }
}
