package com.nef.notenoughfakepixel.features.skyblock.overlays.stats;

import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextVisitFactory;

import java.util.BitSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record StatActionBar(Pool health, Pool mana, Integer defense, BitSet statCharacters) {
    private static final String NUMBER = "(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)";
    private static final String START = "(?<![0-9,.])";
    private static final String POOL = START + "(" + NUMBER + ")\\h*/\\h*(" + NUMBER + ")\\h*";
    private static final Pattern HEALTH = Pattern.compile(POOL + "[❤♥]\\uFE0F?(?:\\h*\\+" + NUMBER + "[▁▂▃▄▅▆▇█])?");
    private static final Pattern MANA = Pattern.compile(POOL + "✎\\h*Mana\\b(?:\\h*(-?" + NUMBER + ")ʬ)?",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DEFENSE = Pattern.compile(START + "(" + NUMBER + ")\\h*[❇❈]\\h*Defen[cs]e\\b",
            Pattern.CASE_INSENSITIVE);

    static StatActionBar parse(Text message) {
        String plain = TextVisitFactory.removeFormattingCodes(message);
        var removed = new BitSet(plain.length());
        var hpMatch = HEALTH.matcher(plain);
        var manaMatch = MANA.matcher(plain);
        Pool health = readPool(hpMatch, false, removed);
        Pool mana = readPool(manaMatch, true, removed);
        var defMatch = DEFENSE.matcher(plain);
        Integer defense = null;
        if (defMatch.find()) {
            int value = number(defMatch.group(1));
            if (value >= 0) {
                defense = value;
                removed.set(defMatch.start(), defMatch.end());
            }
        } else if (health != null && mana != null && hpMatch.end() <= manaMatch.start()
                && plain.substring(hpMatch.end(), manaMatch.start()).isBlank()) {
            // Fakepixel leaves the middle section blank at zero defense.
            defense = 0;
        }
        return new StatActionBar(health, mana, defense, removed);
    }

    private static Pool readPool(Matcher match, boolean mana, BitSet removed) {
        if (!match.find()) return null;
        int current = number(match.group(1));
        int max = number(match.group(2));
        if (current < 0 || max <= 0) return null;
        int overflow = mana ? Math.max(0, number(match.group(3))) : Math.max(0, current - max);
        removed.set(match.start(), match.end());
        return new Pool(current, max, overflow);
    }

    private static int number(String value) {
        if (value == null) return -1;
        try {
            return Integer.parseInt(value.replace(",", ""));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    Text withoutStats(Text original) {
        if (statCharacters.isEmpty()) return original;

        String plain = TextVisitFactory.removeFormattingCodes(original);
        int from = 0;
        int to = plain.length();
        while (from < to && (statCharacters.get(from) || isSpace(plain.charAt(from)))) from++;
        while (to > from && (statCharacters.get(to - 1) || isSpace(plain.charAt(to - 1)))) to--;

        int start = from;
        int end = to;
        var result = Text.empty();
        var run = new StringBuilder();
        Style[] current = {Style.EMPTY};
        int[] offset = {0};
        TextVisitFactory.visitFormatted(original, Style.EMPTY, (index, style, codePoint) -> {
            int at = offset[0];
            offset[0] += Character.charCount(codePoint);
            if (at >= end) return false;
            if (at < start || statCharacters.get(at)) return true;
            if (!current[0].equals(style)) {
                if (!run.isEmpty()) result.append(Text.literal(run.toString()).setStyle(current[0]));
                run.setLength(0);
                current[0] = style;
            }
            run.appendCodePoint(codePoint);
            return true;
        });
        if (!run.isEmpty()) result.append(Text.literal(run.toString()).setStyle(current[0]));
        return result;
    }

    private static boolean isSpace(char value) {
        return Character.isWhitespace(value) || Character.isSpaceChar(value);
    }

    record Pool(int current, int max, int overflow) {}
}
