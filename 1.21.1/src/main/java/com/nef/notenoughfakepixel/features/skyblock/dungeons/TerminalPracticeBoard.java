package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.platform.GameDataAccess;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

final class TerminalPracticeBoard {
    private static final List<NamedItem> LETTER_ITEMS = List.of(
            new NamedItem(Items.APPLE, "Apple"), new NamedItem(Items.ARROW, "Arrow"),
            new NamedItem(Items.BOOK, "Book"), new NamedItem(Items.BONE, "Bone"),
            new NamedItem(Items.CARROT, "Carrot"), new NamedItem(Items.COAL, "Coal"),
            new NamedItem(Items.DIAMOND, "Diamond"), new NamedItem(Items.DANDELION, "Dandelion"),
            new NamedItem(Items.EMERALD, "Emerald"), new NamedItem(Items.EGG, "Egg"),
            new NamedItem(Items.FEATHER, "Feather"), new NamedItem(Items.FLINT, "Flint"),
            new NamedItem(Items.GOLD_INGOT, "Gold Ingot"), new NamedItem(Items.GUNPOWDER, "Gunpowder"),
            new NamedItem(Items.STICK, "Stick"), new NamedItem(Items.SUGAR, "Sugar"));
    private static final DyeColor[] COLORS = DyeColor.values();

    private final int columns;
    private final int rows;
    private final TerminalBoard.Puzzle puzzle;
    private final ItemStack[] stacks = new ItemStack[TerminalBoard.COLUMNS * 6];
    private TerminalBoard.Hint[] hints;

    enum Mode {
        LETTER("Starts With"), ORDER("Click in Order"), PANES("Panes"), COLOR("Colors");

        final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    TerminalPracticeBoard(Mode mode, Random random) {
        columns = mode == Mode.PANES ? 5 : 7;
        rows = switch (mode) {
            case ORDER -> 2;
            case PANES -> 3;
            default -> 4;
        };
        Arrays.fill(stacks, ItemStack.EMPTY);
        var order = new ArrayList<Integer>(columns * rows);
        for (int cell = 0; cell < columns * rows; cell++) order.add(cell);
        Collections.shuffle(order, random);

        int targets = 4 + random.nextInt(5);
        puzzle = switch (mode) {
            case ORDER -> {
                for (int i = 0; i < order.size(); i++) {
                    stacks[slot(order.get(i))] = new ItemStack(Items.RED_STAINED_GLASS_PANE, i + 1);
                }
                yield new TerminalBoard.Puzzle(TerminalBoard.Type.ORDER, "");
            }
            case PANES -> {
                for (int i = 0; i < order.size(); i++) {
                    stacks[slot(order.get(i))] = new ItemStack(i < targets
                            ? Items.RED_STAINED_GLASS_PANE : Items.LIME_STAINED_GLASS_PANE);
                }
                yield new TerminalBoard.Puzzle(TerminalBoard.Type.PANES, "");
            }
            case LETTER -> {
                char target = LETTER_ITEMS.get(random.nextInt(LETTER_ITEMS.size())).name().charAt(0);
                var answers = LETTER_ITEMS.stream().filter(item -> item.name().charAt(0) == target).toList();
                var decoys = LETTER_ITEMS.stream().filter(item -> item.name().charAt(0) != target).toList();
                for (int i = 0; i < order.size(); i++) {
                    List<NamedItem> pool = i < targets ? answers : decoys;
                    NamedItem item = pool.get(random.nextInt(pool.size()));
                    ItemStack stack = new ItemStack(item.item());
                    stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(item.name()));
                    stacks[slot(order.get(i))] = stack;
                }
                yield new TerminalBoard.Puzzle(TerminalBoard.Type.LETTER, Character.toString(Character.toLowerCase(target)));
            }
            case COLOR -> {
                int target = random.nextInt(COLORS.length);
                for (int i = 0; i < order.size(); i++) {
                    int color = i < targets ? target : (target + 1 + random.nextInt(COLORS.length - 1)) % COLORS.length;
                    var id = Identifier.ofVanilla(GameDataAccess.dyeName(COLORS[color]) + "_wool");
                    stacks[slot(order.get(i))] = new ItemStack(Registries.ITEM.get(id));
                }
                yield new TerminalBoard.Puzzle(TerminalBoard.Type.COLOR, GameDataAccess.dyeName(COLORS[target]));
            }
        };
        hints = TerminalBoard.solve(puzzle, stacks);
    }

    int columns() { return columns; }
    int rows() { return rows; }
    ItemStack stack(int cell) { return stacks[slot(cell)]; }
    TerminalBoard.Hint hint(int cell) { return hints[slot(cell)]; }

    String instruction() {
        return switch (puzzle.type()) {
            case LETTER -> "What starts with '" + puzzle.key().toUpperCase(Locale.ROOT) + "'?";
            case COLOR -> "Select all the " + puzzle.key().replace('_', ' ').toUpperCase(Locale.ROOT) + " items!";
            case ORDER -> "Click in order!";
            case PANES -> "Correct all the panes!";
            case MAZE -> throw new IllegalStateException("Maze is not a practice mode");
        };
    }

    boolean click(int cell) {
        if (cell < 0 || cell >= columns * rows || hint(cell) != TerminalBoard.Hint.NEXT) return false;
        int slot = slot(cell);
        if (puzzle.type() == TerminalBoard.Type.PANES || puzzle.type() == TerminalBoard.Type.ORDER) {
            stacks[slot] = new ItemStack(Items.LIME_STAINED_GLASS_PANE, stacks[slot].getCount());
        } else {
            stacks[slot].set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        hints = TerminalBoard.solve(puzzle, stacks);
        return true;
    }

    boolean complete() {
        return Arrays.stream(hints).noneMatch(hint -> hint == TerminalBoard.Hint.NEXT);
    }

    private int slot(int cell) {
        return (cell / columns + 1) * TerminalBoard.COLUMNS + cell % columns + 1;
    }

    private record NamedItem(Item item, String name) {}
}
