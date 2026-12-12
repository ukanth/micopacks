package dev.ukanth.iconmgr.preview;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import java.util.ArrayList;
import java.util.List;

import dev.ukanth.iconmgr.Prefs;
import dev.ukanth.iconmgr.R;

final class LayoutEditor {
    private final Context context;
    private final SharedPreferences settings;
    private final PreviewModel model;
    private final Runnable refresh;
    private final List<String> keys;
    private final LinearLayout body;
    private List<String> apps, dock;

    LayoutEditor(Context context, SharedPreferences settings, PreviewModel model, Runnable refresh) {
        this.context = context;
        this.settings = settings;
        this.model = model;
        this.refresh = refresh;
        keys = new ArrayList<>(model.apps.keySet());
        apps = PreviewActivity.choice(settings, "apps");
        dock = PreviewActivity.choice(settings, "dock");
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * context.getResources().getDisplayMetrics().density);
        body.setPadding(padding, padding / 2, padding, 0);
    }

    void show() {
        ScrollView scroll = new ScrollView(context);
        scroll.addView(body);
        Slider columns = slider(R.string.preview_columns, 3, 6, 1, settings.getInt("columns", 4));
        Slider rows = slider(R.string.preview_rows, 3, 7, 1, settings.getInt("rows", 5));
        Slider size = slider(R.string.preview_size, 70, 130, 10, settings.getInt("size", 100));
        MaterialSwitch labels = new MaterialSwitch(context);
        labels.setText(R.string.preview_labels);
        labels.setChecked(settings.getBoolean("labels", true));
        body.addView(labels);
        for (boolean isDock : new boolean[]{false, true}) {
            MaterialButton button = new MaterialButton(context);
            button.setText(isDock ? R.string.preview_dock : R.string.preview_apps);
            button.setOnClickListener(v -> choose(isDock, (int) (columns.getValue() * rows.getValue())));
            body.addView(button);
        }
        TextView info = new TextView(context);
        info.setText(R.string.preview_info);
        body.addView(info);
        new MaterialAlertDialogBuilder(context).setTitle(R.string.preview_layout).setView(scroll)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.preview_default, (dialog, which) -> {
                    settings.edit().remove("columns").remove("rows").remove("size")
                            .remove("labels").remove("apps").remove("dock").apply();
                    refresh.run();
                })
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    settings.edit().putInt("columns", (int) columns.getValue())
                            .putInt("rows", (int) rows.getValue()).putInt("size", (int) size.getValue())
                            .putBoolean("labels", labels.isChecked())
                            .putString("apps", apps == null ? null : TextUtils.join("\n", apps))
                            .putString("dock", dock == null ? null : TextUtils.join("\n", dock)).apply();
                    refresh.run();
                }).show();
    }

    private Slider slider(int title, int min, int max, int step, int value) {
        TextView text = new TextView(context);
        text.setText(context.getString(title, value));
        body.addView(text);
        Slider slider = new Slider(context);
        slider.setValueFrom(min);
        slider.setValueTo(max);
        slider.setStepSize(step);
        slider.setValue(value);
        slider.addOnChangeListener((v, updated, user) -> text.setText(context.getString(title, (int) updated)));
        body.addView(slider);
        return slider;
    }

    private void choose(boolean isDock, int capacity) {
        PreviewLayout current = new PreviewLayout(keys, Prefs.myApps(), apps, dock, model.preferredDock, capacity);
        List<String> chosen = new ArrayList<>(isDock ? current.dock : current.grid);
        int limit = isDock ? 5 : capacity;
        boolean[] checked = new boolean[keys.size()];
        for (int i = 0; i < checked.length; i++) checked[i] = chosen.contains(keys.get(i));
        String[] names = model.labels.values().toArray(new String[0]);
        new MaterialAlertDialogBuilder(context).setTitle(isDock ? R.string.preview_dock : R.string.preview_apps)
                .setMultiChoiceItems(names, checked, (dialog, index, value) -> {
                    String key = keys.get(index);
                    if (!value) {
                        chosen.remove(key);
                    } else if (chosen.size() >= limit) {
                        checked[index] = false;
                        ((AlertDialog) dialog).getListView().setItemChecked(index, false);
                        Toast.makeText(context, context.getString(R.string.preview_limit, limit), Toast.LENGTH_SHORT).show();
                    } else {
                        chosen.add(key);
                    }
                }).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    if (isDock) {
                        dock = chosen;
                        if (apps != null) apps.removeAll(chosen);
                    } else {
                        apps = chosen;
                        if (dock != null) dock.removeAll(chosen);
                    }
                }).show();
    }
}
