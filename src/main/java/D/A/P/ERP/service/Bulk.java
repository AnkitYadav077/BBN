package D.A.P.ERP.service;

import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.BulkRowException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.request.BulkUpdateItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Runs a bulk request row by row through the same code the single API uses, so every rule,
 * check and audit entry is exactly the single one's. The caller holds one transaction around the
 * whole call: the first bad row throws, and every row before it is rolled back with it - a bulk
 * request is saved whole or not at all.
 */
public final class Bulk {

    private Bulk() {
    }

    public static <T, R> List<R> create(List<T> rows, Function<T, R> createOne) {
        List<R> saved = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            T row = rows.get(i);
            saved.add(onRow(i, () -> createOne.apply(row)));
        }
        return saved;
    }

    public static <T, R> List<R> update(List<BulkUpdateItem<T>> rows, BiFunction<String, T, R> updateOne) {
        requireDistinct(rows.stream().map(BulkUpdateItem::uid).toList());
        List<R> saved = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            BulkUpdateItem<T> row = rows.get(i);
            saved.add(onRow(i, () -> updateOne.apply(row.uid(), row.data())));
        }
        return saved;
    }

    public static int delete(List<String> uids, Consumer<String> deleteOne) {
        requireDistinct(uids);
        for (int i = 0; i < uids.size(); i++) {
            String uid = uids.get(i);
            onRow(i, () -> {
                deleteOne.accept(uid);
                return null;
            });
        }
        return uids.size();
    }

    /**
     * Refuses a bulk request in which a unique field repeats, before anything is saved, naming every
     * repeat and its rows at once: {@code Repeated in this request: colorName "Red" in rows 1, 3}.
     * Values are compared as the single API compares them - trimmed, inner spaces collapsed,
     * ignoring case. Rows that leave the field out (null, e.g. a partial update) are skipped.
     *
     * @param fields field name -> how to read it from a row
     */
    @SafeVarargs
    public static <T> void requireNoRepeats(List<T> rows, Map.Entry<String, Function<T, String>>... fields) {
        List<String> repeats = new ArrayList<>();
        for (Map.Entry<String, Function<T, String>> field : fields) {
            Map<String, List<Integer>> rowsByValue = new LinkedHashMap<>();
            Map<String, String> shown = new HashMap<>();
            for (int i = 0; i < rows.size(); i++) {
                String raw = field.getValue().apply(rows.get(i));
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                String key = raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
                rowsByValue.computeIfAbsent(key, k -> new ArrayList<>()).add(i + 1);
                shown.putIfAbsent(key, raw.trim().replaceAll("\\s+", " "));
            }
            rowsByValue.forEach((key, at) -> {
                if (at.size() > 1) {
                    repeats.add(field.getKey() + " \"" + shown.get(key) + "\" in rows "
                            + at.stream().map(String::valueOf).collect(Collectors.joining(", ")));
                }
            });
        }
        if (!repeats.isEmpty()) {
            throw new DuplicateResourceException("Repeated in this request: " + String.join("; ", repeats));
        }
    }

    /**
     * The same check over the {@code data} of bulk update rows.
     */
    @SafeVarargs
    public static <T> void requireNoRepeatsInUpdates(List<BulkUpdateItem<T>> rows,
                                                     Map.Entry<String, Function<T, String>>... fields) {
        // the same record twice is the more basic mistake, so it is reported first
        requireDistinct(rows.stream().map(BulkUpdateItem::uid).toList());
        requireNoRepeats(rows.stream().map(BulkUpdateItem::data).toList(), fields);
    }

    public static <T> Map.Entry<String, Function<T, String>> field(String name, Function<T, String> read) {
        return Map.entry(name, read);
    }

    // the same uid twice is almost always a mistake in the caller, and would either update a row
    // twice or fail confusingly on the second delete
    private static void requireDistinct(List<String> uids) {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < uids.size(); i++) {
            if (!seen.add(uids.get(i))) {
                throw new BulkRowException(i + 1, new BadRequestException("uid " + uids.get(i) + " is sent more than once"));
            }
        }
    }

    private static <R> R onRow(int index, java.util.function.Supplier<R> work) {
        try {
            return work.get();
        } catch (BadRequestException | DuplicateResourceException | ResourceNotFoundException e) {
            throw new BulkRowException(index + 1, e);
        }
    }
}
