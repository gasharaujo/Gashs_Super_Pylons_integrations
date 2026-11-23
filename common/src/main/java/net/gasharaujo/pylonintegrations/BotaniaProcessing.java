package net.gasharaujo.pylonintegrations;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiFunction;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluids;

final class BotaniaProcessing {
    private static final int APOTHECARY_WATER = 1_000;
    private static boolean reportedError;

    private BotaniaProcessing() {}

    private record Use(PylonBlockEntityBase source, ItemStack item, int count, boolean survives) {}
    private record Plan(List<Use> items, List<ItemStack> outputs, int mana, FluidInput water) {}

    static void tick(PylonBlockEntityBase pylon, ServerLevel level, BotaniaMachine machine,
                     List<PylonBlockEntityBase> auxiliaries, BiFunction<ItemStack, Boolean, ItemStack> out, int quantity) {
        var access = PylonIntegrationAccess.of(pylon);
        var recipes = new ArrayList<>(Platform.recipes(level, machine.recipe));
        recipes.sort(Comparator.comparing(entry -> Platform.recipeKey(entry).toString()));
        try {
            for (int index = 0; index < quantity && !pylon.isRemoved(); index++) {
                Plan chosen = null;
                for (var entry : recipes) {
                    var plan = plan(pylon, level, machine, Platform.unwrapRecipe(entry), auxiliaries);
                    if (plan == null || !ready(pylon, plan, out)) continue;
                    chosen = plan;
                    break;
                }
                if (chosen == null || !consume(pylon, chosen)) return;
                for (ItemStack output : chosen.outputs()) CreateProcessing.addOutput(access, output.copy());
                access.integrationFlush(out);
                access.integrations().pendingItems = !access.integrationOutputBuffer().isEmpty();
                access.integrationSync();
                if (access.integrations().pendingItems) return;
            }
        } catch (RuntimeException | LinkageError error) {
            if (!reportedError) {
                reportedError = true;
                IntegrationConfig.LOGGER.error("Botania recipe integration failed", error);
            }
        }
    }

    private static Plan plan(PylonBlockEntityBase pylon, ServerLevel level, BotaniaMachine machine,
                             Recipe<?> recipe, List<PylonBlockEntityBase> auxiliaries) {
        ItemStack main = pylon.getStoredItem();
        var access = PylonIntegrationAccess.of(pylon);
        if (machine == BotaniaMachine.POOL) {
            if (main.isEmpty() || !access.integrationAllows(main) ||
                !Boolean.TRUE.equals(BotaniaApi.call(recipe, "matches", main))) return null;
            var catalyst = BotaniaApi.call(recipe, "getRecipeCatalyst");
            if (catalyst != null) {
                if (auxiliaries.isEmpty() || !(auxiliaries.get(0).getStoredItem().getItem() instanceof BlockItem block)
                    || !Boolean.TRUE.equals(BotaniaApi.call(catalyst, "test", block.getBlock().defaultBlockState()))) return null;
            }
            var result = BotaniaApi.call(recipe, "getRecipeOutput", level.registryAccess(), main.copyWithCount(1));
            int cost = BotaniaApi.number(BotaniaApi.call(recipe, "getManaToConsume"), -1);
            return result instanceof ItemStack item && !item.isEmpty() && cost >= 0
                ? new Plan(List.of(new Use(pylon, main, 1, false)), List.of(item), cost, null) : null;
        }

        boolean hasReagent = machine == BotaniaMachine.ALTAR || machine == BotaniaMachine.APOTHECARY;
        if (hasReagent) {
            var reagent = BotaniaApi.call(recipe, "getReagent");
            if (!(reagent instanceof Ingredient ingredient) || !ingredient.test(main) || !access.integrationAllows(main)) return null;
        }
        List<Ingredient> ingredients = Platform.ingredients(recipe);
        var sources = auxiliaries.stream().filter(aux -> {
            var item = aux.getStoredItem();
            return !item.isEmpty() && access.integrationAllows(item);
        }).toList();
        int[] needs = new int[ingredients.size()];
        Arrays.fill(needs, 1);
        int[] allocated = IngredientAllocation.match(needs, sources.stream().mapToInt(BotaniaProcessing::available).toArray(),
            (ingredient, source) -> ingredients.get(ingredient).test(sources.get(source).getStoredItem()));
        if (allocated == null) return null;

        boolean returnsRunes = machine == BotaniaMachine.ALTAR && !Boolean.FALSE.equals(BotaniaApi.call(recipe, "returnsRunes"));
        var items = new ArrayList<Use>();
        var trades = new ArrayList<ItemStack>();
        for (int index = 0; index < allocated.length; index++) {
            if (allocated[index] == 0) continue;
            var source = sources.get(index);
            var item = source.getStoredItem();
            items.add(new Use(source, item, allocated[index], returnsRunes && Platform.itemTagged(item, "botania:runes")));
            if (machine == BotaniaMachine.GATEWAY) trades.add(item.copyWithCount(allocated[index]));
        }
        if (hasReagent) items.add(new Use(pylon, main, 1, false));
        if (items.isEmpty()) return null;

        if (machine == BotaniaMachine.GATEWAY) {
            if (Boolean.TRUE.equals(BotaniaApi.call(recipe, "isReturnRecipe"))) return null;
            Object result = BotaniaApi.call(recipe, "getOutputs", trades);
            if (!(result instanceof List<?> stacks) || stacks.isEmpty()) return null;
            return new Plan(items, stacks.stream().map(ItemStack.class::cast).toList(), 500, null);
        }
        var output = BotaniaApi.call(recipe, "getResultItem", level.registryAccess());
        if (output == null) output = BotaniaApi.call(recipe, "m_8043_", level.registryAccess());
        if (!(output instanceof ItemStack result) || result.isEmpty()) return null;
        int mana = switch (machine) {
            case ALTAR -> BotaniaApi.number(BotaniaApi.call(recipe, "getManaUsage"), -1);
            case PLATE -> BotaniaApi.number(BotaniaApi.call(recipe, "getMana"), -1);
            default -> 0;
        };
        if (mana < 0) return null;
        var water = machine == BotaniaMachine.APOTHECARY ? waterFor(pylon, auxiliaries) : null;
        return machine != BotaniaMachine.APOTHECARY || water != null ? new Plan(items, List.of(result), mana, water) : null;
    }

    private static FluidInput waterFor(PylonBlockEntityBase pylon, List<PylonBlockEntityBase> auxiliaries) {
        var main = Platform.storedFluid(pylon);
        if (water(main)) return main;
        for (var p : auxiliaries) {
            var fluid = Platform.storedFluid(p);
            if (water(fluid)) return fluid;
        }
        return null;
    }

    private static boolean water(FluidInput input) {
        return input != null && input.fluid() == Fluids.WATER && input.amount() >= APOTHECARY_WATER;
    }

    private static int available(PylonBlockEntityBase pylon) {
        return (int) Math.min(Integer.MAX_VALUE, pylon.isCreativeStorage() ? Long.MAX_VALUE : pylon.getStoredCount());
    }

    private static boolean ready(PylonBlockEntityBase pylon, Plan plan, BiFunction<ItemStack, Boolean, ItemStack> out) {
        if (plan.mana() > 0 && BotaniaMana.amount(pylon) < plan.mana()) return false;
        for (var result : plan.outputs()) {
            if (!CreateProcessing.allowsOutput(pylon, result) || !out.apply(result.copy(), true).isEmpty()) return false;
        }
        for (Use use : plan.items()) {
            if (!use.survives() && PylonIntegrationAccess.of(use.source()).integrationExtract(use.item(), use.count(), true) != use.count()) return false;
        }
        return true;
    }

    private static boolean consume(PylonBlockEntityBase pylon, Plan plan) {
        var extracted = new ArrayList<Use>();
        boolean complete = false;
        try {
            for (Use use : plan.items()) {
                if (use.survives()) continue;
                int removed = (int) PylonIntegrationAccess.of(use.source()).integrationExtract(use.item(), use.count(), false);
                if (removed > 0 && !use.source().isCreativeStorage()) extracted.add(new Use(use.source(), use.item(), removed, false));
                if (removed != use.count()) return false;
            }
            if (plan.mana() > 0 && BotaniaMana.change(pylon, -plan.mana()) != -plan.mana()) return false;
            if (plan.water() != null) {
                var water = plan.water();
                int moved = Platform.moveFluid(water, APOTHECARY_WATER, false, false);
                if (moved != APOTHECARY_WATER) {
                    if (moved > 0) Platform.moveFluid(water, moved, true, false);
                    return false;
                }
            }
            complete = true;
            return true;
        } finally {
            if (!complete) {
                for (Use use : extracted) PylonIntegrationAccess.of(use.source()).integrationRestore(use.item().copyWithCount(use.count()));
            }
        }
    }
}
