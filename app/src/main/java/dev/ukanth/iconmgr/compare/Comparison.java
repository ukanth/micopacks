package dev.ukanth.iconmgr.compare;

import java.util.ArrayList;
import java.util.List;

final class Comparison {
    enum Filter { ALL, MISSING, DIFFERENT }

    static final class Row {
        final String label;
        final String component;
        final boolean personal;
        final String[] icons;

        Row(String label, String component, boolean personal, String... icons) {
            this.label = label;
            this.component = component;
            this.personal = personal;
            this.icons = icons;
        }

        boolean matches(Filter filter) {
            int covered = 0;
            for (String icon : icons) if (icon != null) covered++;
            return filter == Filter.ALL || (covered < icons.length
                    && (filter == Filter.MISSING || covered > 0));
        }
    }

    final List<Row> rows = new ArrayList<>();
    final int[] covered;
    final int[] personalCovered;
    int personalCount;

    Comparison(int columns) {
        covered = new int[columns];
        personalCovered = new int[columns];
    }

    void add(Row row) {
        rows.add(row);
        if (row.personal) personalCount++;
        for (int i = 0; i < covered.length; i++) {
            if (row.icons[i] == null) continue;
            covered[i]++;
            if (row.personal) personalCovered[i]++;
        }
    }

    List<Row> filter(Filter filter, boolean personalOnly) {
        List<Row> result = new ArrayList<>();
        for (Row row : rows) {
            if ((!personalOnly || row.personal) && row.matches(filter)) result.add(row);
        }
        return result;
    }
}
