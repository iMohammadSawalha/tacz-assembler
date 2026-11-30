package com.taczassembler.crafting;

import com.tacz.guns.crafting.GunSmithTableIngredient;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.item.ItemStack;

public record InputAllocation(int[] consumed, int[] missing) {
    public static InputAllocation plan(List<ItemStack> stacks, List<GunSmithTableIngredient> ingredients) {
        return plan(stacks, ingredients, 1);
    }

    /** Plans {@code batches} batches at once; {@code missing} is the shortfall for all of them. */
    public static InputAllocation plan(List<ItemStack> stacks, List<GunSmithTableIngredient> ingredients, int batches) {
        int inputCount = stacks.size();
        int source = 0;
        int firstInput = 1;
        int firstIngredient = firstInput + inputCount;
        int sink = firstIngredient + ingredients.size();
        int[][] capacity = new int[sink + 1][sink + 1];

        for (int input = 0; input < inputCount; input++) {
            ItemStack stack = stacks.get(input);
            if (stack.isEmpty()) {
                continue;
            }
            int node = firstInput + input;
            capacity[source][node] = stack.getCount();
            for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
                if (ingredients.get(ingredient).getIngredient().test(stack)) {
                    capacity[node][firstIngredient + ingredient] = stack.getCount();
                }
            }
        }
        for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
            capacity[firstIngredient + ingredient][sink] = Math.max(0, ingredients.get(ingredient).getCount() * batches);
        }

        // Residual edges let a specific requirement reclaim an item provisionally
        // assigned to a broader tag or alternative.
        int[] parent = new int[sink + 1];
        while (findPath(capacity, parent, source, sink)) {
            int moved = Integer.MAX_VALUE;
            for (int node = sink; node != source; node = parent[node]) {
                moved = Math.min(moved, capacity[parent[node]][node]);
            }
            for (int node = sink; node != source; node = parent[node]) {
                capacity[parent[node]][node] -= moved;
                capacity[node][parent[node]] += moved;
            }
        }

        int[] consumed = new int[inputCount];
        for (int input = 0; input < inputCount; input++) {
            consumed[input] = capacity[firstInput + input][source];
        }
        int[] missing = new int[ingredients.size()];
        for (int ingredient = 0; ingredient < missing.length; ingredient++) {
            missing[ingredient] = capacity[firstIngredient + ingredient][sink];
        }
        return new InputAllocation(consumed, missing);
    }

    private static boolean findPath(int[][] capacity, int[] parent, int source, int sink) {
        Arrays.fill(parent, -1);
        parent[source] = source;
        ArrayDeque<Integer> pending = new ArrayDeque<>();
        pending.add(source);
        while (!pending.isEmpty()) {
            int node = pending.remove();
            for (int next = 0; next < parent.length; next++) {
                if (capacity[node][next] > 0 && parent[next] < 0) {
                    parent[next] = node;
                    if (next == sink) {
                        return true;
                    }
                    pending.add(next);
                }
            }
        }
        return false;
    }

    public int firstMissing() {
        for (int ingredient = 0; ingredient < missing.length; ingredient++) {
            if (missing[ingredient] > 0) {
                return ingredient;
            }
        }
        return -1;
    }
}
