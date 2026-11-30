package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.platform.GameDataAccess;
import com.nef.notenoughfakepixel.config.features.Dungeons.Terminals;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Formatting;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

final class TerminalBoard {
    static final int COLUMNS = 9;
    private static final Pattern STARTS_WITH = Pattern.compile("^What starts with ['’]([\\p{L}])['’]\\??$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SELECT_COLOR = Pattern.compile("^Select all the ([A-Z_ ]+) items!$", Pattern.CASE_INSENSITIVE);
    private static final int MAX_ORDER_NUMBER = 14;

    private TerminalBoard() {}

    static Puzzle puzzle(String title) {
        return switch (title) {
            case "Click in order!" -> new Puzzle(Type.ORDER, "");
            case "Complete the maze!" -> new Puzzle(Type.MAZE, "");
            case "Correct all the panes!" -> new Puzzle(Type.PANES, "");
            default -> {
                var letter = STARTS_WITH.matcher(title);
                if (letter.matches()) yield new Puzzle(Type.LETTER, letter.group(1).toLowerCase(Locale.ROOT));
                var color = SELECT_COLOR.matcher(title);
                if (color.matches()) {
                    String target = color.group(1).toLowerCase(Locale.ROOT).strip().replace(' ', '_');
                    if (target.equals("silver")) target = "light_gray";
                    if (GameDataAccess.dyeByName(target) != null) yield new Puzzle(Type.COLOR, target);
                }
                yield null;
            }
        };
    }

    static Hint[] solve(Puzzle puzzle, ItemStack[] stacks) {
        Hint[] hints = new Hint[stacks.length];
        Arrays.fill(hints, Hint.NONE);
        switch (puzzle.type()) {
            case ORDER -> { if (!order(stacks, hints)) return null; }
            case MAZE -> { if (!maze(stacks, hints)) return null; }
            default -> {
                boolean recognized = false;
                for (int slot = 0; slot < stacks.length; slot++) {
                    ItemStack stack = stacks[slot];
                    if (stack.isEmpty() || control(stack) || background(stack)) continue;
                    if (puzzle.type() != Type.PANES && !interior(slot)) continue;
                    if (puzzle.type() == Type.PANES && !stack.isOf(Items.RED_STAINED_GLASS_PANE)
                            && !stack.isOf(Items.LIME_STAINED_GLASS_PANE)) continue;
                    recognized = true;
                    if (stack.hasGlint()) continue;
                    boolean correct = switch (puzzle.type()) {
                        case LETTER -> plainName(stack).toLowerCase(Locale.ROOT).startsWith(puzzle.key());
                        case COLOR -> colorMatches(stack, puzzle.key());
                        case PANES -> stack.isOf(Items.RED_STAINED_GLASS_PANE);
                        default -> false;
                    };
                    if (correct) hints[slot] = Hint.NEXT;
                }
                if (!recognized) return null;
            }
        }
        return hints;
    }

    private static boolean order(ItemStack[] stacks, Hint[] hints) {
        int[] redSlots = new int[MAX_ORDER_NUMBER + 1];
        Arrays.fill(redSlots, -1);
        boolean[] seen = new boolean[redSlots.length];
        int first = MAX_ORDER_NUMBER + 1;
        boolean recognized = false;
        for (int slot = 0; slot < stacks.length; slot++) {
            ItemStack stack = stacks[slot];
            boolean pending = stack.isOf(Items.RED_STAINED_GLASS_PANE);
            if (!pending && !stack.isOf(Items.LIME_STAINED_GLASS_PANE)) continue;
            int number = stack.getCount();
            if (number <= 0 || number > MAX_ORDER_NUMBER || seen[number]) return false;
            seen[number] = true;
            recognized = true;
            if (pending) {
                redSlots[number] = slot;
                first = Math.min(first, number);
            }
        }
        if (first <= MAX_ORDER_NUMBER) {
            hints[redSlots[first]] = Hint.NEXT;
            if (first < MAX_ORDER_NUMBER && redSlots[first + 1] >= 0) hints[redSlots[first + 1]] = Hint.UPCOMING;
        }
        return recognized;
    }

    private static boolean maze(ItemStack[] stacks, Hint[] hints) {
        int[] previous = new int[stacks.length];
        Arrays.fill(previous, -1);
        var queue = new ArrayDeque<Integer>();
        int end = -1;
        for (int slot = 0; slot < stacks.length; slot++) {
            if (stacks[slot].isOf(Items.LIME_STAINED_GLASS_PANE)) {
                queue.add(slot);
                previous[slot] = slot;
                hints[slot] = Hint.PATH;
            } else if (stacks[slot].isOf(Items.RED_STAINED_GLASS_PANE)) {
                if (end >= 0) return false;
                end = slot;
            }
        }
        if (end < 0 || queue.isEmpty()) return false;
        while (previous[end] < 0 && !queue.isEmpty()) {
            int slot = queue.removeFirst();
            if (slot % COLUMNS > 0) visit(slot - 1, slot, end, stacks, previous, queue);
            if (slot % COLUMNS < COLUMNS - 1) visit(slot + 1, slot, end, stacks, previous, queue);
            visit(slot - COLUMNS, slot, end, stacks, previous, queue);
            visit(slot + COLUMNS, slot, end, stacks, previous, queue);
        }
        if (previous[end] < 0) return false;
        int next = end;
        int upcoming = -1;
        for (int at = previous[end]; at != previous[at]; at = previous[at]) {
            hints[at] = Hint.PATH;
            upcoming = next;
            next = at;
        }
        hints[end] = Hint.PATH;
        if (next != end) hints[next] = Hint.NEXT;
        if (upcoming >= 0 && upcoming != end) hints[upcoming] = Hint.UPCOMING;
        return true;
    }

    private static void visit(int slot, int from, int end, ItemStack[] stacks, int[] previous, ArrayDeque<Integer> queue) {
        if (slot < 0 || slot >= stacks.length || previous[slot] >= 0) return;
        if (slot != end && !stacks[slot].isOf(Items.WHITE_STAINED_GLASS_PANE)) return;
        previous[slot] = from;
        queue.add(slot);
    }

    static boolean control(ItemStack stack) {
        return switch (plainName(stack).toLowerCase(Locale.ROOT)) {
            case "close", "go back", "next page", "previous page" -> true;
            default -> false;
        };
    }

    static boolean background(ItemStack stack) {
        return stack.isOf(Items.BLACK_STAINED_GLASS_PANE) && plainName(stack).isEmpty();
    }

    private static String plainName(ItemStack stack) {
        return Formatting.strip(stack.getName().getString()).strip();
    }

    private static boolean interior(int slot) {
        int row = slot / COLUMNS;
        int column = slot % COLUMNS;
        return row >= 1 && row <= 4 && column >= 1 && column <= 7;
    }

    private static boolean colorMatches(ItemStack stack, String color) {
        String id = Registries.ITEM.getId(stack.getItem()).getPath();
        return switch (id) {
            case "bone_meal" -> color.equals("white");
            case "ink_sac" -> color.equals("black");
            case "lapis_lazuli" -> color.equals("blue");
            case "cocoa_beans" -> color.equals("brown");
            default -> id.equals(color + "_dye") || id.equals(color + "_stained_glass")
                    || id.equals(color + "_stained_glass_pane") || id.equals(color + "_terracotta")
                    || id.equals(color + "_wool") || id.equals(color + "_carpet");
        };
    }

    record Puzzle(Type type, String key) {}

    enum Hint { NONE, NEXT, UPCOMING, PATH }

    enum Type {
        LETTER, COLOR, ORDER, MAZE, PANES;

        boolean enabled(Terminals settings) {
            return switch (this) {
                case LETTER -> settings.dungeonsTerminalStartsWithSolver;
                case COLOR -> settings.dungeonsTerminalSelectColorsSolver;
                case ORDER -> settings.dungeonsTerminalClickInOrderSolver;
                case MAZE -> settings.dungeonsTerminalMazeSolver;
                case PANES -> settings.dungeonsTerminalCorrectPanesSolver;
            };
        }

        boolean customGui(Terminals settings) {
            return switch (this) {
                case LETTER -> settings.dungeonsCustomGuiStartsWith;
                case COLOR -> settings.dungeonsCustomGuiColors;
                case ORDER -> settings.dungeonsCustomGuiClickIn;
                case MAZE -> settings.dungeonsCustomGuiMaze;
                case PANES -> settings.dungeonsCustomGuiPanes;
            };
        }
    }
}
