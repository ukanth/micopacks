package dev.ukanth.iconmgr.preview;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** A null list means use defaults. An explicitly empty dock stays empty. */
final class PreviewLayout {
    final List<String> grid = new ArrayList<>();
    final List<String> dock = new ArrayList<>();
    final int selected;

    PreviewLayout(List<String> installed, Set<String> personal, List<String> gridChoice,
                  List<String> dockChoice, List<String> preferredDock, int capacity) {
        boolean defaults = gridChoice == null;
        List<String> requested = new ArrayList<>();
        for (String key : defaults ? installed : gridChoice) {
            if (installed.contains(key) && (!defaults || personal.contains(key))) requested.add(key);
        }
        if (dockChoice == null) {
            for (String key : preferredDock) {
                if (installed.contains(key) && !requested.contains(key) && !dock.contains(key)) dock.add(key);
                if (dock.size() == 4) break;
            }
        } else {
            for (String key : dockChoice) if (installed.contains(key)) dock.add(key);
        }
        if (defaults && requested.isEmpty()) requested.addAll(installed);
        requested.removeAll(dock);
        selected = requested.size();
        grid.addAll(requested.subList(0, Math.min(selected, capacity)));
    }
}
