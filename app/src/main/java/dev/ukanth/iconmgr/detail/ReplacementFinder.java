package dev.ukanth.iconmgr.detail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Exact activity mappings first, then other activities in the package and drawable name matches. */
final class ReplacementFinder {
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private final List<IconItem> exact = new ArrayList<>();
    private final List<IconItem> similar = new ArrayList<>();
    private final String component;
    private final String packagePrefix;
    private final String query;

    ReplacementFinder(String component, String label) {
        this.component = component;
        packagePrefix = component.substring(0, component.indexOf('/') + 1);
        String base = label.replaceFirst("(?i)\\s+(lite|pro|free)$", "");
        query = normalize(base);
    }

    private static String normalize(String name) {
        return SEPARATORS.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    private boolean matchesName(String drawable) {
        if (query.isEmpty()) return false;
        String name = drawable.toLowerCase(Locale.ROOT);
        String compact = normalize(name);
        if (!compact.contains(query)) return false;
        if (compact.equals(query)) return true;
        // Accept words and multi-word names, but not "geminiman" for "Gemini".
        String[] words = SEPARATORS.split(name);
        for (int i = 0; i < words.length; i++) {
            String part = "";
            for (int j = i; j < words.length && part.length() < query.length(); j++) {
                part += words[j];
                if (part.equals(query)) return true;
            }
        }
        return compact.startsWith(query) && compact.substring(query.length()).matches("[0-9]+");
    }

    void addPack(String pkg, String name, Map<String, String> mappings, List<String> extras) {
        String mapped = mappings.get(component);
        if (mapped != null) exact.add(IconItem.replacement(pkg, mapped, name));

        Set<String> related = new HashSet<>();
        for (Map.Entry<String, String> entry : mappings.entrySet()) {
            if (entry.getKey().startsWith(packagePrefix)) related.add(entry.getValue());
        }
        Set<String> names = new HashSet<>(mappings.values());
        names.addAll(extras);
        names.remove(mapped);
        List<String> matches = new ArrayList<>();
        for (String drawable : names) {
            if (related.contains(drawable) || matchesName(drawable)) {
                matches.add(drawable);
            }
        }
        Collections.sort(matches, (a, b) -> {
            int priority = Boolean.compare(related.contains(b), related.contains(a));
            if (priority != 0) return priority;
            int length = Integer.compare(a.length(), b.length());
            return length != 0 ? length : a.compareTo(b);
        });
        for (int i = 0; i < Math.min(12, matches.size()); i++) {
            similar.add(IconItem.replacement(pkg, matches.get(i), name));
        }
    }

    int exactCount() {
        return exact.size();
    }

    List<IconItem> items() {
        List<IconItem> result = new ArrayList<>(exact);
        result.addAll(similar);
        return result;
    }
}
