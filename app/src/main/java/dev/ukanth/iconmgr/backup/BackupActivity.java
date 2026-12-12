package dev.ukanth.iconmgr.backup;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

import dev.ukanth.iconmgr.MainActivity;
import dev.ukanth.iconmgr.Prefs;
import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.util.WindowInsetsHelper;

public class BackupActivity extends AppCompatActivity {
    private BackupModel model;
    private CheckBox history;
    private final ActivityResultLauncher<String> create = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri != null) model.export(uri, history.isChecked());
            });
    private final ActivityResultLauncher<String[]> open = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) model.inspect(uri);
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_backup);
        WindowInsetsHelper.applyToContent(this);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        model = new ViewModelProvider(this).get(BackupModel.class);
        history = findViewById(R.id.backup_history);
        findViewById(R.id.backup_export).setOnClickListener(v -> create.launch("Micopacks-"
                + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".json"));
        findViewById(R.id.backup_import).setOnClickListener(v ->
                open.launch(new String[]{"application/json", "text/plain", "application/octet-stream"}));
        findViewById(R.id.backup_merge).setOnClickListener(v -> model.restore(false));
        findViewById(R.id.backup_replace).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(this).setTitle(R.string.backup_confirm)
                        .setMessage(R.string.backup_warning)
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.backup_replace, (dialog, which) -> model.restore(true)).show());
        findViewById(R.id.backup_cancel).setOnClickListener(v -> model.reset());
        findViewById(R.id.backup_done).setOnClickListener(v -> leave());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                leave();
            }
        });
        model.status.observe(this, this::render);
    }

    @Override
    public boolean onSupportNavigateUp() {
        leave();
        return true;
    }

    private void leave() {
        int status = model.status.getValue();
        if (status == BackupModel.BUSY) return;
        if (status == R.string.backup_review) {
            model.reset();
        } else if (status == R.string.backup_restored) {
            AppCompatDelegate.setDefaultNightMode(Prefs.nightMode());
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } else {
            finish();
        }
    }

    private void visible(int id, boolean show) {
        findViewById(id).setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void render(int status) {
        boolean busy = status == BackupModel.BUSY;
        boolean review = status == R.string.backup_review;
        boolean done = status == R.string.backup_restored;
        visible(R.id.backup_progress, busy);
        visible(R.id.backup_status, !busy && status != 0);
        visible(R.id.backup_actions, !busy && !review && !done);
        visible(R.id.backup_review, review);
        visible(R.id.backup_done, done);
        LinearLayout missing = findViewById(R.id.backup_missing);
        missing.removeAllViews();
        if (busy) return;
        if (status != 0) ((TextView) findViewById(R.id.backup_status)).setText(status);
        if (review) {
            Backup file = model.review;
            int favorites = 0, icons = 0;
            for (Backup.Pack pack : file.packs.values()) {
                if (pack.favorite) favorites++;
                icons += pack.icons.size();
            }
            String date = DateFormat.getDateTimeInstance().format(new Date(file.created));
            String summary = getString(R.string.backup_created, date) + "\n"
                    + getString(R.string.backup_counts, file.packs.size(), favorites, icons, file.myApps.size(),
                    file.settings.size() + file.layout.size()) + "\n"
                    + (file.history == null ? getString(R.string.backup_no_history)
                    : getString(R.string.backup_events, file.history.applies.size()
                    + file.history.uninstalled.size() + file.history.updates.size()));
            ((TextView) findViewById(R.id.backup_summary)).setText(summary);
        }
        if (model.references == null) return;
        int count = 0, pendingIcons = 0;
        for (Map.Entry<String, Backup.Pack> entry : model.references.packs.entrySet()) {
            if (!review) pendingIcons += entry.getValue().icons.size();
            String pkg = entry.getKey();
            if (model.installed.contains(pkg)) continue;
            count++;
            MaterialButton link = new MaterialButton(this);
            link.setText(getString(R.string.compare_label, entry.getValue().name, pkg));
            link.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=" + pkg)));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(this, R.string.backup_store_error, Toast.LENGTH_SHORT).show();
                }
            });
            missing.addView(link);
        }
        if (count > 0 || pendingIcons > 0) {
            TextView description = new TextView(this);
            String text = count == 0 ? "" : getString(R.string.backup_missing, count) + "\n"
                    + getString(R.string.backup_pending) + "\n";
            description.setText(pendingIcons == 0 ? text : text + getString(R.string.backup_pending_icons, pendingIcons));
            missing.addView(description, 0);
        }
    }
}
