package dev.ukanth.iconmgr.backup;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;

import androidx.preference.PreferenceManager;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.IconPackUtil;
import dev.ukanth.iconmgr.Prefs;
import dev.ukanth.iconmgr.dao.ApplyEvent;
import dev.ukanth.iconmgr.dao.FavDao;
import dev.ukanth.iconmgr.dao.FavDatabase;
import dev.ukanth.iconmgr.dao.Favorite;
import dev.ukanth.iconmgr.dao.History;
import dev.ukanth.iconmgr.dao.HistoryDao;
import dev.ukanth.iconmgr.dao.HistoryDatabase;
import dev.ukanth.iconmgr.dao.IPObj;
import dev.ukanth.iconmgr.dao.IPObjDatabase;
import dev.ukanth.iconmgr.dao.PackUpdate;

/** All operations run on the app's single database executor. */
public final class BackupStore {
    private static final String PENDING = "pending_restore";
    private static final List<String> SETTINGS = Arrays.asList("theme_mode", "dynamic_color", "notify_install",
            "notify_updates", "swipe_left", "swipe_right", "show_favorites", "enable_auto_theming",
            "preview_col", "use_launcher_menu", "sort_option");
    private static final List<String> LAYOUT = Arrays.asList("columns", "rows", "size", "labels", "light", "apps", "dock");

    private final App app = App.getInstance();
    private final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(app);
    private final SharedPreferences layout = app.getSharedPreferences("home_preview", Context.MODE_PRIVATE);
    private final HistoryDao history = app.getHistoryDao();
    private final FavDao favorites = app.getFavDao();

    Backup pending() {
        String raw = prefs.getString(PENDING, null);
        return raw == null ? Backup.empty() : Backup.parse(raw);
    }

    Map<String, IPObj> installed() {
        Map<String, IPObj> result = new HashMap<>();
        for (IPObj pack : app.getIPObjDao().getAll()) result.put(pack.getIconPkg(), pack);
        return result;
    }

    Backup export(boolean includeHistory) {
        Backup backup = Backup.empty();
        backup.packs.putAll(pending().packs);
        for (IPObj pack : installed().values()) {
            Backup.Pack entry = backup.packs.get(pack.getIconPkg());
            if (entry == null) entry = new Backup.Pack(pack.getIconName(), false);
            entry.favorite = entry.favorite || pack.isFavorite();
            backup.packs.put(pack.getIconPkg(), entry);
        }
        for (FavDao.Reference ref : favorites.references()) {
            Backup.Pack pack = backup.packs.get(ref.iconPkg);
            if (pack == null) {
                pack = new Backup.Pack(ref.iconName, false);
                backup.packs.put(ref.iconPkg, pack);
            }
            if (!pack.icons.contains(ref.Icontitle)) pack.icons.add(ref.Icontitle);
        }
        backup.myApps.addAll(Prefs.myApps());
        readSettings(prefs, SETTINGS, backup.settings);
        readSettings(layout, LAYOUT, backup.layout);
        if (includeHistory) {
            backup.history = new Backup.Log();
            backup.history.applies = history.getRecentApplies(200);
            backup.history.uninstalled = history.getAll();
            backup.history.updates = history.recentUpdates();
        }
        return backup;
    }

    private static void readSettings(SharedPreferences source, List<String> keys, Map<String, String> target) {
        Map<String, ?> all = source.getAll();
        for (String key : keys) if (all.containsKey(key)) target.put(key, String.valueOf(all.get(key)));
    }

    private static SharedPreferences.Editor settings(SharedPreferences target, List<String> keys,
                                                      Map<String, String> values, boolean replace) {
        SharedPreferences.Editor editor = target.edit();
        for (String key : keys) {
            if (!replace && target.contains(key)) continue;
            String value = values.get(key);
            if (value == null) {
                if (replace) editor.remove(key);
            } else if (key.equals("columns") || key.equals("rows") || key.equals("size")) {
                editor.putInt(key, Integer.parseInt(value));
            } else if ("true".equals(value) || "false".equals(value)) {
                editor.putBoolean(key, Boolean.parseBoolean(value));
            } else {
                editor.putString(key, value);
            }
        }
        return editor;
    }

    void restore(Backup backup, boolean replace) {
        Map<String, IPObj> installed = installed();
        Backup waiting = replace ? Backup.empty() : pending();
        Set<String> selected = replace ? new HashSet<>() : Prefs.myApps();
        selected.addAll(backup.myApps);
        // Keep the existing data until all imported rows have been processed successfully.
        IPObjDatabase.getInstance(app).runInTransaction(() ->
                FavDatabase.getInstance(app).runInTransaction(() ->
                        HistoryDatabase.getInstance(app).runInTransaction(() -> {
                            if (replace) {
                                favorites.clearFavorites();
                                for (IPObj pack : installed.values()) {
                                    if (pack.isFavorite()) app.getIPObjDao().setFavorite(pack.getIconPkg(), false);
                                }
                            }
                            applyPacks(backup, installed, waiting);
                            // Reject a combined queue that would be unreadable on the next sync.
                            if (!waiting.packs.isEmpty()) Backup.parse(Backup.JSON.toJson(waiting));
                            if (backup.history != null) restoreHistory(backup.history, new HashSet<>(installed.keySet()), replace);
                        })));
        settings(layout, LAYOUT, backup.layout, replace).apply();
        settings(prefs, SETTINGS, backup.settings, replace)
                .putStringSet("my_apps", selected).putString(PENDING, serializePending(waiting)).apply();
    }

    private String serializePending(Backup waiting) {
        return waiting.packs.isEmpty() ? null : Backup.JSON.toJson(waiting);
    }

    private void applyPacks(Backup backup, Map<String, IPObj> installed, Backup waiting) {
        IconPackUtil util = new IconPackUtil();
        for (Map.Entry<String, Backup.Pack> entry : backup.packs.entrySet()) {
            String pkg = entry.getKey();
            Backup.Pack source = entry.getValue();
            IPObj pack = installed.get(pkg);
            Backup.Pack remaining = waiting.packs.get(pkg);
            if (remaining == null) remaining = new Backup.Pack(source.name, false);
            if (pack == null) {
                remaining.favorite = remaining.favorite || source.favorite;
                for (String icon : source.icons) if (!remaining.icons.contains(icon)) remaining.icons.add(icon);
                waiting.packs.put(pkg, remaining);
                continue;
            }
            if (source.favorite) app.getIPObjDao().setFavorite(pkg, true);
            for (String drawable : source.icons) {
                if (favorites.isFavorite(pkg, drawable, pack.getIconName())) continue;
                Bitmap bitmap = util.loadIcon(pkg, drawable);
                if (bitmap == null) {
                    if (!remaining.icons.contains(drawable)) remaining.icons.add(drawable);
                    continue;
                }
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)) throw new IllegalStateException();
                favorites.insertFavorite(new Favorite(pkg, pack.getIconName(), drawable, bytes.toByteArray()));
            }
            if (!remaining.icons.isEmpty()) waiting.packs.put(pkg, remaining);
        }
    }

    /** Retry missing references when a pack is installed or updated. */
    public static void retryPending() {
        App app = App.getInstance();
        if (!PreferenceManager.getDefaultSharedPreferences(app).contains(PENDING)) return;
        app.getDbExecutor().execute(() -> {
            BackupStore store = new BackupStore();
            Backup waiting = Backup.empty();
            try {
                store.applyPacks(store.pending(), store.installed(), waiting);
                store.prefs.edit().putString(PENDING, store.serializePending(waiting)).apply();
            } catch (RuntimeException e) {
                android.util.Log.w("BackupStore", "Could not resolve pending favourites", e);
            }
        });
    }

    private void restoreHistory(Backup.Log log, Set<String> installed, boolean replace) {
        if (replace) {
            history.clearApplies();
            history.clearUninstalled();
            history.clearUpdates();
        }
        Set<String> seen = new HashSet<>();
        for (ApplyEvent e : history.getRecentApplies(200)) seen.add(e.packPkg + ":" + e.time);
        for (ApplyEvent e : log.applies) {
            if (seen.add(e.packPkg + ":" + e.time)) history.insertApply(e);
        }
        history.trimApplies(200);
        seen.clear();
        for (PackUpdate e : history.recentUpdates()) seen.add(e.packPkg + ":" + e.time);
        for (PackUpdate e : log.updates) {
            if (seen.add(e.packPkg + ":" + e.time)) history.insertUpdate(e);
        }
        history.trimUpdates();
        for (History e : history.getAll()) installed.add(e.getIconPkg());
        for (History e : log.uninstalled) {
            if (!installed.contains(e.getIconPkg())) history.insertOrReplace(e);
        }
    }
}
