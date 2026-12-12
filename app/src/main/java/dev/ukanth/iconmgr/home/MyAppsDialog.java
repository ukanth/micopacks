package dev.ukanth.iconmgr.home;

import android.app.Dialog;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.MainViewModel;
import dev.ukanth.iconmgr.Prefs;
import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.util.PackageComparator;
import dev.ukanth.iconmgr.util.Util;

public class MyAppsDialog extends DialogFragment {
    private Set<String> selected;

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putStringArrayList("selection", new ArrayList<>(selected));
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle state) {
        selected = state == null ? Prefs.myApps() : new HashSet<>(state.getStringArrayList("selection"));
        ListView list = new ListView(requireContext());
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        list.setSaveEnabled(false);
        MainViewModel model = new ViewModelProvider(requireActivity()).get(MainViewModel.class);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.my_apps)
                .setView(list)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, which) -> {
                    Prefs.setMyApps(selected);
                    if (getArguments() != null && getArguments().getBoolean("sort") && !selected.isEmpty()) {
                        model.setSortKey(PackageComparator.BY_MY_APPS);
                    }
                    model.refreshMyApps();
                    requireActivity().invalidateOptionsMenu();
                }).create();
        dialog.setOnShowListener(d -> dialog.getButton(Dialog.BUTTON_POSITIVE).setEnabled(list.getAdapter() != null));
        App app = App.getInstance();
        app.getBackgroundExecutor().execute(() -> {
            List<ResolveInfo> apps = new ArrayList<>(Util.getInstalledApps());
            java.util.Collections.sort(apps, new ResolveInfo.DisplayNameComparator(app.getPackageManager()));
            List<String> keys = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (ResolveInfo info : apps) {
                keys.add(info.activityInfo.packageName + "/" + info.activityInfo.name);
                labels.add(info.loadLabel(app.getPackageManager()).toString());
            }
            list.post(() -> {
                if (!isAdded() || getDialog() != dialog) return;
                selected.retainAll(new HashSet<>(keys));
                list.setAdapter(new ArrayAdapter<>(list.getContext(),
                        android.R.layout.simple_list_item_multiple_choice, labels));
                for (int i = 0; i < keys.size(); i++) list.setItemChecked(i, selected.contains(keys.get(i)));
                list.setOnItemClickListener((parent, row, position, id) -> {
                    if (list.isItemChecked(position)) selected.add(keys.get(position));
                    else selected.remove(keys.get(position));
                });
                dialog.getButton(Dialog.BUTTON_POSITIVE).setEnabled(true);
            });
        });
        return dialog;
    }
}
