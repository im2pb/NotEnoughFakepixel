package com.nef.notenoughfakepixel.features.inventory.search;

import com.nef.notenoughfakepixel.utils.ItemUtils;
import com.nef.notenoughfakepixel.variables.Rarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StringUtils;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SearchMatcher {

    private static final int MAX_CACHED_STACKS = 1024;
    private static final int CACHE_TARGET_AFTER_EVICTION = 768;
    private static final int MAX_LORE_LINES = 96;
    private static final int MAX_LINE_LENGTH = 256;
    private static final int MAX_SEARCHABLE_CHARS = 8192;

    private static final Map<ItemStack, CacheEntry> CACHE = new IdentityHashMap<>();
    private static String cachedRawQuery;
    private static QueryTerm[] cachedTerms = new QueryTerm[0];
    private static long clientTick;

    private SearchMatcher() {}

    public static boolean matches(ItemStack stack, String query) {
        if (stack == null) return false;

        QueryTerm[] terms = getTerms(query);
        if (terms.length == 0) return true;

        CacheEntry entry;
        try {
            entry = getEntry(stack);
        } catch (RuntimeException ignored) {
            return fallbackDisplayNameMatch(stack, terms);
        }

        int stackSize = stack.stackSize;
        if (entry.evaluatedTerms == terms && entry.evaluatedCount == stackSize) return entry.matched;
        entry.matched = matchesTerms(entry, terms, stackSize);
        entry.evaluatedTerms = terms;
        entry.evaluatedCount = stackSize;
        return entry.matched;
    }

    private static boolean matchesTerms(CacheEntry entry, QueryTerm[] terms, int stackSize) {
        if (entry.searchText.isEmpty()) return true;
        for (QueryTerm term : terms) {
            if (term.matches(entry, stackSize) == term.negative) return false;
        }
        return true;
    }

    public static void beginClientTick() {
        if (clientTick == Long.MAX_VALUE) {
            clientTick = 0L;
            CACHE.clear();
        } else {
            clientTick++;
        }
    }

    public static void clearCache() {
        CACHE.clear();
    }

    private static QueryTerm[] getTerms(String rawQuery) {
        String safeRawQuery = safeLimit(rawQuery, MAX_SEARCHABLE_CHARS);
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

    private static CacheEntry getEntry(ItemStack stack) {
        CacheEntry entry = CACHE.get(stack);
        if (entry != null && entry.validatedTick == clientTick) return entry;

        StackSignature signature = readSignature(stack);
        if (entry != null && entry.matches(signature)) {
            entry.validatedTick = clientTick;
            return entry;
        }

        CacheEntry updated = buildEntry(stack, signature);
        if (CACHE.size() >= MAX_CACHED_STACKS) evictCacheEntries();
        CACHE.put(stack, updated);
        return updated;
    }

    private static void evictCacheEntries() {
        CACHE.values().removeIf(entry -> clientTick - entry.validatedTick > 2L);
        if (CACHE.size() < MAX_CACHED_STACKS) return;

        Iterator<CacheEntry> iterator = CACHE.values().iterator();
        while (CACHE.size() > CACHE_TARGET_AFTER_EVICTION && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    private static StackSignature readSignature(ItemStack stack) {
        int itemId = -1;
        int metadata = 0;
        NBTTagCompound tag = null;
        int tagHash = 0;
        String displayName = safeDisplayName(stack);

        try {
            Item item = stack.getItem();
            itemId = item == null ? -1 : Item.getIdFromItem(item);
            metadata = stack.getMetadata();
            tag = stack.getTagCompound();
            tagHash = tag == null ? 0 : relevantTagFingerprint(tag);
        } catch (RuntimeException ignored) {
            tagHash = Integer.MIN_VALUE;
        }
        return new StackSignature(itemId, metadata, displayName, tag, tagHash);
    }

    private static CacheEntry buildEntry(ItemStack stack, StackSignature signature) {
        StringBuilder all = new StringBuilder(128);
        StringBuilder loreText = new StringBuilder(96);
        StringBuilder idText = new StringBuilder(64);

        appendLimited(all, signature.displayName);
        appendLimited(idText, signature.itemId < 0 ? "" : String.valueOf(signature.itemId));

        try {
            appendLimited(idText, safeLimit(ItemUtils.getInternalName(stack), MAX_LINE_LENGTH));
        } catch (RuntimeException ignored) {
        }
        appendLimited(all, idText.toString());

        String rarity = "none";
        try {
            NBTTagList lore = getLore(signature.tag);
            if (lore != null && lore.tagCount() > 0) {
                int count = lore.tagCount();
                for (int i = 0; i < loreHeadCount(count) && loreText.length() < MAX_SEARCHABLE_CHARS; i++) {
                    appendLimited(loreText, safeLimit(lore.getStringTagAt(i), MAX_LINE_LENGTH));
                }
                String lastLine = safeLimit(lore.getStringTagAt(count - 1), MAX_LINE_LENGTH);
                if (count > MAX_LORE_LINES) appendLimited(loreText, lastLine);
                if (!lastLine.isEmpty()) {
                    String cleanRarity = com.nef.notenoughfakepixel.utils.StringUtils.stripFormattingFastRarity(lastLine);
                    rarity = Rarity.fromString(cleanRarity).name().toLowerCase(Locale.ROOT);
                }
            }
        } catch (RuntimeException ignored) { }
        appendLimited(all, loreText.toString());

        return new CacheEntry(signature, normalize(all.toString()), normalize(signature.displayName),
                normalize(loreText.toString()), normalize(idText.toString()),
                normalize(signature.displayName + " " + idText), rarity, clientTick);
    }

    private static int relevantTagFingerprint(NBTTagCompound tag) {
        int hash = 1;
        try {
            if (tag.hasKey("display", 10)) {
                NBTTagCompound display = tag.getCompoundTag("display");
                if (display != null) {
                    if (display.hasKey("Name", 8)) hash = 31 * hash + safeLimit(display.getString("Name"), MAX_LINE_LENGTH).hashCode();
                    NBTTagList lore = display.getTagList("Lore", 8);
                    int count = lore.tagCount();
                    hash = 31 * hash + count;
                    for (int i = 0; i < loreHeadCount(count); i++) {
                        hash = 31 * hash + safeLimit(lore.getStringTagAt(i), MAX_LINE_LENGTH).hashCode();
                    }
                    if (count > MAX_LORE_LINES) {
                        hash = 31 * hash + safeLimit(lore.getStringTagAt(count - 1), MAX_LINE_LENGTH).hashCode();
                    }
                }
            }
            if (tag.hasKey("ExtraAttributes", 10)) {
                NBTTagCompound extra = tag.getCompoundTag("ExtraAttributes");
                if (extra != null && extra.hasKey("id", 8)) {
                    hash = 31 * hash + safeLimit(extra.getString("id"), MAX_LINE_LENGTH).hashCode();
                }
            }
        } catch (RuntimeException ignored) {
            return Integer.MIN_VALUE;
        }
        return hash;
    }

    private static NBTTagList getLore(NBTTagCompound tag) {
        return tag == null || !tag.hasKey("display", 10) ? null : tag.getCompoundTag("display").getTagList("Lore", 8);
    }

    private static int loreHeadCount(int total) {
        return total > MAX_LORE_LINES ? MAX_LORE_LINES - 1 : total;
    }

    private static boolean fallbackDisplayNameMatch(ItemStack stack, QueryTerm[] terms) {
        String name = normalize(safeDisplayName(stack));
        if (name.isEmpty()) return true;
        for (QueryTerm term : terms) {
            if (term.kind != QueryTerm.TEXT && term.kind != QueryTerm.NAME && term.kind != QueryTerm.TYPE) continue;
            boolean match = name.contains(term.value);
            if (term.negative ? match : !match) return false;
        }
        return true;
    }

    private static String safeDisplayName(ItemStack stack) {
        try {
            if (stack == null) return "";
            return safeLimit(stack.getDisplayName(), MAX_LINE_LENGTH);
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    private static void appendLimited(StringBuilder target, String value) {
        if (value == null || value.isEmpty() || target.length() >= MAX_SEARCHABLE_CHARS) return;
        int remaining = MAX_SEARCHABLE_CHARS - target.length();
        if (remaining <= 1) return;
        target.append(' ').append(value, 0, Math.min(value.length(), remaining - 1));
    }

    private static String safeLimit(String value, int maxLength) {
        if (value == null || value.isEmpty()) return "";
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static String normalize(String value) {
        if (value == null || value.isEmpty()) return "";
        String limited = safeLimit(value, MAX_SEARCHABLE_CHARS);
        try {
            return StringUtils.stripControlCodes(limited).toLowerCase(Locale.ROOT).trim();
        } catch (RuntimeException ignored) {
            return limited.toLowerCase(Locale.ROOT).trim();
        }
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
                case NAME: return entry.nameText.contains(value);
                case LORE: return entry.loreText.contains(value);
                case ID: return entry.idText.contains(value);
                case META: return String.valueOf(entry.metadata).equals(value);
                case TYPE: return entry.typeText.contains(value);
                case RARITY: return entry.rarity.equals(value);
                case COUNT: return countFilter.matches(stackSize);
                default: return entry.searchText.contains(value);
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

    private static final class StackSignature {
        private final int itemId;
        private final int metadata;
        private final String displayName;
        private final NBTTagCompound tag;
        private final int tagHash;

        private StackSignature(int itemId, int metadata, String displayName,
                               NBTTagCompound tag, int tagHash) {
            this.itemId = itemId;
            this.metadata = metadata;
            this.displayName = displayName;
            this.tag = tag;
            this.tagHash = tagHash;
        }
    }

    private static final class CacheEntry {
        private final int itemId;
        private final int metadata;
        private final String displayName;
        private final NBTTagCompound tag;
        private final int tagHash;
        private final String searchText;
        private final String nameText;
        private final String loreText;
        private final String idText;
        private final String typeText;
        private final String rarity;
        private long validatedTick;
        private QueryTerm[] evaluatedTerms;
        private int evaluatedCount;
        private boolean matched;

        private CacheEntry(StackSignature signature, String searchText, String nameText, String loreText,
                           String idText, String typeText, String rarity, long validatedTick) {
            this.itemId = signature.itemId;
            this.metadata = signature.metadata;
            this.displayName = signature.displayName;
            this.tag = signature.tag;
            this.tagHash = signature.tagHash;
            this.searchText = searchText;
            this.nameText = nameText;
            this.loreText = loreText;
            this.idText = idText;
            this.typeText = typeText;
            this.rarity = rarity;
            this.validatedTick = validatedTick;
        }

        private boolean matches(StackSignature signature) {
            return itemId == signature.itemId && metadata == signature.metadata
                    && displayName.equals(signature.displayName) && tag == signature.tag && tagHash == signature.tagHash;
        }
    }
}
