package dev.ukanth.iconmgr.detail;

import android.app.Activity;
import android.graphics.Bitmap;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.IconPackUtil;
import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.dao.IPObj;
import dev.ukanth.iconmgr.iconpack.AppFilterCache;
import dev.ukanth.iconmgr.util.LauncherHelper;

public class ReplacementDialog extends BottomSheetDialogFragment {
    private Bitmap preview;

    public ReplacementDialog() {
        super(R.layout.sheet_replacements);
    }

    public static ReplacementDialog create(IconItem app, String source, String subtitle, Bitmap preview) {
        ReplacementDialog dialog = new ReplacementDialog();
        Bundle args = new Bundle();
        args.putString("component", app.component);
        args.putString("label", app.title);
        args.putString("source", source);
        args.putString("subtitle", subtitle);
        dialog.setArguments(args);
        dialog.preview = preview;
        return dialog;
    }

    // Search once per sheet, including across configuration changes.
    public static class Search extends ViewModel {
        private final MutableLiveData<ReplacementFinder> results = new MutableLiveData<>();
        private volatile boolean cancelled;
        private boolean started;

        void start(String component, String label, String source) {
            if (started) return;
            started = true;
            App app = App.getInstance();
            app.getBackgroundExecutor().execute(() -> {
                ReplacementFinder finder = new ReplacementFinder(component, label);
                IconPackUtil util = new IconPackUtil();
                for (IPObj pack : app.getIPObjDao().getAllOrderedByIconName()) {
                    if (cancelled) return;
                    String pkg = pack.getIconPkg();
                    if (pkg.equals(source)) continue;
                    finder.addPack(pkg, pack.getIconName(),
                            AppFilterCache.get(app, pkg).getComponentToDrawable(), util.getDrawableXmlNames(pkg));
                }
                results.postValue(finder);
            });
        }

        @Override
        protected void onCleared() {
            cancelled = true;
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        BottomSheetDialog sheet = (BottomSheetDialog) requireDialog();
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        Bundle args = requireArguments();
        String label = args.getString("label");
        ImageView original = view.findViewById(R.id.replacement_original);
        if (preview != null) {
            original.setImageBitmap(preview);
        } else {
            String pkg = args.getString("component").split("/", 2)[0];
            try {
                original.setImageDrawable(requireContext().getPackageManager().getApplicationIcon(pkg));
            } catch (PackageManager.NameNotFoundException e) {
                original.setVisibility(View.GONE);
            }
        }
        ((TextView) view.findViewById(R.id.replacement_title)).setText(getString(R.string.replacement_title, label));
        ((TextView) view.findViewById(R.id.replacement_subtitle)).setText(args.getString("subtitle"));
        String launcher = LauncherHelper.getLauncherPackage(requireContext());
        TextView hint = view.findViewById(R.id.replacement_hint);
        if ("com.google.android.apps.nexuslauncher".equals(launcher)
                || "com.android.launcher3".equals(launcher)) {
            hint.setText(R.string.replacement_stock);
        } else if ("com.teslacoilsw.launcher".equals(launcher)) {
            hint.setText(R.string.replacement_nova);
        } else {
            hint.setText(R.string.replacement_help);
        }

        TextView status = view.findViewById(R.id.replacement_status);
        RecyclerView grid = view.findViewById(R.id.replacement_grid);
        grid.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        Search search = new ViewModelProvider(this).get(Search.class);
        search.results.observe(getViewLifecycleOwner(), finder -> {
            int exact = finder.exactCount();
            java.util.List<IconItem> items = finder.items();
            if (items.isEmpty()) {
                hint.setVisibility(View.GONE);
                status.setText(R.string.replacement_empty);
                return;
            }
            status.setText(getString(R.string.replacement_counts, exact, items.size() - exact));
            IconGridAdapter adapter = new IconGridAdapter("", false, this::open) {
                @Override
                public void onBindViewHolder(@NonNull Holder holder, int position) {
                    super.onBindViewHolder(holder, position);
                    String caption = getItem(position).title + "\n" + getString(position < exact
                            ? R.string.replacement_exact : R.string.replacement_similar);
                    holder.icon.setBackgroundResource(R.drawable.replacement_background);
                    holder.label.setMaxLines(2);
                    holder.label.setText(caption);
                    holder.itemView.setContentDescription(caption + ", " + getItem(position).drawable);
                }
            };
            grid.setAdapter(adapter);
            adapter.submitList(items);
        });
        search.start(args.getString("component"), label, args.getString("source"));
    }

    private void open(IconItem icon, Bitmap thumbnail) {
        Activity activity = requireActivity();
        App.getInstance().getBackgroundExecutor().execute(() -> {
            Bitmap full = new IconPackUtil().loadIcon(icon.packPackage, icon.drawable);
            activity.runOnUiThread(() -> {
                if (!isResumed() || activity.isFinishing()) return;
                if (full == null) {
                    Toast.makeText(activity, R.string.replacement_unavailable, Toast.LENGTH_SHORT).show();
                    return;
                }
                IconSheet.show(activity, full, icon.drawable, icon.title, icon.packPackage, icon.title, icon.drawable);
            });
        });
    }
}
