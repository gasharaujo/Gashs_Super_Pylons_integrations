package net.gasharaujo.pylonintegrations;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import java.util.Collection;
import java.util.List;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class Platform {
    private Platform() {}
    public static boolean loaded(String id) { return ModList.get().isLoaded(id); }

    public static ItemStack item(String name) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(name)).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    static boolean itemTagged(ItemStack item, String tag) {
        var id = Identifier.tryParse(tag);
        return id != null && item.is(TagKey.create(Registries.ITEM, id));
    }

    static boolean blockTagged(Block block, String tag) {
        return block.defaultBlockState().is(TagKey.create(Registries.BLOCK, Identifier.parse(tag)));
    }

    static boolean fluidTagged(Fluid fluid, String tag) {
        return fluid.defaultFluidState().is(TagKey.create(Registries.FLUID, Identifier.parse(tag)));
    }

    @SuppressWarnings("unchecked")
    static RecipeType<Recipe<RecipeInput>> recipeType(String type) {
        return (RecipeType<Recipe<RecipeInput>>) BuiltInRegistries.RECIPE_TYPE.getOptional(Identifier.parse(type)).orElse(null);
    }

    static Collection<? extends RecipeHolder<?>> recipes(ServerLevel server, String type) {
        var key = recipeType(type);
        return key == null ? List.of() : server.getServer().getRecipeManager().recipeMap().byType(key);
    }

    static String recipeId(RecipeHolder<?> recipe) { return recipe.id().identifier().toString(); }
    static Object recipeKey(Object recipe) { return ((RecipeHolder<?>) recipe).id().identifier(); }
    static Recipe<?> recipe(RecipeHolder<?> recipe) { return recipe.value(); }
    static Recipe<?> unwrapRecipe(Object recipe) { return ((RecipeHolder<?>) recipe).value(); }
    static List<Ingredient> ingredients(Recipe<?> recipe) { return CreateApi.ingredients(recipe); }
    static List<Ingredient> shapelessIngredients(ShapelessRecipe recipe) { return recipe.placementInfo().ingredients(); }

    static ItemStack assembleShapeless(ServerLevel level, ShapelessRecipe recipe, List<ItemStack> grid) {
        return recipe.assemble(CraftingInput.of(3, 3, grid));
    }

    static List<ItemStack> craftingRemainders(ServerLevel level, ItemStack stack) {
        var remainder = stack.getCraftingRemainder();
        return remainder == null ? List.of() : List.of(remainder.create());
    }

    static ItemStack craft(ServerLevel level, int width, int height, List<ItemStack> stacks) {
        var input = CraftingInput.of(width, height, stacks);
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
            .filter(recipe -> !recipe.value().isSpecial() && CreateApi.canCompress(recipe.value()) && !CreateApi.ignoresAutomation(recipe))
            .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    static ItemStack stonecut(ServerLevel level, ItemStack stack, java.util.function.Predicate<ItemStack> allowed) {
        var input = new SingleRecipeInput(stack);
        return level.getServer().getRecipeManager().recipeMap().getRecipesFor(RecipeType.STONECUTTING, input, level)
            .map(recipe -> recipe.value().assemble(input)).filter(allowed).findFirst().orElse(ItemStack.EMPTY);
    }

    static boolean canFill(ServerLevel level, BlockPos pos, Direction side, String kind) {
        return switch (kind) {
            case "ITEM" -> level.getCapability(Capabilities.Item.BLOCK, pos, side) != null;
            case "ENERGY" -> level.getCapability(Capabilities.Energy.BLOCK, pos, side) != null;
            case "FLUID" -> level.getCapability(Capabilities.Fluid.BLOCK, pos, side) != null;
            case "XP" -> PedestalExperience.present(level, pos, side) || level.getCapability(Capabilities.Fluid.BLOCK, pos, side) != null;
            default -> false;
        };
    }

    static long movePedestalXp(PylonBlockEntityBase pylon, ServerLevel level, BlockPos pos, boolean importing, long limit) {
        return PedestalExperience.move(pylon, level, pos, importing, limit);
    }

    static FluidInput storedFluid(PylonBlockEntityBase pylon) {
        if (!pylon.isTank() || !(pylon instanceof SuperPylonBlockEntity entity)) return null;
        var tank = entity.getFluidHandler();
        var resource = tank.getResource(0);
        int amount = (int) Math.min(Integer.MAX_VALUE, pylon.isCreativeStorage() && pylon.getFluidAmount() > 0
            ? pylon.getFluidCapacity() : tank.getAmountAsLong(0));
        return resource.isEmpty() || amount == 0 ? null : new FluidInput(pylon, resource.toStack(amount), resource.getFluid(), amount);
    }

    static Object manaReceiver(ServerLevel level, BlockPos pos, Direction side) {
        return level.getCapability(ManaRegistration.receiverCapability(), pos, side);
    }

    static int moveManaFluid(PylonBlockEntityBase pylon, int amount, boolean insert, boolean simulate) {
        var fluid = ManaRegistration.FLUID.get();
        return moveFluid(new FluidInput(pylon, new FluidStack(fluid, amount), fluid, amount), amount, insert, simulate);
    }

    static int moveFluid(FluidInput input, int amount, boolean restore, boolean simulate) {
        var tank = ((SuperPylonBlockEntity) input.pylon()).getFluidHandler();
        FluidResource resource = FluidResource.of((FluidStack) input.stack());
        try (var tx = Transaction.openRoot()) {
            int moved = restore ? tank.insert(0, resource, amount, tx) : tank.extract(0, resource, amount, tx);
            if (!simulate) tx.commit();
            return moved;
        }
    }

    static int insertFluid(ServerLevel level, BlockPos target, Direction side, Object stack, boolean simulate) {
        var tank = level.getCapability(Capabilities.Fluid.BLOCK, target, side);
        if (tank == null) return 0;
        var fluid = (FluidStack) stack;
        try (var tx = Transaction.openRoot()) {
            int moved = tank.insert(FluidResource.of(fluid), fluid.getAmount(), tx);
            if (!simulate) tx.commit();
            return moved;
        }
    }

    static int fluidRequirement(Object ingredient) { return ((SizedFluidIngredient) ingredient).amount(); }
    static boolean matchesFluid(Object ingredient, FluidInput input) {
        return ((SizedFluidIngredient) ingredient).ingredient().test((FluidStack) input.stack());
    }
    static int fluidAmount(Object stack) { return ((FluidStack) stack).getAmount(); }
    static Object fluidWithAmount(Object stack, int amount) { return ((FluidStack) stack).copyWithAmount(amount); }
    static String writeFluid(Level level, Object stack) { return write(level, FluidStack.CODEC, (FluidStack) stack); }
    static Object readFluid(Level level, String data) { return read(level, FluidStack.CODEC, data, FluidStack.EMPTY); }
    static String writeItem(Level level, ItemStack stack) { return write(level, ItemStack.CODEC, stack); }
    static ItemStack readItem(Level level, String data) { return read(level, ItemStack.CODEC, data, ItemStack.EMPTY); }

    private static <T> String write(Level level, Codec<T> codec, T value) {
        return codec.encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), value)
            .result().map(Object::toString).orElse("");
    }

    private static <T> T read(Level level, Codec<T> codec, String data, T fallback) {
        if (data.isEmpty()) return fallback;
        try {
            return codec.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), TagParser.parseCompoundFully(data))
                .result().orElse(fallback);
        } catch (CommandSyntaxException ignored) {
            return fallback;
        }
    }

    static String toolData(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("gsp_tool_data", "");
    }
    static void clearToolData(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove("gsp_tool_data"));
    }

    static java.util.UUID pedestalIdentity(net.minecraft.world.level.block.entity.BlockEntity pedestal, String key, boolean initialize) {
        var tag = pedestal.getPersistentData();
        String saved = tag.getStringOr(key, "");
        if (saved.isEmpty() && initialize) {
            saved = java.util.UUID.randomUUID().toString();
            tag.putString(key, saved);
            pedestal.setChanged();
        }
        try { return java.util.UUID.fromString(saved); }
        catch (IllegalArgumentException ignored) { return null; }
    }

    static void returnToInventory(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    static void rotate(com.mojang.blaze3d.vertex.PoseStack pose, org.joml.Quaternionf rotation) {
        pose.rotate(rotation);
    }
}
