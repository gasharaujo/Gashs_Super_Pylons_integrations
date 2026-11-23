package net.gasharaujo.pylonintegrations;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;


public final class Platform {
    private Platform() {}
    public static boolean loaded(String id) { return ModList.get().isLoaded(id); }

    public static ItemStack item(String name) {
        return BuiltInRegistries.ITEM.getOptional(new ResourceLocation(name)).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    static boolean itemTagged(ItemStack item, String tag) {
        var id = ResourceLocation.tryParse(tag);
        return id != null && item.is(TagKey.create(Registries.ITEM, id));
    }

    static boolean blockTagged(Block block, String tag) {
        return block.defaultBlockState().is(TagKey.create(Registries.BLOCK, new ResourceLocation(tag)));
    }

    static boolean fluidTagged(Fluid fluid, String tag) {
        return fluid.defaultFluidState().is(TagKey.create(Registries.FLUID, new ResourceLocation(tag)));
    }

    @SuppressWarnings("unchecked")
    static RecipeType<Recipe<Container>> recipeType(String type) {
        return (RecipeType<Recipe<Container>>) BuiltInRegistries.RECIPE_TYPE.getOptional(new ResourceLocation(type)).orElse(null);
    }

    static Collection<? extends Recipe<?>> recipes(ServerLevel server, String type) {
        var key = recipeType(type);
        return key == null ? List.of() : server.getRecipeManager().getAllRecipesFor(key);
    }

    static String recipeId(Recipe<?> recipe) { return recipe.getId().toString(); }
    static Object recipeKey(Object recipe) { return ((Recipe<?>) recipe).getId(); }
    static Recipe<?> recipe(Recipe<?> recipe) { return recipe; }
    static Recipe<?> unwrapRecipe(Object recipe) { return (Recipe<?>) recipe; }
    static List<Ingredient> ingredients(Recipe<?> recipe) { return recipe.getIngredients(); }
    static List<Ingredient> shapelessIngredients(ShapelessRecipe recipe) { return recipe.getIngredients(); }

    static ItemStack assembleShapeless(ServerLevel level, ShapelessRecipe recipe, List<ItemStack> grid) {
        return recipe.assemble(grid(3, 3, grid), level.registryAccess());
    }

    static List<ItemStack> craftingRemainders(ServerLevel level, ItemStack stack) {
        var remainder = stack.getCraftingRemainingItem();
        return remainder.isEmpty() ? List.of() : List.of(remainder);
    }

    static ItemStack craft(ServerLevel level, int width, int height, List<ItemStack> stacks) {
        var input = grid(width, height, stacks);
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
            .filter(recipe -> !recipe.isSpecial() && CreateApi.canCompress(recipe) && !CreateApi.ignoresAutomation(recipe))
            .map(recipe -> recipe.assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static TransientCraftingContainer grid(int width, int height, List<ItemStack> stacks) {
        var input = new TransientCraftingContainer(new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return false; }
        }, width, height);
        for (int i = 0; i < stacks.size(); i++) input.setItem(i, stacks.get(i));
        return input;
    }

    static ItemStack stonecut(ServerLevel level, ItemStack stack, java.util.function.Predicate<ItemStack> allowed) {
        var input = new SimpleContainer(stack);
        return level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, input, level).stream()
            .map(recipe -> recipe.assemble(input, level.registryAccess())).filter(allowed).findFirst().orElse(ItemStack.EMPTY);
    }

    static boolean canFill(ServerLevel level, BlockPos pos, Direction side, String kind) {
        var target = level.getBlockEntity(pos);
        if (target == null) return false;
        return switch (kind) {
            case "ITEM" -> target.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent();
            case "ENERGY" -> target.getCapability(ForgeCapabilities.ENERGY, side).isPresent();
            case "FLUID", "XP" -> fluidPort(level, pos, side) != null;
            default -> false;
        };
    }

    private static IFluidHandler fluidPort(ServerLevel level, BlockPos pos, Direction side) {
        var target = level.getBlockEntity(pos);
        return target == null ? null : target.getCapability(ForgeCapabilities.FLUID_HANDLER, side).orElse(null);
    }

    static long movePedestalXp(PylonBlockEntityBase pylon, ServerLevel level, BlockPos pos, boolean importing, long limit) {
        return -1;
    }

    static FluidInput storedFluid(PylonBlockEntityBase pylon) {
        if (!pylon.isTank() || !(pylon instanceof SuperPylonBlockEntity entity)) return null;
        var fluid = entity.getFluidHandler().getFluidInTank(0);
        int amount = (int) Math.min(Integer.MAX_VALUE, pylon.isCreativeStorage() && pylon.getFluidAmount() > 0
            ? pylon.getFluidCapacity() : fluid.getAmount());
        return fluid.isEmpty() || amount == 0 ? null : new FluidInput(pylon, fluid, fluid.getFluid(), amount);
    }

    static Object manaReceiver(ServerLevel level, BlockPos pos, Direction side) {
        var block = level.getBlockEntity(pos);
        return block == null ? null : block.getCapability(ManaRegistration.receiverCapability(), side).orElse(null);
    }

    static int moveManaFluid(PylonBlockEntityBase pylon, int amount, boolean insert, boolean simulate) {
        var fluid = ManaRegistration.FLUID.get();
        return moveFluid(new FluidInput(pylon, new FluidStack(fluid, amount), fluid, amount), amount, insert, simulate);
    }

    static int moveFluid(FluidInput input, int amount, boolean restore, boolean simulate) {
        var tank = ((SuperPylonBlockEntity) input.pylon()).getFluidHandler();
        var request = new FluidStack((FluidStack) input.stack(), amount);
        var action = simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE;
        return restore ? tank.fill(request, action) : tank.drain(request, action).getAmount();
    }

    static int insertFluid(ServerLevel level, BlockPos target, Direction side, Object stack, boolean simulate) {
        var tank = fluidPort(level, target, side);
        return tank == null ? 0 : tank.fill(((FluidStack) stack).copy(), simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE);
    }

    static int fluidRequirement(Object ingredient) { return CreateApi.amount(ingredient); }
    static boolean matchesFluid(Object ingredient, FluidInput input) { return CreateApi.matches(ingredient, input.stack()); }
    static int fluidAmount(Object stack) { return ((FluidStack) stack).getAmount(); }
    static Object fluidWithAmount(Object stack, int amount) { return new FluidStack((FluidStack) stack, amount); }
    static String writeFluid(Level level, Object stack) { return ((FluidStack) stack).writeToNBT(new CompoundTag()).toString(); }
    static Object readFluid(Level level, String data) { return FluidStack.loadFluidStackFromNBT(readTag(data)); }
    static String writeItem(Level level, ItemStack stack) { return stack.save(new CompoundTag()).toString(); }
    static ItemStack readItem(Level level, String data) { return ItemStack.of(readTag(data)); }

    private static CompoundTag readTag(String data) {
        if (!data.isEmpty()) {
            try {
                return TagParser.parseTag(data);
            } catch (CommandSyntaxException ignored) { }
        }
        return new CompoundTag();
    }

    static String toolData(ItemStack stack) {
        var tag = stack.getTag();
        return tag == null ? "" : tag.getString("gsp_tool_data");
    }
    static void clearToolData(ItemStack stack) { stack.removeTagKey("gsp_tool_data"); }

    static java.util.UUID pedestalIdentity(net.minecraft.world.level.block.entity.BlockEntity pedestal, String key, boolean initialize) {
        var tag = pedestal.getPersistentData();
        String saved = tag.getString(key);
        if (saved.isEmpty() && initialize) {
            saved = java.util.UUID.randomUUID().toString();
            tag.putString(key, saved);
            pedestal.setChanged();
        }
        try { return java.util.UUID.fromString(saved); }
        catch (IllegalArgumentException ignored) { return null; }
    }

    static void returnToInventory(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack);
    }

    static void rotate(com.mojang.blaze3d.vertex.PoseStack pose, org.joml.Quaternionf rotation) {
        pose.mulPose(rotation);
    }
}
