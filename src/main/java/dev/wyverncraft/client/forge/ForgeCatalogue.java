package dev.wyverncraft.client.forge;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.forge.ForgeMenu;
import dev.wyverncraft.forge.ForgeRecipe;
import dev.wyverncraft.forge.ForgeWork;
import dev.wyverncraft.forge.rules.ForgeCategory;
import dev.wyverncraft.forge.rules.ForgeOperation;
import dev.wyverncraft.forge.rules.ForgeOutcome;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/** What the left side lists: the recipes of one category, or the items of the player that have sockets. */
final class ForgeCatalogue {
    /** One for each category, then the sockets. */
    static final int SOCKETS = ForgeCategory.values().length, TABS = SOCKETS + 1;

    /**
     * @param key   id of the recipe, or number of the slot
     * @param ready whether it can be made right now
     */
    record Row(Object key, ItemStack icon, Component name, boolean ready, boolean locked) {}

    private final ForgeScreen screen;
    private int tab;
    private List<Row> rows = List.of();
    private Object chosen;

    ForgeCatalogue(ForgeScreen screen) {
        this.screen = screen;
    }

    static Component name(int tab) {
        return Component.translatable("forge.wyverncraft.tab." + (tab == SOCKETS ? "sockets" : Names.of(ForgeCategory.values()[tab])));
    }

    static ItemStack icon(int tab) {
        return tab == SOCKETS ? new ItemStack(Items.AMETHYST_CLUSTER) : switch (ForgeCategory.values()[tab]) {
            case WEAPONS -> Wyverncraft.HUNTERS_GREATSWORD.toStack();
            case ARMOUR -> Wyverncraft.WAYFARER_CHESTPLATE.toStack();
            case TALISMANS -> Wyverncraft.HUNTERS_TALISMAN.toStack();
            case JEWELS -> Wyverncraft.JEWELS.getFirst().toStack();
            case UPGRADES -> new ItemStack(Items.ANVIL);
        };
    }

    static Component name(ForgeRecipe recipe) {
        Component name = recipe.icon().getHoverName();
        return recipe.operation() == ForgeOperation.REINFORCE ? Component.translatable("forge.wyverncraft.reinforce", name) : name;
    }

    int tab() {
        return tab;
    }

    List<Row> rows() {
        return rows;
    }

    Object chosen() {
        return chosen;
    }

    void open(int tab) {
        if (this.tab != tab) {
            this.tab = tab;
            chosen = null;
        }
    }

    void choose(Object key) {
        chosen = key;
    }

    /** What is typed tells what is wanted. */
    void chooseShown() {
        if (!rows.isEmpty() && rows.stream().noneMatch(row -> row.key().equals(chosen))) {
            chosen = rows.getFirst().key();
        }
    }

    /** The recipe that is chosen, or null. */
    RecipeHolder<ForgeRecipe> recipe() {
        return chosen instanceof ResourceLocation id ? all().stream().filter(recipe -> recipe.id().equals(id)).findFirst().orElse(null) : null;
    }

    ForgeRecipe find(ResourceLocation id) {
        return all().stream().filter(recipe -> recipe.id().equals(id)).findFirst().map(RecipeHolder::value).orElse(null);
    }

    private static List<RecipeHolder<ForgeRecipe>> all() {
        return Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(Forge.RECIPES.get());
    }

    void refresh() {
        String searched = screen.searched().toLowerCase(Locale.ROOT);
        List<Row> found = new ArrayList<>();
        if (tab == SOCKETS) {
            ForgeMenu menu = screen.getMenu();
            for (int i = 0; i < menu.slots.size(); i++) {
                ItemStack stack = menu.target(i);
                if (!stack.isEmpty() && !Armour.jewels(stack).isEmpty()) {
                    found.add(new Row(i, stack, stack.getHoverName(), true, false));
                }
            }
        } else {
            all().stream().filter(recipe -> recipe.value().category().ordinal() == tab)
                    .sorted(Comparator.<RecipeHolder<ForgeRecipe>>comparingInt(recipe -> recipe.value().operation().ordinal())
                            .thenComparingInt(recipe -> BuiltInRegistries.ITEM.getId(recipe.value().icon().getItem())).thenComparing(RecipeHolder::id))
                    .forEach(recipe -> {
                        boolean locked = screen.locked.containsKey(recipe.id());
                        found.add(new Row(recipe.id(), recipe.value().icon(), name(recipe.value()), !locked && isReady(recipe.value()), locked));
                    });
        }
        found.removeIf(row -> !row.name().getString().toLowerCase(Locale.ROOT).contains(searched) || tab != SOCKETS && screen.onlyReady() && !row.ready());
        rows = found;
        // What was chosen may be gone, or be the last of its kind.
        if ((tab == SOCKETS ? rows.stream().noneMatch(row -> row.key().equals(chosen)) : recipe() == null)) {
            chosen = rows.isEmpty() ? null : rows.getFirst().key();
        }
    }

    /** The slots with an item that this recipe can change. */
    static List<Integer> targets(ForgeMenu menu, ForgeRecipe recipe) {
        return recipe.base().isEmpty() ? List.of(-1)
                : IntStream.range(0, menu.slots.size()).filter(slot -> !menu.target(slot, recipe).isEmpty()).boxed().toList();
    }

    private boolean isReady(ForgeRecipe recipe) {
        ForgeMenu menu = screen.getMenu();
        var materials = recipe.operation() == ForgeOperation.REINFORCE ? Forge.materials() : List.of(Items.AIR);
        return targets(menu, recipe).stream().anyMatch(target -> materials.stream().anyMatch(material -> {
            // A full inventory is no reason to hide what is paid for.
            var outcome = ForgeWork.order(recipe, menu, target, material).outcome();
            return outcome == ForgeOutcome.DONE || outcome == ForgeOutcome.FULL;
        }));
    }
}
