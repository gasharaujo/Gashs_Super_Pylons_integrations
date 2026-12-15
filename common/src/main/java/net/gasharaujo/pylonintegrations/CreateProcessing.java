package net.gasharaujo.pylonintegrations;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.gasharaujo.superpylons.block.PylonUpgradeData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

public final class CreateProcessing {
    private CreateProcessing() {}

    public static ItemStack installedMachine(PylonBlockEntityBase pylon) {
        if (pylon.getProcessing() != null) return ItemStack.EMPTY;
        var state = PylonIntegrationAccess.of(pylon).integrations();
        return state.installed() ? state.machine(pylon.getLevel()).copy() : ItemStack.EMPTY;
    }

    public static boolean hasOutputFilter(PylonBlockEntityBase pylon) {
        if (!pylon.hasFilter()) return false;
        return PylonIntegrationAccess.of(pylon).integrations().auxiliaryLimit() >= 0;
    }

    static boolean allowsOutput(PylonBlockEntityBase pylon, ItemStack item) {
        return item.isEmpty() || !hasOutputFilter(pylon) ||
            PylonIntegrationAccess.of(pylon).integrations().outputFilter(pylon.getLevel()).allows(item);
    }

    public static void message(Player player, String key) {
        if (player.level() instanceof ServerLevel) {
            player.sendSystemMessage(Component.translatable("message.gash_super_pylons_integrations." + key));
        }
    }

    public static boolean install(PylonBlockEntityBase pylon, Player player, InteractionHand hand) {
        if (pylon.isHub() || player.isSpectator()) return false;
        ItemStack held = player.getItemInHand(hand);
        var definition = PylonUpgradeData.forItem(pylon.getLevel(), held);
        if (definition == null || definition.slot() != PylonUpgrade.Slot.PROCESSING) return false;
        CreateMachine kind = CreateMachine.fromAddon(definition.addon());
        BotaniaMachine botania = BotaniaMachine.fromAddon(definition.addon());
        if ((kind == null || !kind.enabled()) && (botania == null || !botania.enabled())) return false;
        if (!(pylon.getLevel() instanceof ServerLevel)) return true;
        var access = PylonIntegrationAccess.of(pylon);
        var state = access.integrations();
        if (pylon.hasUpgradeSlot(PylonUpgrade.Slot.PROCESSING) || state.installed() || state.owner != null && activeOwner(pylon) != null) {
            message(player, "processing_occupied");
            return true;
        }
        if (pylon.isWorkshop() || pylon.isVoid() || (kind == CreateMachine.SPOUT && pylon.getStoredCount() > 0)) {
            message(player, "processing_incompatible");
            return true;
        }
        if (kind == CreateMachine.SANDPAPER && !pylon.hasSuperUpgrade()) {
            message(player, "super_required");
            return true;
        }
        state.install(held.split(1), definition);
        if (kind == CreateMachine.SPOUT || botania != null) access.integrationCapabilitiesChanged();
        access.integrationSync();
        player.sendSystemMessage(Component.translatable("message.gash_super_pylons_integrations.installed",
            state.machine(pylon.getLevel()).getHoverName()));
        return true;
    }

    public static boolean remove(PylonBlockEntityBase pylon, Player player) {
        var access = PylonIntegrationAccess.of(pylon);
        var state = access.integrations();
        if (!state.installed()) return false;
        if (!(pylon.getLevel() instanceof ServerLevel server)) return true;
        if (!access.integrationOutputBuffer().isEmpty() || !state.pendingFluids.isEmpty()) {
            message(player, "output_pending");
            return true;
        }
        if (state.kind() == CreateMachine.SPOUT && pylon.getFluidAmount() > 0) {
            message(player, "drain_spout");
            return true;
        }
        if (state.botania() != null && pylon.getSpecialty() != PylonUpgrade.FLUID_STORAGE &&
            (pylon.getFluidAmount() > 0 || BotaniaMana.hasRemainder(pylon))) {
            message(player, "drain_tank");
            return true;
        }
        clearAuxiliaries(pylon);
        var machine = state.machine(server);
        boolean tank = state.kind() == CreateMachine.SPOUT || state.botania() != null;
        state.setMachine(ItemStack.EMPTY);
        if (!machine.isEmpty()) Platform.returnToInventory(player, machine);
        if (tank) access.integrationCapabilitiesChanged();
        access.integrationSync();
        message(player, "removed");
        return true;
    }

    public static PylonUpgrade upgrade(PylonBlockEntityBase pylon, PylonUpgrade.Slot slot) {
        return pylon.getUpgrade(slot);
    }

    private static int reach(PylonBlockEntityBase source) {
        var upgrade = source.getUpgradeDefinition(PylonUpgrade.Slot.RANGE);
        var machine = PylonIntegrationAccess.of(source).integrations().definition(source.getLevel());
        int base = 2 + (upgrade == null ? 0 : upgrade.tier());
        return machine == null ? base : machine.parameter("auxiliary_range", base);
    }

    private static Link anchor(PylonBlockEntityBase pylon) {
        return new Link(pylon.getBlockPos(), PylonIntegrationAccess.of(pylon).integrationIdentity());
    }

    private static PylonBlockEntityBase resolve(net.minecraft.world.level.Level level, Link link) {
        if (level != null && link != null && level.hasChunkAt(link.position()) &&
            level.getBlockEntity(link.position()) instanceof PylonBlockEntityBase pylon &&
            link.identity().equals(PylonIntegrationAccess.of(pylon).integrationIdentity()) && !pylon.isRemoved()) return pylon;
        return null;
    }

    static PylonBlockEntityBase selected(ServerLevel level, String[] fields) {
        if (fields.length != 3 || !level.dimension().toString().equals(fields[0])) return null;
        return resolve(level, Link.decode(fields[1] + ":" + fields[2]));
    }

    private static boolean inRange(PylonBlockEntityBase source, PylonBlockEntityBase target) {
        int range = reach(source);
        double distance = source.getBlockPos().distSqr(target.getBlockPos());
        return distance >= 1 && distance <= (double) range * range;
    }

    public static boolean bind(PylonBlockEntityBase target, Player player, ServerLevel level, String saved, Consumer<String> save) {
        var targetAccess = PylonIntegrationAccess.of(target);
        var targetState = targetAccess.integrations();
        if (player.isShiftKeyDown()) {
            int limit = targetState.auxiliaryLimit();
            if (limit < 0) return false;
            if (limit == 0) {
                message(player, "aux_unsupported");
                return true;
            }
            save.accept(level.dimension() + "|" + target.getBlockPos().asLong() + "|" + targetAccess.integrationIdentity());
            message(player, "aux_select");
            return true;
        }
        var source = selected(level, saved.split("\\|", 3));
        if (source == null) return false;
        var sourceAccess = PylonIntegrationAccess.of(source);
        var state = sourceAccess.integrations();
        int limit = state.auxiliaryLimit();
        if (limit < 0) return false;
        var targetAnchor = anchor(target);
        if (state.auxiliaries.remove(targetAnchor)) {
            if (anchor(source).equals(targetState.owner)) targetState.owner = null;
            targetAccess.integrationSync();
            sourceAccess.integrationSync();
            message(player, "aux_removed");
            return true;
        }
        if (limit == 0 ||
            target.isHub() || target.isWorkshop() || target.auxiliaryMode() != null || targetState.installed() ||
            target.getProcessing() != null || !inRange(source, target)) {
            message(player, "aux_invalid");
            return true;
        }
        state.auxiliaries.removeIf(link -> level.hasChunkAt(link.position()) && resolve(level, link) == null);
        if (targetState.owner != null && (activeOwner(target) != null || !level.hasChunkAt(targetState.owner.position())) ||
            state.auxiliaries.size() >= limit) {
            message(player, "aux_full");
            return true;
        }
        state.auxiliaries.add(targetAnchor);
        targetState.owner = anchor(source);
        targetAccess.integrationSync();
        sourceAccess.integrationSync();
        message(player, "aux_linked");
        return true;
    }

    private static PylonBlockEntityBase activeOwner(PylonBlockEntityBase target) {
        var state = PylonIntegrationAccess.of(target).integrations();
        var owner = resolve(target.getLevel(), state.owner);
        if (owner == null || !inRange(owner, target)) return null;
        var source = PylonIntegrationAccess.of(owner).integrations();
        return source.installed() && source.auxiliaries.contains(anchor(target)) ? owner : null;
    }

    public static boolean isAuxiliary(PylonBlockEntityBase pylon) {
        if (!Platform.loaded("create")) return false;
        var owner = activeOwner(pylon);
        if (owner == null) return false;
        var machine = PylonIntegrationAccess.of(owner).integrations().kind();
        return machine != null && machine.enabled() && (machine != CreateMachine.PRESS || CreateMachine.COMPACTING.enabled());
    }

    public static boolean isBotaniaAuxiliary(PylonBlockEntityBase pylon) {
        if (!BotaniaApi.enabled()) return false;
        var owner = activeOwner(pylon);
        if (owner == null) return false;
        var machine = PylonIntegrationAccess.of(owner).integrations().botania();
        return machine != null && machine.enabled();
    }

    public static void clearAuxiliaries(PylonBlockEntityBase pylon) {
        var source = PylonIntegrationAccess.of(pylon).integrations();
        var owner = resolve(pylon.getLevel(), source.owner);
        if (owner != null) {
            var access = PylonIntegrationAccess.of(owner);
            if (access.integrations().auxiliaries.remove(anchor(pylon))) access.integrationSync();
        }
        source.owner = null;
        for (Link link : source.auxiliaries) {
            var target = resolve(pylon.getLevel(), link);
            if (target == null) continue;
            var access = PylonIntegrationAccess.of(target);
            if (anchor(pylon).equals(access.integrations().owner)) {
                access.integrations().owner = null;
                access.integrationSync();
            }
        }
        source.auxiliaries.clear();
    }

    public static void tick(PylonBlockEntityBase pylon, ServerLevel server) {
        var access = PylonIntegrationAccess.of(pylon);
        var state = access.integrations();
        CreateMachine kind = state.kind();
        if (!state.installed() && !state.pendingItems && state.pendingFluids.isEmpty()) return;
        var definition = state.definition(server);
        int interval = definition != null && definition.interval() != 0 ? definition.interval() :
            pylon.upgradeValue(PylonUpgrade.Slot.SPEED, 60, 1, 72_000);
        if (Math.floorMod(server.getGameTime(), interval) != Math.floorMod(pylon.getBlockPos().hashCode(), interval)) return;
        var out = access.integrationOutput(server);
        BlockPos target = pylon.getBlockPos().relative(pylon.workDirection());
        if (!server.hasChunkAt(target)) return;
        if (state.pendingItems && out != null) {
            access.integrationFlush(out);
            if (access.integrationOutputBuffer().isEmpty()) {
                state.pendingItems = false;
                access.integrationSync();
            }
        }
        flushFluids(pylon, server, target, state);
        if (!access.integrationOutputBuffer().isEmpty() || !state.pendingFluids.isEmpty()) return;
        if (pylon.isWorkshop() || pylon.hasUpgradeSlot(PylonUpgrade.Slot.PROCESSING) || pylon.isVoid() || definition == null) return;
        var botania = state.botania();
        if (kind == null && (botania == null || !botania.enabled() || out == null)) return;
        if (kind != null && (!kind.enabled() || kind == CreateMachine.SANDPAPER && !pylon.hasSuperUpgrade())) return;
        PylonUpgradeData.run(new PylonUpgradeData.Context(pylon, server, definition));
        if (pylon.isRemoved() || definition.parameter("native_tick", 1) == 0) return;
        var auxiliaries = new ArrayList<PylonBlockEntityBase>();
        for (Link link : state.auxiliaries) {
            var candidate = resolve(server, link);
            if (candidate != null && !candidate.isHub() && !candidate.isWorkshop() && candidate.getProcessing() == null &&
                !PylonIntegrationAccess.of(candidate).integrations().installed() &&
                anchor(pylon).equals(PylonIntegrationAccess.of(candidate).integrations().owner) && inRange(pylon, candidate)) {
                auxiliaries.add(candidate);
            }
        }
        int quantity = pylon.upgradeValue(PylonUpgrade.Slot.QUANTITY, 1, 1, 4096);
        int amount = definition.scaled((int) Math.min(4096, (long) quantity * definition.value()), 0, 4096);
        boolean compacting = definition.parameter("compacting", 1) != 0 && CreateMachine.COMPACTING.enabled();
        if (kind == null) {
            BotaniaProcessing.tick(pylon, server, botania, auxiliaries, out, amount);
            return;
        }
        if (kind == CreateMachine.PRESS && !auxiliaries.isEmpty() && compacting) kind = CreateMachine.COMPACTING;
        if (kind.auxiliaries() == 1 && auxiliaries.size() != 1) return;
        for (int i = 0; i < amount && !pylon.isRemoved(); i++) {
            try {
                Plan plan = plan(pylon, server, kind, auxiliaries);
                if (plan == null && kind == CreateMachine.PRESS && compacting) {
                    plan = plan(pylon, server, CreateMachine.COMPACTING, auxiliaries);
                }
                if (plan == null || !run(pylon, server, target, out, plan, kind)) return;
            } catch (IllegalStateException | LinkageError exception) {
                reportApiError(server, exception);
                return;
            }
        }
    }

    private static boolean apiErrorLogged;

    private static void reportApiError(ServerLevel server, Throwable exception) {
        if (apiErrorLogged) return;
        apiErrorLogged = true;
        IntegrationConfig.LOGGER.error("Incompatible Create recipe API in {}", server.dimension(), exception);
    }

    private record ItemInput(PylonBlockEntityBase pylon, ItemStack item, int available) {
        static ItemInput from(PylonBlockEntityBase pylon) {
            ItemStack stack = pylon.getStoredItem();
            int available = (int) Math.min(Integer.MAX_VALUE, pylon.getAvailableItemCount());
            return new ItemInput(pylon, stack, available);
        }
    }

    private record ItemUse(ItemInput input, int count, boolean damage) {}
    private record FluidUse(FluidInput input, int amount) {}
    private record Plan(List<ItemUse> items, List<FluidUse> fluids, ItemStack display,
                        Supplier<List<ItemStack>> results, List<?> fluidResults) {}

    private static Plan plan(PylonBlockEntityBase pylon, ServerLevel server, CreateMachine kind,
                             List<PylonBlockEntityBase> auxiliaries) {
        List<ItemInput> items = new ArrayList<>();
        List<FluidInput> fluids = new ArrayList<>();
        switch (kind) {
            case FAN -> { return fanPlan(pylon, server, auxiliaries.get(0)); }
            case SPOUT -> {
                items.add(ItemInput.from(auxiliaries.get(0)));
                addFluid(fluids, pylon);
            }
            case DEPLOYER -> {
                items.add(ItemInput.from(auxiliaries.get(0)));
                items.add(ItemInput.from(pylon));
            }
            case COMPACTING, MIXER -> {
                items.add(ItemInput.from(pylon));
                addFluid(fluids, pylon);
                for (var auxiliary : auxiliaries) {
                    items.add(ItemInput.from(auxiliary));
                    addFluid(fluids, auxiliary);
                }
            }
            default -> items.add(ItemInput.from(pylon));
        }
        var access = PylonIntegrationAccess.of(pylon);
        if (items.stream().noneMatch(item -> !item.item().isEmpty()) && fluids.isEmpty()) return null;
        if (kind == CreateMachine.SPOUT && (items.get(0).item().isEmpty() || fluids.isEmpty())) return null;
        if (kind == CreateMachine.DEPLOYER && (items.get(0).item().isEmpty() || items.get(1).item().isEmpty() ||
            !access.integrationAllows(items.get(0).item()))) return null;
        for (String type : kind.recipes()) {
            if (kind == CreateMachine.SPOUT || kind == CreateMachine.DEPLOYER && type.equals("deploying") ||
                kind == CreateMachine.PRESS || kind == CreateMachine.SAW) {
                var sequence = sequenced(pylon, server, kind, type, items, fluids);
                if (sequence != null) return sequence;
            }
            var recipes = Platform.recipes(server, "create:" + type).stream()
                .sorted(Comparator.comparing(Platform::recipeId)).toList();
            for (var entry : recipes) {
                if (CreateApi.ignoresAutomation(entry)) continue;
                var recipe = Platform.recipe(entry);
                var plan = createRecipe(pylon, server, kind, recipe, items, fluids);
                if (plan == null || !allowsOutput(pylon, plan.display())) continue;
                if (kind == CreateMachine.DEPLOYER && type.equals("item_application")) {
                    // Manual application places block results in the world. The Deployer version returns them as items.
                    return createRecipe(pylon, server, kind, CreateApi.asDeploying(entry), items, fluids);
                }
                return plan;
            }
        }
        if (kind == CreateMachine.MIXER && CreateApi.mixerAllowsCrafting()) {
            for (var entry : Platform.recipes(server, "minecraft:crafting")) {
                if (!(Platform.recipe(entry) instanceof ShapelessRecipe crafting) || CreateApi.canCompress(crafting) ||
                    CreateApi.ignoresAutomation(entry)) continue;
                var result = shapeless(pylon, server, crafting, items);
                if (result != null && allowsOutput(pylon, result.display())) return result;
            }
        }
        if (kind == CreateMachine.SPOUT && access.integrationAllows(items.get(0).item())) {
            var item = items.get(0);
            var fluid = fluids.get(0);
            var filling = CreateApi.fill(server, item.item().copyWithCount(1), fluid);
            if (filling != null && allowsOutput(pylon, filling.result())) {
                return new Plan(List.of(new ItemUse(item, 1, false)), List.of(new FluidUse(fluid, filling.amount())),
                    filling.result(), () -> List.of(filling.result()), List.of());
            }
        }
        if (kind == CreateMachine.SAW && !items.get(0).item().isEmpty()) {
            var item = items.get(0);
            ItemStack out = Platform.stonecut(server, item.item().copyWithCount(1), result -> allowsOutput(pylon, result));
            if (!out.isEmpty()) return simple(item, 1, out);
        }
        if (kind == CreateMachine.COMPACTING) {
            for (var item : items) {
                if (item.item().isEmpty()) continue;
                for (int width = 2; width <= 3; width++) {
                    int count = width * width;
                    if (item.available() < count) continue;
                    var result = Platform.craft(server, width, width,
                        java.util.Collections.nCopies(count, item.item().copyWithCount(1)));
                    if (!result.isEmpty() && allowsOutput(pylon, result)) return simple(item, count, result);
                }
            }
        }
        return null;
    }

    private static Plan shapeless(PylonBlockEntityBase pylon, ServerLevel level, ShapelessRecipe recipe, List<ItemInput> items) {
        var ingredients = Platform.shapelessIngredients(recipe);
        if (ingredients.size() < 2 || ingredients.size() > 9) return null;
        var used = allocateItems(pylon, ingredients, items);
        if (used == null) return null;
        var grid = new ArrayList<ItemStack>();
        for (ItemUse use : used) {
            for (int i = 0; i < use.count(); i++) grid.add(use.input().item().copyWithCount(1));
        }
        while (grid.size() < 9) grid.add(ItemStack.EMPTY);
        ItemStack result = Platform.assembleShapeless(level, recipe, grid);
        return result.isEmpty() ? null : new Plan(used, List.of(), result, () -> List.of(result), List.of());
    }

    private static Plan sequenced(PylonBlockEntityBase pylon, ServerLevel level, CreateMachine kind, String type,
                                 List<ItemInput> items, List<FluidInput> fluids) {
        var source = items.get(0);
        if (source.item().isEmpty() || !PylonIntegrationAccess.of(pylon).integrationAllows(source.item())) return null;
        var recipeType = Platform.recipeType("create:" + type);
        for (var recipe : Platform.recipes(level, "create:sequenced_assembly")) {
            if (Platform.recipeId(recipe).endsWith("_manual_only")) continue;
            var sequence = CreateApi.sequence(level, recipe, source.item().copyWithCount(1), recipeType);
            if (sequence == null) continue;
            Plan step = createRecipe(pylon, level, kind, sequence.step(), items, fluids, true);
            if (step != null) return new Plan(step.items(), step.fluids(), ItemStack.EMPTY, sequence.advance(), step.fluidResults());
        }
        return null;
    }

    private static Plan simple(ItemInput item, int count, ItemStack result) {
        return new Plan(List.of(new ItemUse(item, count, false)), List.of(), result, () -> List.of(result), List.of());
    }

    private static void addFluid(List<FluidInput> fluids, PylonBlockEntityBase pylon) {
        var fluid = Platform.storedFluid(pylon);
        if (fluid != null) fluids.add(fluid);
    }

    private static Plan createRecipe(PylonBlockEntityBase pylon, ServerLevel server, CreateMachine kind,
                                     Recipe<?> recipe, List<ItemInput> items, List<FluidInput> fluids) {
        return createRecipe(pylon, server, kind, recipe, items, fluids, false);
    }

    private static Plan createRecipe(PylonBlockEntityBase pylon, ServerLevel server, CreateMachine kind,
                                     Recipe<?> recipe, List<ItemInput> items, List<FluidInput> fluids, boolean sequenced) {
        List<Ingredient> ingredients = Platform.ingredients(recipe);
        List<?> fluidIngredients = CreateApi.fluidIngredients(recipe);
        if (ingredients.isEmpty() && fluidIngredients.isEmpty()) return null;
        var usedItems = new ArrayList<ItemUse>();
        if (kind == CreateMachine.DEPLOYER) {
            if (ingredients.size() != 2 || !sequenced && !ingredients.get(0).test(items.get(0).item()) ||
                !ingredients.get(1).test(items.get(1).item())) return null;
            usedItems.add(new ItemUse(items.get(0), 1, false));
            if (!CreateApi.keepHeld(recipe)) usedItems.add(new ItemUse(items.get(1), 1, items.get(1).item().isDamageableItem()));
        } else if (sequenced) {
            usedItems.add(new ItemUse(items.get(0), 1, false));
        } else {
            var matched = allocateItems(pylon, ingredients, items);
            if (matched == null) return null;
            usedItems.addAll(matched);
        }
        int[] fluidUse = IngredientAllocation.match(fluidIngredients.stream().mapToInt(Platform::fluidRequirement).toArray(),
            fluids.stream().mapToInt(FluidInput::amount).toArray(),
            (ingredient, source) -> Platform.matchesFluid(fluidIngredients.get(ingredient), fluids.get(source)));
        if (fluidUse == null || !heatMatches(pylon, server, CreateApi.requiredHeat(recipe))) return null;
        var usedFluids = new ArrayList<FluidUse>();
        for (int i = 0; i < fluids.size(); i++) {
            if (fluidUse[i] > 0) usedFluids.add(new FluidUse(fluids.get(i), fluidUse[i]));
        }
        return new Plan(usedItems, usedFluids, CreateApi.preview(recipe), () -> CreateApi.roll(server, recipe),
            CreateApi.fluidResults(recipe));
    }

    private static List<ItemUse> allocateItems(PylonBlockEntityBase pylon, List<Ingredient> ingredients, List<ItemInput> items) {
        var access = PylonIntegrationAccess.of(pylon);
        var sources = items.stream().filter(item -> !item.item().isEmpty() && access.integrationAllows(item.item())).toList();
        int[] demand = new int[ingredients.size()];
        Arrays.fill(demand, 1);
        int[] use = IngredientAllocation.match(demand, sources.stream().mapToInt(ItemInput::available).toArray(),
            (ingredient, source) -> ingredients.get(ingredient).test(sources.get(source).item()));
        if (use == null) return null;
        var matched = new ArrayList<ItemUse>();
        for (int i = 0; i < sources.size(); i++) {
            if (use[i] > 0) matched.add(new ItemUse(sources.get(i), use[i], false));
        }
        return matched;
    }

    private static boolean heatMatches(PylonBlockEntityBase pylon, ServerLevel level, Enum<?> requirement) {
        if (requirement == null || requirement.name().equals("NONE")) return true;
        BlockPos origin = pylon.getBlockPos();
        if (CreateApi.suppliesHeat(level, origin.below(2), requirement)) return true;
        for (Direction direction : Direction.values()) {
            if (CreateApi.suppliesHeat(level, origin.relative(direction), requirement)) return true;
        }
        return false;
    }

    private static Plan fanPlan(PylonBlockEntityBase source, ServerLevel level, PylonBlockEntityBase catalyst) {
        var input = ItemInput.from(source);
        if (input.item().isEmpty()) return null;
        String mode = fanMode(catalyst);
        if (mode == null) return null;
        var fan = CreateApi.fanType(mode);
        ItemStack item = input.item().copyWithCount(1);
        if (!CreateApi.canFan(fan, item, level)) return null;
        return new Plan(List.of(new ItemUse(input, 1, false)), List.of(), ItemStack.EMPTY,
            () -> CreateApi.fan(fan, item, level), List.of());
    }

    private static String fanMode(PylonBlockEntityBase catalyst) {
        var liquid = Platform.storedFluid(catalyst);
        if (liquid != null) {
            if (liquid.fluid() == Fluids.LAVA || Platform.fluidTagged(liquid.fluid(), "create:fan_processing_catalysts/blasting")) return "BLASTING";
            if (liquid.fluid() == Fluids.WATER || Platform.fluidTagged(liquid.fluid(), "create:fan_processing_catalysts/splashing")) return "SPLASHING";
        }
        var item = catalyst.getStoredItem();
        if (item.is(Items.LAVA_BUCKET)) return "BLASTING";
        if (item.is(Items.WATER_BUCKET)) return "SPLASHING";
        if (item.getItem() instanceof BlockItem block) {
            var placed = block.getBlock();
            if (placed == Blocks.SOUL_CAMPFIRE || Platform.blockTagged(placed, "create:fan_processing_catalysts/haunting")) return "HAUNTING";
            if (placed == Blocks.CAMPFIRE || Platform.blockTagged(placed, "create:fan_processing_catalysts/smoking")) return "SMOKING";
            if (Platform.blockTagged(placed, "create:fan_processing_catalysts/blasting")) return "BLASTING";
        }
        return null;
    }

    private static boolean run(PylonBlockEntityBase pylon, ServerLevel server, BlockPos target,
                               java.util.function.BiFunction<ItemStack, Boolean, ItemStack> output,
                               Plan plan, CreateMachine kind) {
        var access = PylonIntegrationAccess.of(pylon);
        var state = access.integrations();
        if ((plan.fluidResults().isEmpty() || !plan.display().isEmpty()) && output == null) return false;
        if (!plan.display().isEmpty() && !output.apply(plan.display().copy(), true).isEmpty()) return false;
        for (Object fluid : plan.fluidResults()) {
            if (Platform.insertFluid(server, target, pylon.workDirection().getOpposite(), fluid, true) < Platform.fluidAmount(fluid)) return false;
        }
        var remainders = new ArrayList<ItemStack>();
        for (ItemUse use : plan.items()) {
            if (use.damage()) continue;
            var perItem = Platform.craftingRemainders(server, use.input().item());
            for (int i = 0; i < use.count(); i++) remainders.addAll(perItem);
        }
        if (remainders.stream().anyMatch(item -> !allowsOutput(pylon, item))) return false;
        var results = new ArrayList<ItemStack>();
        if (!access.integrationFuel(server, null, () -> {
            var rolled = plan.results().get();
            if (rolled.stream().anyMatch(item -> !allowsOutput(pylon, item))) return false;
            if (!consume(plan)) return false;
            results.addAll(rolled);
            return true;
        })) return false;
        for (ItemStack item : results) addOutput(access, item);
        for (ItemStack remainder : remainders) addOutput(access, remainder);
        for (ItemUse use : plan.items()) {
            if (use.damage()) {
                ItemStack tool = use.input().item().copyWithCount(1);
                wear(tool);
                if (!tool.isEmpty() && !use.input().pylon().isCreativeStorage()) {
                    PylonIntegrationAccess.of(use.input().pylon()).integrationRestore(tool);
                }
            }
        }
        for (Object fluid : plan.fluidResults()) {
            if (Platform.fluidAmount(fluid) > 0) state.pendingFluids.add(Platform.writeFluid(server, fluid));
        }
        if (kind == CreateMachine.SANDPAPER) {
            ItemStack paper = state.machine(server).copy();
            wear(paper);
            state.setMachine(paper);
            if (paper.isEmpty()) clearAuxiliaries(pylon);
        }
        if (output != null) access.integrationFlush(output);
        state.pendingItems = !access.integrationOutputBuffer().isEmpty();
        flushFluids(pylon, server, target, state);
        access.integrationSync();
        return access.integrationOutputBuffer().isEmpty() && state.pendingFluids.isEmpty() && state.installed();
    }

    private static void wear(ItemStack tool) {
        tool.setDamageValue(tool.getDamageValue() + 1);
        if (tool.getDamageValue() >= tool.getMaxDamage()) tool.shrink(1);
    }

    static void addOutput(PylonIntegrationAccess access, ItemStack stack) {
        for (int remaining = stack.getCount(); !stack.isEmpty() && remaining > 0; remaining -= stack.getMaxStackSize()) {
            access.integrationOutputBuffer().add(stack.copyWithCount(Math.min(remaining, stack.getMaxStackSize())));
        }
    }

    private static boolean consume(Plan plan) {
        for (ItemUse use : plan.items()) {
            var access = PylonIntegrationAccess.of(use.input().pylon());
            if (access.integrationExtract(use.input().item(), use.count(), true) != use.count()) return false;
        }
        for (FluidUse use : plan.fluids()) {
            if (Platform.moveFluid(use.input(), use.amount(), false, true) != use.amount()) return false;
        }
        var items = new ArrayList<ItemUse>();
        var fluids = new ArrayList<FluidUse>();
        boolean complete = false;
        try {
            for (ItemUse use : plan.items()) {
                var access = PylonIntegrationAccess.of(use.input().pylon());
                int count = (int) access.integrationExtract(use.input().item(), use.count(), false);
                if (count > 0) items.add(new ItemUse(use.input(), count, use.damage()));
                if (count != use.count()) return false;
            }
            for (FluidUse use : plan.fluids()) {
                int amount = Platform.moveFluid(use.input(), use.amount(), false, false);
                if (amount > 0) fluids.add(new FluidUse(use.input(), amount));
                if (amount != use.amount()) return false;
            }
            complete = true;
            return true;
        } finally {
            if (!complete) {
                for (ItemUse use : items) {
                    if (!use.input().pylon().isCreativeStorage()) {
                        PylonIntegrationAccess.of(use.input().pylon()).integrationRestore(use.input().item().copyWithCount(use.count()));
                    }
                }
                for (FluidUse use : fluids) {
                    if (!use.input().pylon().isCreativeStorage()) Platform.moveFluid(use.input(), use.amount(), true, false);
                }
            }
        }
    }

    private static void flushFluids(PylonBlockEntityBase pylon, ServerLevel server, BlockPos target, IntegrationState state) {
        boolean changed = false;
        var pending = state.pendingFluids.listIterator();
        while (pending.hasNext()) {
            Object fluid = Platform.readFluid(server, pending.next());
            int amount = Platform.fluidAmount(fluid);
            int inserted = amount > 0 ? Platform.insertFluid(server, target, pylon.workDirection().getOpposite(), fluid, false) : 0;
            if (amount == 0 || inserted >= amount) pending.remove();
            else if (inserted > 0) pending.set(Platform.writeFluid(server, Platform.fluidWithAmount(fluid, amount - inserted)));
            changed |= amount == 0 || inserted > 0;
        }
        if (changed) PylonIntegrationAccess.of(pylon).integrationSync();
    }
}
