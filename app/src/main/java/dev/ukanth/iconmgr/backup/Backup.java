package dev.ukanth.iconmgr.backup;

import androidx.annotation.Keep;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import dev.ukanth.iconmgr.dao.ApplyEvent;
import dev.ukanth.iconmgr.dao.History;
import dev.ukanth.iconmgr.dao.PackUpdate;

/** The versioned wire format contains references only. No APKs, images, URIs or root settings. */
@Keep
final class Backup {
    static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final Pattern PACKAGE = Pattern.compile("[a-zA-Z0-9_]+(?:[.][a-zA-Z0-9_]+)*");
    private static final Pattern COMPONENT = Pattern.compile("[a-zA-Z0-9_.]+/[^/\\s]+");

    String format;
    int version;
    long created;
    Map<String, Pack> packs;
    List<String> myApps;
    Map<String, String> settings;
    Map<String, String> layout;
    Log history;

    @Keep
    static final class Pack {
        String name;
        Boolean favorite;
        List<String> icons;

        Pack(String name, boolean favorite) {
            this.name = name;
            this.favorite = favorite;
            icons = new ArrayList<>();
        }
    }

    @Keep
    static final class Log {
        List<ApplyEvent> applies;
        List<History> uninstalled;
        List<PackUpdate> updates;
    }

    static Backup empty() {
        Backup b = new Backup();
        b.format = "micopacks";
        b.version = 1;
        b.created = System.currentTimeMillis();
        b.packs = new LinkedHashMap<>();
        b.myApps = new ArrayList<>();
        b.settings = new LinkedHashMap<>();
        b.layout = new LinkedHashMap<>();
        return b;
    }

    static Backup parse(String json) {
        Backup b = JSON.fromJson(json, Backup.class);
        require(b != null && "micopacks".equals(b.format) && b.version == 1 && b.created > 0);
        require(b.packs != null && b.packs.size() <= 2000 && b.myApps != null && b.myApps.size() <= 10000);
        require(b.settings != null && b.layout != null);
        int icons = 0;
        for (Map.Entry<String, Pack> entry : b.packs.entrySet()) {
            checkPackage(entry.getKey());
            Pack pack = entry.getValue();
            require(pack != null && pack.favorite != null && pack.icons != null);
            checkName(pack.name);
            icons += pack.icons.size();
            require(icons <= 20000 && new HashSet<>(pack.icons).size() == pack.icons.size());
            for (String drawable : pack.icons) {
                checkName(drawable);
                require(!drawable.contains("/") && !drawable.contains(":") && !drawable.contains("\\"));
            }
        }
        checkComponents(b.myApps);
        for (Map.Entry<String, String> entry : b.settings.entrySet()) {
            String value = entry.getValue();
            switch (entry.getKey()) {
                case "theme_mode": require(value.matches("system|light|dark")); break;
                case "sort_option": require(value.matches("s[0-6]")); break;
                case "preview_col": require(value.matches("[4-8]")); break;
                case "swipe_left": case "swipe_right":
                    require(value.matches("off|apply|favorite|open|playstore|uninstall")); break;
                case "dynamic_color": case "show_favorites": case "enable_auto_theming":
                case "use_launcher_menu": case "notify_install": case "notify_updates":
                    require(value.matches("true|false")); break;
                default: throw new IllegalArgumentException();
            }
        }
        for (Map.Entry<String, String> entry : b.layout.entrySet()) {
            String value = entry.getValue();
            switch (entry.getKey()) {
                case "columns": require(value.matches("[3-6]")); break;
                case "rows": require(value.matches("[3-7]")); break;
                case "size": require(value.matches("70|80|90|100|110|120|130")); break;
                case "light": case "labels": require(value.matches("true|false")); break;
                case "apps": case "dock":
                    if (!value.isEmpty()) {
                        List<String> list = java.util.Arrays.asList(value.split("\n", -1));
                        require(list.size() <= ("dock".equals(entry.getKey()) ? 5 : 42));
                        checkComponents(list);
                    }
                    break;
                default: throw new IllegalArgumentException();
            }
        }
        if (b.history != null) b.historyCheck();
        return b;
    }

    private void historyCheck() {
        require(history.applies != null && history.updates != null && history.uninstalled != null);
        require(history.applies.size() <= 200 && history.updates.size() <= 100 && history.uninstalled.size() <= 10000);
        for (ApplyEvent e : history.applies) {
            checkPackage(e.packPkg);
            checkName(e.packName);
            if (e.launcherPkg != null) checkPackage(e.launcherPkg);
            require(e.time > 0);
            e.id = 0;
        }
        for (History e : history.uninstalled) {
            checkPackage(e.getIconPkg());
            checkName(e.getIconName());
            require(e.getUninstallTime() > 0);
        }
        for (PackUpdate e : history.updates) {
            checkPackage(e.packPkg);
            checkName(e.packName);
            require(e.time > 0 && e.compared >= 0 && e.before >= 0 && e.after >= 0
                    && e.before <= e.compared && e.after <= e.compared);
            for (String field : new String[]{e.gained, e.lost}) {
                if (field.isEmpty()) continue;
                require(field.length() <= 300000);
                for (String line : field.split("\n")) {
                    checkComponent(line.startsWith("*") ? line.substring(1) : line);
                }
            }
            e.id = 0;
        }
    }

    private static void checkPackage(String pkg) {
        require(pkg != null && pkg.length() <= 255 && PACKAGE.matcher(pkg).matches());
    }

    private static void checkName(String value) {
        require(value != null && !value.trim().isEmpty() && value.length() <= 512);
    }

    private static void checkComponents(List<String> values) {
        Set<String> unique = new HashSet<>();
        for (String value : values) {
            checkComponent(value);
            require(unique.add(value));
        }
    }

    private static void checkComponent(String value) {
        require(value != null && value.length() <= 1024 && COMPONENT.matcher(value).matches());
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid Micopacks backup");
    }
}
