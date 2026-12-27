package dev.wyverncraft.forge;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.forge.rules.ForgeCategory;
import dev.wyverncraft.forge.rules.ForgeOperation;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

import java.util.List;
import java.util.Optional;

/**
 * One thing the {@link ForgeBlock forge} can do, in the recipes of the game. It has no pattern, and the inventory of the player pays.
 *
 * @param base        what is worked on, for the operations that change an item
 * @param ingredients the price. A reinforcement has none: it is paid in points, with any material that has some.
 * @param result      empty for a reinforcement
 * @param reset       what a transformed item does not keep, besides what makes it the item it was
 * @param requires    advancement without which the recipe is only shown
 */
public record ForgeRecipe(ForgeCategory category, ForgeOperation operation, Optional<Ingredient> base, List<SizedIngredient> ingredients,
                          ItemStack result, List<DataComponentType<?>> reset, Optional<ResourceLocation> requires) implements Recipe<RecipeInput> {
    private static final int MOST_LINES = 9;

    static final MapCodec<ForgeRecipe> CODEC = RecordCodecBuilder.<ForgeRecipe>mapCodec(fields -> fields.group(
            Names.codec(ForgeCategory.values()).fieldOf("category").forGetter(ForgeRecipe::category),
            Names.codec(ForgeOperation.values()).optionalFieldOf("operation", ForgeOperation.CRAFT).forGetter(ForgeRecipe::operation),
            Ingredient.CODEC_NONEMPTY.optionalFieldOf("base").forGetter(ForgeRecipe::base),
            SizedIngredient.FLAT_CODEC.sizeLimitedListOf(MOST_LINES).optionalFieldOf("ingredients", List.of()).forGetter(ForgeRecipe::ingredients),
            ItemStack.STRICT_CODEC.optionalFieldOf("result", ItemStack.EMPTY).forGetter(ForgeRecipe::result),
            DataComponentType.CODEC.listOf().optionalFieldOf("reset", List.of()).forGetter(ForgeRecipe::reset),
            ResourceLocation.CODEC.optionalFieldOf("requires").forGetter(ForgeRecipe::requires)).apply(fields, ForgeRecipe::new))
            .validate(ForgeRecipe::check);
    private static final StreamCodec<RegistryFriendlyByteBuf, ForgeRecipe> STREAM_CODEC = NeoForgeStreamCodecs.composite(
            Names.streamCodec(ForgeCategory.values()), ForgeRecipe::category,
            Names.streamCodec(ForgeOperation.values()), ForgeRecipe::operation,
            ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC), ForgeRecipe::base,
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_LINES)), ForgeRecipe::ingredients,
            ItemStack.OPTIONAL_STREAM_CODEC, ForgeRecipe::result,
            ByteBufCodecs.registry(Registries.DATA_COMPONENT_TYPE).apply(ByteBufCodecs.list()), ForgeRecipe::reset,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), ForgeRecipe::requires,
            ForgeRecipe::new);

    static final RecipeSerializer<ForgeRecipe> SERIALIZER = new RecipeSerializer<>() {
        @Override
        public MapCodec<ForgeRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ForgeRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    };

    private static DataResult<ForgeRecipe> check(ForgeRecipe recipe) {
        boolean reinforces = recipe.operation == ForgeOperation.REINFORCE;
        String wrong = recipe.base.isPresent() == (recipe.operation == ForgeOperation.CRAFT) ? "base: needed to change an item, and only then"
                : recipe.ingredients.isEmpty() != reinforces ? "ingredients: needed, except to reinforce"
                : recipe.result.isEmpty() != reinforces ? "result: needed, except to reinforce"
                : recipe.operation == ForgeOperation.TRANSFORM && recipe.result.getCount() != 1 ? "result: one item cannot become several"
                : recipe.operation != ForgeOperation.TRANSFORM && !recipe.reset.isEmpty() ? "reset: only for an item that is transformed" : null;
        return wrong == null ? DataResult.success(recipe) : DataResult.error(() -> wrong);
    }

    /** What stands for the recipe in the catalogue. */
    public ItemStack icon() {
        return operation == ForgeOperation.REINFORCE ? List.of(base.orElseThrow().getItems()).stream().findFirst().orElse(ItemStack.EMPTY) : result;
    }

    /** Never found from a grid. */
    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return ingredients.stream().map(SizedIngredient::ingredient).collect(NonNullList::create, NonNullList::add, NonNullList::addAll);
    }

    /** The forge shows all of its recipes: the recipe book has nothing to unlock. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return Forge.RECIPES.get();
    }
}
