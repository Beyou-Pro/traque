package dev.traque;

import com.mojang.logging.LogUtils;
import dev.traque.combat.Swing;
import dev.traque.combat.rules.CombatState;
import dev.traque.dummy.TrainingDummies;
import dev.traque.net.TraqueNetwork;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

import java.util.function.Supplier;

@Mod(Traque.ID)
public final class Traque {
    public static final String ID = "traque";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    public static final DeferredItem<Item> HUNTERS_GREATSWORD =
            ITEMS.registerSimpleItem("hunters_greatsword", new Item.Properties().stacksTo(1));

    /** Not saved, so leaving the game always puts the weapon away. */
    public static final Supplier<AttachmentType<CombatState>> COMBAT =
            ATTACHMENTS.register("combat", () -> AttachmentType.builder(() -> CombatState.INITIAL).build());

    /** Flat unit vector of the last roll, zero before the first one. Not saved. */
    public static final Supplier<AttachmentType<Vec3>> ROLL_DIRECTION =
            ATTACHMENTS.register("roll_direction", () -> AttachmentType.builder(() -> Vec3.ZERO).build());

    /** The last attack. Not saved. */
    public static final Supplier<AttachmentType<Swing>> SWING =
            ATTACHMENTS.register("swing", () -> AttachmentType.builder(() -> new Swing(0)).build());

    public Traque(IEventBus modBus) {
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        TrainingDummies.register(modBus);
        modBus.addListener(TraqueNetwork::register);
        modBus.addListener(Traque::fillCreativeTabs);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(HUNTERS_GREATSWORD);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
