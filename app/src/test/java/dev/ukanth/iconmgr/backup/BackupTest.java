package dev.ukanth.iconmgr.backup;

import org.junit.Test;
import java.util.ArrayList;
import dev.ukanth.iconmgr.dao.ApplyEvent;

import static org.junit.Assert.*;

public class BackupTest {
    private final Backup file = Backup.empty();

    private Backup roundTrip() {
        return Backup.parse(Backup.JSON.toJson(file));
    }

    @Test
    public void portableReferencesAndOptionalHistory() {
        Backup.Pack pack = new Backup.Pack("Delta", true);
        pack.icons.add("micopacks");
        file.packs.put("website.leifs.delta", pack);
        file.layout.put("apps", "chrome/Main\nmail/Activity");
        file.settings.put("theme_mode", "dark");
        file.myApps.add("chrome/Main");
        Backup copy = roundTrip();
        assertNull(copy.history);
        assertEquals(file.layout, copy.layout);
        assertEquals(file.settings, copy.settings);
        assertEquals(file.myApps, copy.myApps);
        assertEquals(pack.icons, copy.packs.get("website.leifs.delta").icons);
        file.history = new Backup.Log();
        file.history.applies = new ArrayList<>();
        file.history.updates = new ArrayList<>();
        file.history.uninstalled = new ArrayList<>();
        ApplyEvent event = new ApplyEvent("website.leifs.delta", "Delta", null, 123);
        event.id = 91;
        file.history.applies.add(event);
        assertEquals(0, roundTrip().history.applies.get(0).id);
    }

    @Test public void rejectsUnknownVersionsAndIncompleteFiles() {
        file.version++;
        assertThrows(IllegalArgumentException.class, this::roundTrip);
        assertThrows(IllegalArgumentException.class, () -> Backup.parse("{}"));
        assertThrows(RuntimeException.class, () -> Backup.parse("{broken"));
    }

    @Test public void rejectsNonPortableOrDangerousSettings() {
        file.settings.put("use_root_tasker", "true");
        assertThrows(IllegalArgumentException.class, this::roundTrip);
        file.settings.clear();
        file.layout.put("image", "content://local/file");
        assertThrows(IllegalArgumentException.class, this::roundTrip);
        file.layout.clear();
        file.layout.put("columns", "0");
        assertThrows(IllegalArgumentException.class, this::roundTrip);
    }

    @Test public void rejectsMalformedComponentsAndPackageLinks() {
        file.myApps.add("missingactivity");
        assertThrows(IllegalArgumentException.class, this::roundTrip);
        file.myApps.clear();
        file.packs.put("id&fake=1", new Backup.Pack("Test", true));
        assertThrows(IllegalArgumentException.class, this::roundTrip);
    }
}
