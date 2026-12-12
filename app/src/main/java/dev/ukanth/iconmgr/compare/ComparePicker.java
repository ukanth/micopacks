package dev.ukanth.iconmgr.compare;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.dao.IPObj;

public class ComparePicker extends DialogFragment {
    private boolean[] checked;

    public static void show(Fragment host, List<IPObj> packs) {
        if (packs == null || packs.size() < 2) {
            Toast.makeText(host.requireContext(), R.string.compare_need, Toast.LENGTH_SHORT).show();
            return;
        }
        Bundle args = new Bundle();
        ArrayList<String> names = new ArrayList<>();
        ArrayList<String> packages = new ArrayList<>();
        for (IPObj pack : packs) {
            names.add(pack.getIconName());
            packages.add(pack.getIconPkg());
        }
        args.putStringArrayList("names", names);
        args.putStringArrayList("packages", packages);
        ComparePicker picker = new ComparePicker();
        picker.setArguments(args);
        picker.show(host.getParentFragmentManager(), "compare");
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBooleanArray("checked", checked);
    }

    private ArrayList<String> selected() {
        List<String> packages = requireArguments().getStringArrayList("packages");
        ArrayList<String> result = new ArrayList<>();
        for (int i = 0; i < checked.length; i++) {
            if (checked[i]) result.add(packages.get(i));
        }
        return result;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle state) {
        String[] names = requireArguments().getStringArrayList("names").toArray(new String[0]);
        checked = state == null ? new boolean[names.length] : state.getBooleanArray("checked");
        AlertDialog picker = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.compare_choose)
                .setMultiChoiceItems(names, checked, (dialog, index, value) -> {
                    AlertDialog alert = (AlertDialog) dialog;
                    checked[index] = value;
                    if (selected().size() > 3) {
                        checked[index] = false;
                        alert.getListView().setItemChecked(index, false);
                        Toast.makeText(requireContext(), R.string.compare_limit, Toast.LENGTH_SHORT).show();
                    }
                    alert.getButton(Dialog.BUTTON_POSITIVE).setEnabled(selected().size() >= 2);
                })
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.compare_start, (dialog, index) ->
                        startActivity(new Intent(requireContext(), CompareActivity.class)
                                .putStringArrayListExtra("packages", selected())))
                .create();
        picker.setOnShowListener(d -> picker.getButton(Dialog.BUTTON_POSITIVE).setEnabled(selected().size() >= 2));
        return picker;
    }
}
