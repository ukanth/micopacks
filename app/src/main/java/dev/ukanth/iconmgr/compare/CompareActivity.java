package dev.ukanth.iconmgr.compare;

import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.IconPackUtil;
import dev.ukanth.iconmgr.Prefs;
import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.dao.IPObj;
import dev.ukanth.iconmgr.detail.IconItem;
import dev.ukanth.iconmgr.detail.IconSheet;
import dev.ukanth.iconmgr.detail.ReplacementDialog;
import dev.ukanth.iconmgr.iconpack.AppFilter;
import dev.ukanth.iconmgr.iconpack.AppFilterCache;
import dev.ukanth.iconmgr.iconpack.InstalledApps;
import dev.ukanth.iconmgr.util.Util;
import dev.ukanth.iconmgr.util.WindowInsetsHelper;

public class CompareActivity extends AppCompatActivity {
    public static class Model extends ViewModel {
        final MutableLiveData<Comparison> result = new MutableLiveData<>();
        final List<IPObj> packs = new ArrayList<>();
        private boolean started;

        void load(List<String> packages) {
            if (started) return;
            started = true;
            App app = App.getInstance();
            app.getBackgroundExecutor().execute(() -> {
                List<AppFilter> filters = new ArrayList<>();
                for (String pkg : packages) {
                    IPObj pack = app.getIPObjDao().getByIconPkg(pkg);
                    if (pack == null) {
                        result.postValue(null);
                        return;
                    }
                    packs.add(pack);
                    filters.add(AppFilterCache.get(app, pkg));
                }
                Comparison data = new Comparison(packs.size());
                Set<String> selected = Prefs.myApps();
                for (ResolveInfo info : Util.getInstalledApps()) {
                    String component = info.activityInfo.packageName + "/" + info.activityInfo.name;
                    String[] icons = new String[packs.size()];
                    for (int i = 0; i < icons.length; i++) {
                        icons[i] = filters.get(i).drawableFor(component);
                    }
                    data.add(new Comparison.Row(info.loadLabel(app.getPackageManager()).toString(),
                            component, selected.contains(component), icons));
                }
                Collections.sort(data.rows, (a, b) -> a.label.compareToIgnoreCase(b.label));
                result.postValue(data);
            });
        }
    }

    private CompareRows rows;
    private Comparison data;
    private ChipGroup filters;
    private Chip personal;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_compare);
        WindowInsetsHelper.applyToContent(this);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        List<String> packages = getIntent().getStringArrayListExtra("packages");
        if (packages == null || packages.size() < 2 || packages.size() > 3) {
            finish();
            return;
        }
        filters = findViewById(R.id.compare_filters);
        personal = findViewById(R.id.compare_personal);
        RecyclerView list = findViewById(R.id.compare_rows);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.addItemDecoration(new DividerItemDecoration(this, LinearLayoutManager.VERTICAL));
        Model model = new ViewModelProvider(this).get(Model.class);
        model.result.observe(this, result -> {
            if (result == null) {
                Toast.makeText(this, R.string.compare_error, Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            data = result;
            findViewById(R.id.compare_progress).setVisibility(View.GONE);
            personal.setVisibility(data.personalCount > 0 ? View.VISIBLE : View.GONE);
            buildHeader(model.packs);
            rows = new CompareRows(model.packs, this::open);
            list.setAdapter(rows);
            filters.setOnCheckedStateChangeListener((group, ids) -> updateRows());
            personal.setOnCheckedChangeListener((button, checked) -> updateRows());
            updateRows();
        });
        model.load(packages);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void buildHeader(List<IPObj> packs) {
        LinearLayout header = findViewById(R.id.compare_header);
        int total = data.rows.size();
        for (int i = -1; i < packs.size(); i++) {
            View column = getLayoutInflater().inflate(R.layout.compare_column, header, false);
            header.addView(column);
            TextView name = column.findViewById(R.id.column_name);
            TextView stats = column.findViewById(R.id.column_stats);
            View apply = column.findViewById(R.id.column_apply);
            if (i == -1) {
                name.setText(getString(R.string.compare_apps, total));
                stats.setText(getString(R.string.compare_coverage) + "\n" + getString(R.string.tab_missing_plain)
                        + (data.personalCount > 0 ? "\n" + getString(R.string.my_apps) : ""));
                apply.setVisibility(View.INVISIBLE);
                continue;
            }
            IPObj pack = packs.get(i);
            name.setText(pack.getIconName());
            int missing = total - data.covered[i];
            String values = getString(R.string.compare_percent, InstalledApps.coveragePercent(total, missing))
                    + "\n" + missing;
            if (data.personalCount > 0) {
                values += "\n" + getString(R.string.compare_fraction, data.personalCovered[i], data.personalCount);
            }
            stats.setText(values);
            apply.setContentDescription(getString(R.string.compare_label, getString(R.string.apply), pack.getIconName()));
            apply.setOnClickListener(v -> Util.determineApply(this, pack));
        }
    }

    private void updateRows() {
        int id = filters.getCheckedChipId();
        Comparison.Filter filter = id == R.id.compare_missing ? Comparison.Filter.MISSING
                : id == R.id.compare_different ? Comparison.Filter.DIFFERENT : Comparison.Filter.ALL;
        List<Comparison.Row> visible = data.filter(filter, personal.isChecked());
        rows.submitList(visible);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setSubtitle(visible.size() == data.rows.size() ? null
                    : getString(R.string.compare_showing, visible.size(), data.rows.size()));
        }
        TextView caption = findViewById(R.id.compare_caption);
        caption.setVisibility(visible.isEmpty() || filter != Comparison.Filter.ALL ? View.VISIBLE : View.GONE);
        caption.setText(visible.isEmpty() ? R.string.compare_empty :
                filter == Comparison.Filter.MISSING ? R.string.compare_filter_missing : R.string.compare_filter_diff);
    }

    private void open(Comparison.Row row, IPObj pack, String drawable) {
        String pkg = pack.getIconPkg();
        String name = pack.getIconName();
        if (drawable == null) {
            String app = row.component.substring(0, row.component.indexOf('/'));
            ReplacementDialog.create(IconItem.missingApp(row.label, app, row.component), pkg,
                    getString(R.string.missing_subtitle, name), null).show(getSupportFragmentManager(), "replacement");
            return;
        }
        App.getInstance().getBackgroundExecutor().execute(() -> {
            Bitmap full = new IconPackUtil().loadIcon(pkg, drawable);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (full == null) {
                    Toast.makeText(this, R.string.replacement_unavailable, Toast.LENGTH_SHORT).show();
                } else {
                    IconSheet.show(this, full, row.label, name, pkg, name, drawable);
                }
            });
        });
    }
}
