package dev.ukanth.iconmgr.data;

import org.junit.Test;

import java.util.Collections;

import dev.ukanth.iconmgr.dao.PackSnapshot;
import dev.ukanth.iconmgr.dao.PackUpdate;

import static org.junit.Assert.*;

public class UpdateInsightsTest {
    private PackSnapshot scan(long version, String coverage) {
        PackSnapshot snapshot = new PackSnapshot();
        snapshot.versionCode = version;
        snapshot.coverage = coverage;
        snapshot.total = (int) version * 10;
        return snapshot;
    }

    @Test
    public void noUpdateForFirstScanRebuildOrDowngrade() {
        PackSnapshot current = scan(3, "+a/Main\n");
        assertNull(UpdateInsights.compare(null, current, Collections.emptySet()));
        assertNull(UpdateInsights.compare(current, scan(3, "-a/Main\n"), Collections.emptySet()));
        assertNull(UpdateInsights.compare(current, scan(2, "-a/Main\n"), Collections.emptySet()));
    }

    @Test
    public void reportsSwapsAndIgnoresInstalledOrRemovedApps() {
        PackUpdate change = UpdateInsights.compare(scan(1, "+a/Main\n-b/Main\n+gone/Main\n"),
                scan(2, "+new/Main\n+b/Main\n-a/Main\n"), Collections.singleton("b/Main"));
        assertEquals(2, change.compared);
        assertEquals(1, change.before);
        assertEquals(1, change.after);
        assertEquals(1, change.personalCount);
        assertEquals("*b/Main\n", change.gained);
        assertEquals("a/Main\n", change.lost);
        assertEquals(10, change.iconDelta);
    }

    @Test
    public void noChangesWhenOnlyCatalogueGrows() {
        PackUpdate change = UpdateInsights.compare(scan(1, "+x/Main\n"), scan(2, "+x/Main\n"),
                Collections.emptySet());
        assertEquals(0, change.gainedCount());
        assertEquals(0, change.lostCount());
        assertEquals(10, change.iconDelta);
    }
}
