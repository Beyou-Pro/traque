package dev.wyverncraft.hub.folk;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.hub.social.ArmWrestling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Comparator;
import java.util.function.Supplier;

/** Our own roles, registered like those of any other mod. */
public final class Roles {
    private static final int FORGE_WITHIN = 6;

    private static final DeferredRegister<TownRole> ROLES = DeferredRegister.create(TownRole.REGISTRY, Wyverncraft.ID);
    private static final DeferredRegister.Items EGGS = DeferredRegister.createItems(Wyverncraft.ID);
    /** Those of every mod. */
    public static final Registry<TownRole> ALL = ROLES.makeRegistry(builder -> {});

    public static final DeferredHolder<TownRole, TownRole> SMITH = role("smith", 0x6B4A2F, 0x2B2B2E, () -> new TownRole(Roles::openForge));
    public static final DeferredHolder<TownRole, TownRole> MERCHANT = role("merchant", 0x2F5D50, 0xD9A860, TownRole::trader);
    public static final DeferredHolder<TownRole, TownRole> COOK = role("cook", 0xE8E0D0, 0xB23A32, () -> new TownRole(CookMenu::open));
    public static final DeferredHolder<TownRole, TownRole> ANGLER = role("angler", 0xD8BE7A, 0x3A6A8C, TownRole::trader);
    public static final DeferredHolder<TownRole, TownRole> CHAMPION = role("champion", 0xC98A5E, 0x7A2430, () -> new TownRole(ArmWrestling::challenge));

    private Roles() {}

    static void register(IEventBus modBus) {
        ROLES.register(modBus);
        EGGS.register(modBus);
    }

    private static DeferredHolder<TownRole, TownRole> role(String name, int shell, int spots, Supplier<TownRole> what) {
        DeferredHolder<TownRole, TownRole> role = ROLES.register(name, what);
        TownRole.egg(EGGS, role, shell, spots);
        return role;
    }

    /** Only one that the hunter reaches too, or else its menu would close at once. */
    private static void openForge(ServerPlayer hunter, Townsfolk smith) {
        BlockPos here = smith.blockPosition();
        var level = smith.level();
        BlockPos.betweenClosedStream(here.offset(-FORGE_WITHIN, -FORGE_WITHIN, -FORGE_WITHIN), here.offset(FORGE_WITHIN, FORGE_WITHIN, FORGE_WITHIN))
                .filter(pos -> pos.distSqr(here) <= FORGE_WITHIN * FORGE_WITHIN && level.getBlockState(pos).is(Forge.BLOCK.get())
                        && hunter.canInteractWithBlock(pos, Townsfolk.LEEWAY))
                .map(BlockPos::immutable).min(Comparator.comparingDouble(pos -> pos.distSqr(here)))
                .ifPresentOrElse(pos -> hunter.openMenu(level.getBlockState(pos).getMenuProvider(level, pos)),
                        () -> hunter.displayClientMessage(Component.translatable("message.wyverncraft.no_forge"), true));
    }
}
