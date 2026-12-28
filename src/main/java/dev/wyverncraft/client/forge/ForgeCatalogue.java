package dev.wyverncraft.client.forge;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.Carrier;
import dev.wyverncraft.client.rules.SetGrid;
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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** What the left side lists, see {@link ForgeTab}. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class ForgeCatalogue {
    /**
     * @param key   id of the recipe, or number of the slot
     * @param ready whether it can be made right now
     * @param owned whether the player has one already
     */
    record Row(Object key, ItemStack icon, Component name, boolean ready, boolean locked, boolean owned) {}

    /** Names of the lines of what is in no set. They cannot be those of a set, which have a colon. */
    private static final String TALISMANS = "talismans", OTHERS = "others";

    /** How many times this client was sent the recipes. They come last, after the tags and the data maps that they need. */
    private static int recipesRead;

    private final ForgeScreen screen;
    private ForgeTab tab = ForgeTab.WEAPONS;
    /** What the rows were made from, or null before the first time. */
    private Basis basis;
    private List<Row> rows = List.of();
    private List<SetGrid.Line<Row>> grid = List.of();
    /** By set, see {@link #pieces}. */
    private Map<String, List<ItemStack>> pieces = Map.of();
    private Object chosen;

    ForgeCatalogue(ForgeScreen screen) {
        this.screen = screen;
    }

    static Component name(ForgeRecipe recipe) {
        Component name = recipe.icon().getHoverName();
        return recipe.operation() == ForgeOperation.REINFORCE ? Component.translatable("forge.wyverncraft.reinforce", name) : name;
    }

    @SubscribeEvent
    static void onRecipes(RecipesUpdatedEvent event) {
        recipesRead++;
    }

    ForgeTab tab() {
        return tab;
    }

    List<Row> rows() {
        return rows;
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
    List<ItemStack> pieces(String set) {
        return pieces.getOrDefault(set, List.of());
    }

    Object chosen() {
        return chosen;
    }

    void open(ForgeTab tab) {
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
        return chosen instanceof ResourceLocation id ? recipe(id) : null;
    }

    /** Null for one that does not exist, or not any more. */
    @SuppressWarnings("unchecked")
    static RecipeHolder<ForgeRecipe> recipe(ResourceLocation id) {
        return (RecipeHolder<ForgeRecipe>) Minecraft.getInstance().level.getRecipeManager().byKey(id).filter(recipe -> recipe.value() instanceof ForgeRecipe)
                .orElse(null);
    }

    private static List<RecipeHolder<ForgeRecipe>> all() {
        return Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(Forge.RECIPES.get());
    }

    /**
     * To call as often as wanted.
     *
     * @return whether something had changed
     */
    boolean refresh() {
        ForgeMenu menu = screen.getMenu();
        var now = new Basis(tab, screen.searched().toLowerCase(Locale.ROOT), screen.onlyReady(), screen.locked, recipesRead, menu.getItems());
        if (now.isSame(basis)) {
            return false;
        }
        if (basis == null || basis.recipes() != recipesRead) {
            pieces = all().stream().map(RecipeHolder::value).filter(recipe -> recipe.category() == ForgeCategory.ARMOUR && recipe.operation() != ForgeOperation.REINFORCE)
                    .map(ForgeRecipe::result).collect(Collectors.groupingBy(ForgeCatalogue::set));
        }
        basis = now.kept();
        List<Row> found = new ArrayList<>();
        if (tab == ForgeTab.SOCKETS) {
            for (int i = 0; i < menu.slots.size(); i++) {
                ItemStack stack = menu.target(i);
                if (!stack.isEmpty() && !Armour.jewels(stack).isEmpty()) {
                    found.add(new Row(i, stack, stack.getHoverName(), true, false, true));
                }
            }
        } else {
            all().stream().filter(recipe -> recipe.value().category() == tab.category)
                    .sorted(Comparator.<RecipeHolder<ForgeRecipe>, ForgeOperation>comparing(recipe -> recipe.value().operation())
                            .thenComparingInt(recipe -> BuiltInRegistries.ITEM.getId(recipe.value().icon().getItem())).thenComparing(RecipeHolder::id))
                    .forEach(recipe -> {
                        boolean locked = screen.locked.containsKey(recipe.id());
                        ItemStack icon = recipe.value().icon();
                        found.add(new Row(recipe.id(), icon, name(recipe.value()), isReady(recipe), locked,
                                menu.slots.stream().anyMatch(slot -> slot.getItem().is(icon.getItem()))));
                    });
        }
        found.removeIf(row -> !isNamed(row, now.searched()) || tab != ForgeTab.SOCKETS && now.onlyReady() && !row.ready());
        if (tab.isGrid) {
            // What is in no set comes after all the sets.
            found.sort(Comparator.comparing(row -> set(row.icon()).equals(OTHERS)));
        }
        rows = found;
        grid = tab.isGrid ? SetGrid.of(rows.stream().map(row -> new SetGrid.Piece<>(set(row.icon()), column(row.icon()), row)).toList()) : List.of();
        // What was chosen may be gone, or be the last of its kind.
        if ((tab == ForgeTab.SOCKETS ? rows.stream().noneMatch(row -> row.key().equals(chosen)) : recipe() == null)) {
            chosen = rows.isEmpty() ? null : rows.getFirst().key();
        }
        return true;
    }

    /** By its own name, or by that of its set. */
    private boolean isNamed(Row row, String searched) {
        return row.name().getString().toLowerCase(Locale.ROOT).contains(searched)
                || tab.isGrid && setName(set(row.icon())).getString().toLowerCase(Locale.ROOT).contains(searched);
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
