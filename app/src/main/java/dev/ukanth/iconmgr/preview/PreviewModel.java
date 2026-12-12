package dev.ukanth.iconmgr.preview;

import android.content.pm.ResolveInfo;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.dao.IPObj;
import dev.ukanth.iconmgr.util.Util;

public class PreviewModel extends ViewModel {
    final Map<String, ResolveInfo> apps = new LinkedHashMap<>();
    final Map<String, String> labels = new LinkedHashMap<>();
    final List<String> preferredDock = new ArrayList<>();
    final MutableLiveData<List<IPObj>> packs = new MutableLiveData<>();

    public PreviewModel() {
        App app = App.getInstance();
        app.getBackgroundExecutor().execute(() -> {
            List<ResolveInfo> installed = new ArrayList<>(Util.getInstalledApps());
            Collections.sort(installed, new ResolveInfo.DisplayNameComparator(app.getPackageManager()));
            for (ResolveInfo info : installed) {
                String key = info.activityInfo.packageName + "/" + info.activityInfo.name;
                apps.put(key, info);
                labels.put(key, info.loadLabel(app.getPackageManager()).toString());
            }
            for (String pkg : new String[]{"com.google.android.dialer", "com.android.dialer",
                    "com.google.android.apps.messaging", "com.android.chrome",
                    "com.google.android.GoogleCamera", "com.android.camera2",
                    "com.google.android.contacts", "com.android.contacts", "com.google.android.gm",
                    "com.google.android.apps.photos"}) {
                for (String key : apps.keySet()) {
                    if (key.startsWith(pkg + "/")) preferredDock.add(key);
                }
            }
            preferredDock.addAll(apps.keySet());
            packs.postValue(app.getIPObjDao().getAllOrderedByIconName());
        });
    }
}
