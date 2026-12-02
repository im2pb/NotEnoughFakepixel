package com.nef.notenoughfakepixel.features.inventory.search;

import com.nef.notenoughfakepixel.features.skyblock.qol.itemdisplay.SkyblockRarity;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class SearchMatcher {
    private static final int MAX_CACHED_STACKS = 1024;
    private static final int MAX_SEARCHABLE_CHARS = 8192;
    private static final int MAX_LORE_LINES = 96;
    private static final int MAX_LINE_LENGTH = 256;
    private final Map<ItemStack, CacheEntry> cache = new IdentityHashMap<>();
    private String cachedRawQuery;
    private QueryTerm[] cachedTerms = {};

    void clear() {
        cache.clear();
    }

    boolean matches(ItemStack stack, String query) {
        if (stack.isEmpty()) return false;
        QueryTerm[] terms = getTerms(query);
        if (terms.length == 0) return true;
        CacheEntry entry = cache.get(stack);
        if (entry == null || !entry.matchesStack(stack)) {
            if (cache.size() >= MAX_CACHED_STACKS) cache.clear();
            entry = new CacheEntry(stack);
            cache.put(stack, entry);
        }
        int count = stack.getCount();
        if (entry.evaluatedTerms == terms && entry.evaluatedCount == count) return entry.matched;
        entry.evaluatedTerms = terms;
        entry.evaluatedCount = count;
        for (QueryTerm term : terms) {
            if (term.matches(entry, count) == term.negative) {
                entry.matched = false;
                return false;
            }
        }
        entry.matched = true;
        return true;
    }

    private QueryTerm[] getTerms(String rawQuery) {
        String safeRawQuery = limit(rawQuery, MAX_SEARCHABLE_CHARS);
        if (safeRawQuery.equals(cachedRawQuery)) return cachedTerms;
        cachedRawQuery = safeRawQuery;
        String query = normalize(safeRawQuery);
        if (query.isEmpty()) {
            cachedTerms = new QueryTerm[0];
            return cachedTerms;
        }

        List<String> tokens = tokenize(query);
        List<QueryTerm> parsed = new ArrayList<>(tokens.size());
        for (String token : tokens) {
            QueryTerm term = parseTerm(token);
            if (term != null) parsed.add(term);
        }
        cachedTerms = parsed.toArray(new QueryTerm[0]);
        return cachedTerms;
    }

    private static List<String> tokenize(String query) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        boolean escaped = false;

        for (int i = 0; i < query.length(); i++) {
            char c = query.charAt(i);
            if (escaped) {
                if (c == '"' || c == '\\') current.append(c);
                else current.append('\\').append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                quoted = !quoted;
            } else if (Character.isWhitespace(c) && !quoted) {
                addToken(tokens, current);
            } else {
                current.append(c);
            }
        }
        if (escaped) current.append('\\');
        addToken(tokens, current);
        return tokens;
    }

    private static void addToken(List<String> tokens, StringBuilder current) {
        if (current.length() > 0) tokens.add(current.toString());
        current.setLength(0);
    }

    private static QueryTerm parseTerm(String rawToken) {
        if ("-".equals(rawToken)) return null;
        boolean negative = rawToken.charAt(0) == '-';
        String token = negative ? rawToken.substring(1) : rawToken;

        int kind = QueryTerm.TEXT;
        String value = token;
        int colon = token.indexOf(':');
        if (colon > 0) {
            switch (token.substring(0, colon)) {
                case "name": kind = QueryTerm.NAME; break;
                case "lore": kind = QueryTerm.LORE; break;
                case "id": kind = QueryTerm.ID; break;
                case "meta": kind = QueryTerm.META; break;
                case "type": kind = QueryTerm.TYPE; break;
                case "rarity": kind = QueryTerm.RARITY; break;
                case "count":
                    CountFilter filter = CountFilter.parse(token.substring(colon + 1));
                    return filter == null ? null : new QueryTerm(QueryTerm.COUNT, "", negative, filter);
                default: break;
            }
            if (kind != QueryTerm.TEXT) value = token.substring(colon + 1);
        }

        String normalized = normalize(value);
        if (normalized.isEmpty()) return null;
        return new QueryTerm(kind, normalized, negative, null);
    }


    private static String normalize(String text) {
        return Formatting.strip(limit(text, MAX_SEARCHABLE_CHARS)).toLowerCase(Locale.ROOT).strip();
    }

    private static String limit(String text, int length) {
        return text == null ? "" : text.length() <= length ? text : text.substring(0, length);
    }

    private static final class QueryTerm {
        private static final int TEXT = 0;
        private static final int NAME = 1;
        private static final int LORE = 2;
        private static final int ID = 3;
        private static final int META = 4;
        private static final int TYPE = 5;
        private static final int RARITY = 6;
        private static final int COUNT = 7;

        private final int kind;
        private final String value;
        private final boolean negative;
        private final CountFilter countFilter;

        private QueryTerm(int kind, String value, boolean negative, CountFilter countFilter) {
            this.kind = kind;
            this.value = value;
            this.negative = negative;
            this.countFilter = countFilter;
        }

        private boolean matches(CacheEntry entry, int stackSize) {
            switch (kind) {
                case NAME: return entry.name.contains(value);
                case LORE: return entry.loreText.contains(value);
                case ID: return entry.id.contains(value);
                case META: return String.valueOf(entry.damage).equals(value);
                case TYPE: return entry.type.contains(value);
                case RARITY: return entry.rarity.equals(value);
                case COUNT: return countFilter.matches(stackSize);
                default: return entry.all.contains(value);
            }
        }
    }

    private static final class CountFilter {
        private static final int EQ = 0;
        private static final int GT = 1;
        private static final int GTE = 2;
        private static final int LT = 3;
        private static final int LTE = 4;
        private final int operator;
        private final int value;

        private CountFilter(int operator, int value) {
            this.operator = operator;
            this.value = value;
        }

        private static CountFilter parse(String raw) {
            if (raw == null || raw.trim().isEmpty()) return null;
            String input = raw.trim();
            int operator = EQ;
            if (input.startsWith(">=")) { operator = GTE; input = input.substring(2); }
            else if (input.startsWith("<=")) { operator = LTE; input = input.substring(2); }
            else if (input.startsWith(">")) { operator = GT; input = input.substring(1); }
            else if (input.startsWith("<")) { operator = LT; input = input.substring(1); }
            else if (input.startsWith("=")) input = input.substring(1);
            try {
                int value = Integer.parseInt(input.trim());
                return value < 0 ? null : new CountFilter(operator, value);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        private boolean matches(int count) {
            switch (operator) {
                case GT: return count > value;
                case GTE: return count >= value;
                case LT: return count < value;
                case LTE: return count <= value;
                default: return count == value;
            }
        }
    }


    private static final class CacheEntry {
        private final Text customName;
        private final Text itemName;
        private final LoreComponent lore;
        private final NbtComponent customData;
        private final int damage;
        private final String all;
        private final String name;
        private final String loreText;
        private final String id;
        private final String type;
        private final String rarity;
        private QueryTerm[] evaluatedTerms;
        private int evaluatedCount;
        private boolean matched;

        private CacheEntry(ItemStack stack) {
            customName = stack.get(DataComponentTypes.CUSTOM_NAME);
            itemName = stack.get(DataComponentTypes.ITEM_NAME);
            lore = stack.get(DataComponentTypes.LORE);
            customData = stack.get(DataComponentTypes.CUSTOM_DATA);
            damage = stack.getDamage();
            name = normalize(limit(stack.getName().getString(), MAX_LINE_LENGTH));
            id = normalize(Registries.ITEM.getRawId(stack.getItem()) + " "
                    + Registries.ITEM.getId(stack.getItem()) + " " + SkyblockItemData.id(customData));
            type = name + " " + id;

            StringBuilder searchableLore = new StringBuilder();
            if (lore != null) {
                List<Text> lines = lore.lines();
                int head = lines.size() > MAX_LORE_LINES ? MAX_LORE_LINES - 1 : lines.size();
                for (int i = 0; i < head && searchableLore.length() < MAX_SEARCHABLE_CHARS; i++) {
                    searchableLore.append(' ').append(limit(lines.get(i).getString(), MAX_LINE_LENGTH));
                }
                if (lines.size() > MAX_LORE_LINES) {
                    searchableLore.append(' ').append(limit(lines.getLast().getString(), MAX_LINE_LENGTH));
                }
            }
            loreText = normalize(searchableLore.toString());
            all = name + " " + id + " " + loreText;
            var parsedRarity = SkyblockRarity.of(stack);
            rarity = parsedRarity == null ? "none" : parsedRarity.name().toLowerCase(Locale.ROOT);
        }

        private boolean matchesStack(ItemStack stack) {
            return customName == stack.get(DataComponentTypes.CUSTOM_NAME)
                    && itemName == stack.get(DataComponentTypes.ITEM_NAME)
                    && lore == stack.get(DataComponentTypes.LORE)
                    && customData == stack.get(DataComponentTypes.CUSTOM_DATA)
                    && damage == stack.getDamage();
        }
    }
}
