package dev.wyverncraft.client.forge;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.Carrier;
import dev.wyverncraft.client.rules.SetGrid;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.HunterArmour;
import dev.wyverncraft.content.Jewels;
import dev.wyverncraft.content.Talismans;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.equipment.Place;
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
     * @param owned whether the player has one already
     */
    record Row(Object key, ItemStack icon, Component name, boolean ready, boolean locked, boolean owned) {}

    /** Names of the lines of what is in no set. They cannot be those of a set, which have a colon. */
    private static final String TALISMANS = "talismans", OTHERS = "others";

    private final ForgeScreen screen;
    private int tab;
    private List<Row> rows = List.of();
    private List<SetGrid.Line<Row>> grid = List.of();
    private Object chosen;

    ForgeCatalogue(ForgeScreen screen) {
        this.screen = screen;
    }

    static Component name(int tab) {
        return Component.translatable("forge.wyverncraft.tab." + (tab == SOCKETS ? "sockets" : Names.of(ForgeCategory.values()[tab])));
    }

    static ItemStack icon(int tab) {
        return tab == SOCKETS ? new ItemStack(Items.AMETHYST_CLUSTER) : switch (ForgeCategory.values()[tab]) {
            case WEAPONS -> Greatswords.HUNTERS_GREATSWORD.toStack();
            case ARMOUR -> HunterArmour.WAYFARER_CHESTPLATE.toStack();
            case TALISMANS -> Talismans.HUNTERS_TALISMAN.toStack();
            case JEWELS -> Jewels.JEWELS.getFirst().toStack();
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

    /** Whether this tab shows sets side by side instead of a list of names. */
    boolean isGrid() {
        return tab == ForgeCategory.ARMOUR.ordinal() || tab == ForgeCategory.UPGRADES.ordinal();
    }

    List<SetGrid.Line<Row>> grid() {
        return grid;
    }

    static Component setName(String set) {
        return set.equals(TALISMANS) || set.equals(OTHERS) ? Component.translatable("forge.wyverncraft." + set) : Armour.setName(set);
    }

    /** The set this item is worn with, or the name of what is in none. */
    static String set(ItemStack stack) {
        var piece = Armour.piece(stack);
        return Place.of(stack) == Place.TALISMAN ? TALISMANS : piece == null || Armour.carrier(stack) != Carrier.ARMOUR ? OTHERS : piece.set().orElse(OTHERS);
    }

    static boolean isSet(String set) {
        return !set.equals(TALISMANS) && !set.equals(OTHERS);
    }

    /** From head to foot, with the belt where it is worn. */
    private static int column(ItemStack stack) {
        return !isSet(set(stack)) ? -1 : Place.of(stack) == Place.BELT ? 2
                : switch (Minecraft.getInstance().player.getEquipmentSlotForItem(stack)) {
                    case HEAD -> 0;
                    case CHEST -> 1;
                    case LEGS -> 3;
                    case FEET -> 4;
                    default -> -1;
                };
    }

    /** The pieces that make this set, as they leave the forge. */
    static List<ItemStack> pieces(String set) {
        return all().stream().map(RecipeHolder::value).filter(recipe -> recipe.category() == ForgeCategory.ARMOUR && recipe.operation() != ForgeOperation.REINFORCE)
                .map(ForgeRecipe::result).filter(stack -> set(stack).equals(set)).toList();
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
                    found.add(new Row(i, stack, stack.getHoverName(), true, false, true));
                }
            }
        } else {
            all().stream().filter(recipe -> recipe.value().category().ordinal() == tab)
                    .sorted(Comparator.<RecipeHolder<ForgeRecipe>>comparingInt(recipe -> recipe.value().operation().ordinal())
                            .thenComparingInt(recipe -> BuiltInRegistries.ITEM.getId(recipe.value().icon().getItem())).thenComparing(RecipeHolder::id))
                    .forEach(recipe -> {
                        boolean locked = screen.locked.containsKey(recipe.id());
                        ItemStack icon = recipe.value().icon();
                        found.add(new Row(recipe.id(), icon, name(recipe.value()), isReady(recipe), locked,
                                screen.getMenu().slots.stream().anyMatch(slot -> slot.getItem().is(icon.getItem()))));
                    });
        }
        found.removeIf(row -> !isNamed(row, searched) || tab != SOCKETS && screen.onlyReady() && !row.ready());
        if (isGrid()) {
            // What is in no set comes after all the sets.
            found.sort(Comparator.comparing(row -> set(row.icon()).equals(OTHERS)));
        }
        rows = found;
        grid = isGrid() ? SetGrid.of(rows.stream().map(row -> new SetGrid.Piece<>(set(row.icon()), column(row.icon()), row)).toList()) : List.of();
        // What was chosen may be gone, or be the last of its kind.
        if ((tab == SOCKETS ? rows.stream().noneMatch(row -> row.key().equals(chosen)) : recipe() == null)) {
            chosen = rows.isEmpty() ? null : rows.getFirst().key();
        }
    }

    /** By its own name, or by that of its set. */
    private boolean isNamed(Row row, String searched) {
        return row.name().getString().toLowerCase(Locale.ROOT).contains(searched)
                || isGrid() && setName(set(row.icon())).getString().toLowerCase(Locale.ROOT).contains(searched);
    }

    /** The slots with an item that this recipe can change. */
    static List<Integer> targets(ForgeMenu menu, ForgeRecipe recipe) {
        return recipe.base().isEmpty() ? List.of(-1)
                : IntStream.range(0, menu.slots.size()).filter(slot -> !menu.target(slot, recipe).isEmpty()).boxed().toList();
    }

    boolean isReady(RecipeHolder<ForgeRecipe> holder) {
        if (screen.locked.containsKey(holder.id())) {
            return false;
        }
        ForgeRecipe recipe = holder.value();
        ForgeMenu menu = screen.getMenu();
        var materials = recipe.operation() == ForgeOperation.REINFORCE ? Forge.materials() : List.of(Items.AIR);
        return targets(menu, recipe).stream().anyMatch(target -> materials.stream().anyMatch(material -> {
            // A full inventory is no reason to hide what is paid for.
            var outcome = ForgeWork.order(recipe, menu, target, material).outcome();
            return outcome == ForgeOutcome.DONE || outcome == ForgeOutcome.FULL;
        }));
    }
}
