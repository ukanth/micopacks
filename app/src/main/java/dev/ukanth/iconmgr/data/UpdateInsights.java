package dev.ukanth.iconmgr.data;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import dev.ukanth.iconmgr.dao.IPObj;
import dev.ukanth.iconmgr.dao.PackSnapshot;
import dev.ukanth.iconmgr.dao.PackUpdate;
import dev.ukanth.iconmgr.iconpack.AppFilter;
import dev.ukanth.iconmgr.iconpack.InstalledApps;

final class UpdateInsights {
    private UpdateInsights() {}

    // Component names contain no line breaks. The first character records coverage.
    static PackSnapshot snapshot(IPObj pack, InstalledApps apps, AppFilter filter) {
        PackSnapshot result = new PackSnapshot();
        result.packPkg = pack.getIconPkg();
        result.versionCode = pack.getVersionCode();
        result.appsHash = apps.getHash();
        result.total = pack.getTotal();
        StringBuilder coverage = new StringBuilder();
        for (String component : apps.getComponents()) {
            coverage.append(filter.covers(component) ? '+' : '-').append(component).append('\n');
        }
        result.coverage = coverage.toString();
        return result;
    }

    static PackUpdate compare(PackSnapshot previous, PackSnapshot current, Set<String> personal) {
        if (previous == null || previous.versionCode >= current.versionCode) return null;
        Map<String, Boolean> old = new HashMap<>();
        for (String line : previous.coverage.split("\n")) {
            if (!line.isEmpty()) old.put(line.substring(1), line.charAt(0) == '+');
        }
        PackUpdate change = new PackUpdate();
        change.packPkg = current.packPkg;
        change.iconDelta = current.total - previous.total;
        StringBuilder gained = new StringBuilder();
        StringBuilder lost = new StringBuilder();
        for (String line : current.coverage.split("\n")) {
            if (line.isEmpty()) continue;
            String component = line.substring(1);
            Boolean before = old.get(component);
            if (before == null) continue;
            boolean after = line.charAt(0) == '+';
            change.compared++;
            if (before) change.before++;
            if (after) change.after++;
            if (before == after) continue;
            StringBuilder list = after ? gained : lost;
            if (personal.contains(component)) {
                change.personalCount++;
                list.append('*');
            }
            list.append(component).append('\n');
        }
        change.gained = gained.toString();
        change.lost = lost.toString();
        return change;
    }
}
