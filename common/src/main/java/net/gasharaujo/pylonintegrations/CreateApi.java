package net.gasharaujo.pylonintegrations;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.Property;

final class CreateApi {
    private static final String FAN_TYPES = "com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes";
    private static final String FILLING = "com.simibubi.create.content.fluids.transfer.GenericItemFilling";
    private static final String MANUAL_APPLICATION = "com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe";
    private static final String BASIN = "com.simibubi.create.content.processing.basin.BasinBlockEntity";
    private static final String BLAZE_BURNER = "com.simibubi.create.content.processing.burner.BlazeBurnerBlock";
    private static final String BOILER_HEATER = "com.simibubi.create.api.boiler.BoilerHeater";
    private static final String PRESS = "com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity";
    private static final String RECIPE_TYPES = "com.simibubi.create.AllRecipeTypes";
    private static final String CONFIGS = "com.simibubi.create.infrastructure.config.AllConfigs";
    private static final ClassValue<Map<String, Method>> METHODS = new ClassValue<>() {
        @Override protected Map<String, Method> computeValue(Class<?> type) {
            var methods = new ConcurrentHashMap<String, Method>();
            for (Method method : type.getMethods()) {
                if (method.getDeclaringClass() != Object.class && !method.isBridge()) {
                    methods.putIfAbsent(method.getName() + "/" + method.getParameterCount(), method);
                }
            }
            return methods;
        }
    };
    private static final ClassValue<SequenceMethods> SEQUENCE_METHODS = new ClassValue<>() {
        @Override protected SequenceMethods computeValue(Class<?> type) {
            var methods = type.getDeclaredMethods();
            return new SequenceMethods(named(methods, "appliesTo"), named(methods, "getNextRecipe"), named(methods, "advance"));
        }
    };

    private CreateApi() {}

    static List<Ingredient> ingredients(Recipe<?> recipe) { return list(call(recipe, "getIngredients")); }
    static List<?> fluidIngredients(Recipe<?> recipe) { return list(call(recipe, "getFluidIngredients")); }
    static List<?> fluidResults(Recipe<?> recipe) { return list(call(recipe, "getFluidResults")); }
    static int amount(Object ingredient) { return (int) call(ingredient, "getRequiredAmount"); }
    static boolean matches(Object ingredient, Object stack) { return Boolean.TRUE.equals(call(ingredient, "test", stack)); }
    static boolean keepHeld(Recipe<?> recipe) { return Boolean.TRUE.equals(call(recipe, "shouldKeepHeldItem")); }
    static Recipe<?> asDeploying(Object recipe) {
        return Platform.unwrapRecipe(callStatic(MANUAL_APPLICATION, "asDeploying", recipe));
    }
    static Enum<?> requiredHeat(Recipe<?> recipe) {
        Object value = call(recipe, "getRequiredHeat");
        return value instanceof Enum<?> condition ? condition : null;
    }

    static boolean suppliesHeat(Level level, BlockPos pos, Enum<?> requirement) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (state.isAir()) return false;
        Object basinHeat = callStatic(BASIN, "getHeatLevelOf", state);
        boolean basinMatches = basinHeat != null && Boolean.TRUE.equals(call(requirement, "testBlazeBurner", basinHeat));
        if (basinMatches || state.hasProperty(BurnerHeat.PROPERTY)) return basinMatches;

        // Some addons register a heater for boilers without using the Blaze Burner block state.
        Object heater = callStatic(BOILER_HEATER, "findHeat", level, pos, state);
        if (!(heater instanceof Number heat)) return false;
        return switch (requirement.name()) {
            case "HEATED" -> heat.floatValue() > 0;
            case "SUPERHEATED" -> heat.floatValue() >= 2;
            default -> false;
        };
    }

    private static final class BurnerHeat {
        // Resolve lazily so the addon can load with Create absent.
        private static final Property<?> PROPERTY = property();

        private static Property<?> property() {
            try {
                return (Property<?>) Class.forName(BLAZE_BURNER).getField("HEAT_LEVEL").get(null);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Unsupported Create burner API", exception);
            }
        }
    }

    static ItemStack preview(Recipe<?> recipe) {
        List<?> rolls = list(call(recipe, "getRollableResults"));
        return rolls.isEmpty() ? ItemStack.EMPTY : (ItemStack) call(rolls.get(0), "getStack");
    }

    static List<ItemStack> roll(ServerLevel level, Recipe<?> recipe) {
        var method = METHODS.get(recipe.getClass()).get("rollResults/1");
        return method != null && method.getParameterTypes()[0].isInstance(level.getRandom())
            ? list(invoke(method, recipe, level.getRandom())) : list(call(recipe, "rollResults"));
    }

    static Object fanType(String mode) {
        try {
            return Class.forName(FAN_TYPES).getField(mode).get(null);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unsupported Create fan API", exception);
        }
    }

    static boolean canFan(Object fan, ItemStack stack, Level level) {
        return Boolean.TRUE.equals(call(fan, "canProcess", stack, level));
    }

    static List<ItemStack> fan(Object fan, ItemStack stack, Level level) {
        return list(call(fan, "process", stack, level));
    }

    static boolean ignoresAutomation(Object entry) {
        return Boolean.TRUE.equals(callStatic(RECIPE_TYPES, "shouldIgnoreInAutomation", entry));
    }

    static boolean canCompress(Recipe<?> recipe) {
        return Boolean.TRUE.equals(callStatic(PRESS, "canCompress", recipe));
    }

    static boolean mixerAllowsCrafting() {
        try {
            Object server = callStatic(CONFIGS, "server");
            var recipes = server.getClass().getField("recipes").get(server);
            var setting = recipes.getClass().getField("allowShapelessInMixer").get(recipes);
            return Boolean.TRUE.equals(call(setting, "get"));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unsupported Create recipe config", exception);
        }
    }

    record Sequence(Recipe<?> step, java.util.function.Supplier<List<ItemStack>> advance) {}
    private record SequenceMethods(Method applies, Method next, Method advance) {}

    static Sequence sequence(ServerLevel level, Object entry, ItemStack input, RecipeType<?> type) {
        Recipe<?> sequence = Platform.unwrapRecipe(entry);
        var methods = SEQUENCE_METHODS.get(sequence.getClass());
        if (methods.applies() == null || methods.next() == null || methods.advance() == null) return null;
        var key = Platform.recipeKey(entry);
        if (!Boolean.TRUE.equals(invoke(methods.applies(), sequence, methods.applies().getParameterCount() == 1
            ? new Object[] {input} : new Object[] {key, input}))) return null;
        Object nextStep = invoke(methods.next(), sequence, input);
        if (nextStep == null || !(call(nextStep, "getRecipe") instanceof Recipe<?> step) || step.getType() != type) return null;
        return new Sequence(step, () -> List.of((ItemStack) invoke(methods.advance(), sequence, methods.advance().getParameterCount() == 1
            ? new Object[] {input} : new Object[] {key, input, level.getRandom()})));
    }

    private static Method named(Method[] methods, String name) {
        return Arrays.stream(methods).filter(method -> method.getName().equals(name)).findFirst().map(method -> {
            method.setAccessible(true);
            return method;
        }).orElse(null);
    }

    record Filling(ItemStack result, int amount) {}

    static Filling fill(ServerLevel level, ItemStack item, FluidInput fluid) {
        try {
            var type = Class.forName(FILLING);
            Class<?> fluidType = fluid.stack().getClass();
            Object available = Platform.fluidWithAmount(fluid.stack(), fluid.amount());
            int required = (int) type.getMethod("getRequiredAmountForItem", Level.class, ItemStack.class, fluidType)
                .invoke(null, level, item.copy(), available);
            if (required <= 0 || required > fluid.amount()) return null;
            var result = (ItemStack) type.getMethod("fillItem", Level.class, int.class, ItemStack.class, fluidType)
                .invoke(null, level, required, item.copy(), Platform.fluidWithAmount(available, required));
            return result.isEmpty() ? null : new Filling(result, required);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unsupported Create filling API", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> list(Object value) {
        return value instanceof List<?> result ? (List<T>) result : List.of();
    }

    private static Object call(Object target, String name, Object... arguments) {
        Method method = METHODS.get(target.getClass()).get(name + "/" + arguments.length);
        return method == null ? null : invoke(method, target, arguments);
    }

    private static Object callStatic(String type, String name, Object... arguments) {
        try {
            Method method = METHODS.get(Class.forName(type)).get(name + "/" + arguments.length);
            return method == null ? null : invoke(method, null, arguments);
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("Unsupported Create API class: " + type, exception);
        }
    }

    private static Object invoke(Method method, Object target, Object... arguments) {
        try {
            return method.invoke(target, arguments);
        } catch (IllegalAccessException | InvocationTargetException exception) {
            throw new IllegalStateException("Create API call failed: " + method, exception);
        }
    }
}
