package net.gasharaujo.pylonintegrations;

import java.util.function.BiPredicate;

final class IngredientAllocation {
    private IngredientAllocation() {}

    static int[] match(int[] demand, int[] stock, BiPredicate<Integer, Integer> matches) {
        var available = stock.clone();
        var flow = new int[demand.length][stock.length];
        var edges = new boolean[demand.length][stock.length];
        for (int ingredient = 0; ingredient < demand.length; ingredient++) {
            long availableForIngredient = 0;
            for (int source = 0; source < stock.length; source++) {
                if (stock[source] <= 0 || !matches.test(ingredient, source)) continue;
                edges[ingredient][source] = true;
                availableForIngredient += stock[source];
            }
            if (availableForIngredient < demand[ingredient]) return null;
        }
        for (int ingredient = 0; ingredient < demand.length; ingredient++) {
            int needed = demand[ingredient];
            while (needed > 0) {
                int amount = move(ingredient, needed, available, flow, edges, new boolean[stock.length]);
                if (amount == 0) return null;
                needed -= amount;
            }
        }
        var used = new int[stock.length];
        for (int source = 0; source < used.length; source++) used[source] = stock[source] - available[source];
        return used;
    }

    private static int move(int ingredient, int limit, int[] available, int[][] flow, boolean[][] edges, boolean[] visited) {
        for (int source = 0; source < available.length; source++) {
            if (visited[source] || !edges[ingredient][source]) continue;
            int amount = Math.min(limit, available[source]);
            if (amount == 0) continue;
            available[source] -= amount;
            flow[ingredient][source] += amount;
            return amount;
        }
        for (int source = 0; source < available.length; source++) {
            if (visited[source] || !edges[ingredient][source]) continue;
            visited[source] = true;
            // An earlier ingredient can move to another compatible pylon and free this source.
            for (int other = 0; other < flow.length; other++) {
                if (other == ingredient || flow[other][source] == 0) continue;
                int amount = move(other, Math.min(limit, flow[other][source]), available, flow, edges, visited);
                if (amount == 0) continue;
                flow[other][source] -= amount;
                flow[ingredient][source] += amount;
                return amount;
            }
        }
        return 0;
    }
}
