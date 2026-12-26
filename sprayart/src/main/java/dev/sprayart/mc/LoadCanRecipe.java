package dev.sprayart.mc;

import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.PaintColor;
import java.util.List;
import java.util.Objects;
//? if >=26.1 {
/*import com.mojang.serialization.MapCodec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.StreamCodec;
*///?} else if >=1.21 {
import net.minecraft.core.HolderLookup;
//?} else {
/*import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
*///?}
import net.minecraft.world.item.DyeColor;
//? if <26.1
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//? if <26.1
import net.minecraft.world.item.crafting.CraftingBookCategory;
//? if >=1.21
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
//? if <1.21.4
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Loads a can with the dyes beside it in the crafting grid. An amethyst shard makes glitter of them, and a glow ink
 * sac neon.
 */
public final class LoadCanRecipe extends CustomRecipe {
    /** Its name within the mod. */
    public static final String PATH = "load_can";
    //? if >=26.1 {
    /*private static final LoadCanRecipe ONLY = new LoadCanRecipe();
    public static final RecipeSerializer<LoadCanRecipe> SERIALIZER =
        new RecipeSerializer<>(MapCodec.unit(ONLY), StreamCodec.unit(ONLY));
    *///?} else if >=1.21.4 {
    /*public static final RecipeSerializer<LoadCanRecipe> SERIALIZER =
        new CustomRecipe.Serializer<>(LoadCanRecipe::new);
    *///?} else {
    public static final RecipeSerializer<LoadCanRecipe> SERIALIZER =
        new SimpleCraftingRecipeSerializer<>(LoadCanRecipe::new);
    //?}

    //? if <1.21 {
    /*public LoadCanRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }
    *///?} else if <26.1 {
    public LoadCanRecipe(CraftingBookCategory category) {
        super(category);
    }
    //?}

    /** The can that comes out, or nothing where these don't make one. */
    public static ItemStack loaded(List<ItemStack> grid) {
        List<ItemStack> cans = grid.stream().filter(SprayTool::isCan).toList();
        if (cans.size() != 1) {
            return ItemStack.EMPTY;
        }
        List<PaintColor> dyes = grid.stream().map(LoadCanRecipe::dye).filter(Objects::nonNull).toList();
        List<Finish> finishes = grid.stream().map(LoadCanRecipe::finish).filter(Objects::nonNull).toList();
        long items = grid.stream().filter(stack -> !stack.isEmpty()).count();
        if (dyes.isEmpty() || finishes.size() > 1 || items != 1 + dyes.size() + finishes.size()) {
            return ItemStack.EMPTY;
        }
        Finish finish = finishes.isEmpty() ? Finish.MATTE : finishes.get(0);
        ItemStack can = cans.get(0).copy();
        boolean fits = dyes.stream().allMatch(dye -> finish.has(dye) && CanLoad.fill(can, new Paint(finish, dye)));
        return fits ? can : ItemStack.EMPTY;
    }

    /** The color of a dye, or null for anything else. */
    static PaintColor dye(ItemStack stack) {
        //? if >=26.1 {
        /*DyeColor dye = stack.get(DataComponents.DYE);
        *///?} else
        DyeColor dye = stack.getItem() instanceof DyeItem item ? item.getDyeColor() : null;
        return dye == null ? null : PaintColor.of(dye.getId());
    }

    /** The kind of paint that an item makes of dyes, or null for one that doesn't. */
    static Finish finish(ItemStack stack) {
        if (stack.is(Items.AMETHYST_SHARD)) {
            return Finish.GLITTER;
        }
        return stack.is(Items.GLOW_INK_SAC) ? Finish.NEON : null;
    }

    //? if >=1.21 {
    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !loaded(input.items()).isEmpty();
    }
    //?} else {
    /*@Override
    public boolean matches(CraftingContainer input, Level level) {
        return !loaded(input.getItems()).isEmpty();
    }
    *///?}

    //? if >=26.1 {
    /*@Override
    public ItemStack assemble(CraftingInput input) {
        return loaded(input.items());
    }
    *///?} else if >=1.21 {
    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return loaded(input.items());
    }
    //?} else {
    /*@Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        return loaded(input.getItems());
    }
    *///?}

    //? if <1.21.4 {
    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }
    //?}

    @Override
    public RecipeSerializer<LoadCanRecipe> getSerializer() {
        return SERIALIZER;
    }
}
