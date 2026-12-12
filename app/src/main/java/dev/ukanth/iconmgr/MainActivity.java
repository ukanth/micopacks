package dev.ukanth.iconmgr;

import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;

import dev.ukanth.iconmgr.home.HistoryFragment;
import dev.ukanth.iconmgr.home.IconsFragment;
import dev.ukanth.iconmgr.home.PacksFragment;
import dev.ukanth.iconmgr.home.SavedFragment;
import dev.ukanth.iconmgr.util.WindowInsetsHelper;

/**
 * Home host: bottom navigation between Packs, Icons, Saved and History. Tabs are kept alive
 * (show/hide) so switching keeps their scroll position and search.
 */
public class MainActivity extends AppCompatActivity {
    private static final String STATE_TAB = "tab";
    private static boolean reloadTheme = false;
    private static boolean reloadApp = false;

    private BottomNavigationView bottomNav;
    private int currentTab = R.id.nav_packs;
    private final OnBackPressedCallback returnToPacks = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            bottomNav.setSelectedItemId(R.id.nav_packs);
        }
    };

    public static void setReloadTheme(boolean reloadTheme) {
        MainActivity.reloadTheme = reloadTheme;
    }

    public static void setReloadApp(boolean b) {
        MainActivity.reloadApp = b;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        WindowInsetsHelper.applyToContent(this);

        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(STATE_TAB, R.id.nav_packs);
        }
        if (savedInstanceState == null && getIntent().getBooleanExtra("show_updates", false)) {
            currentTab = R.id.nav_history;
        }
        bottomNav = findViewById(R.id.bottom_nav);
        getOnBackPressedDispatcher().addCallback(this, returnToPacks);
        bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        bottomNav.setOnItemReselectedListener(item -> {
            // nothing: keep the tab as it is
        });
        bottomNav.setSelectedItemId(currentTab);
        showTab(currentTab);

        if (savedInstanceState == null) {
            new ViewModelProvider(this).get(MainViewModel.class).refresh(false);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra("show_updates", false)) {
            bottomNav.setSelectedItemId(R.id.nav_history);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, currentTab);
    }

    private void showTab(int tabId) {
        currentTab = tabId;
        returnToPacks.setEnabled(tabId != R.id.nav_packs);
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();
        String tag = tagFor(tabId);
        for (int id : new int[]{R.id.nav_packs, R.id.nav_icons, R.id.nav_saved, R.id.nav_history}) {
            Fragment existing = fm.findFragmentByTag(tagFor(id));
            if (existing != null && id != tabId) {
                tx.hide(existing);
            }
        }
        Fragment target = fm.findFragmentByTag(tag);
        if (target == null) {
            tx.add(R.id.tab_container, newTab(tabId), tag);
        } else {
            tx.show(target);
        }
        tx.setReorderingAllowed(true).commitNow();
        updateTitle(tabId);
    }

    private static String tagFor(int tabId) {
        return "tab_" + tabId;
    }

    private static Fragment newTab(int tabId) {
        if (tabId == R.id.nav_icons) return new IconsFragment();
        if (tabId == R.id.nav_saved) return new SavedFragment();
        if (tabId == R.id.nav_history) return new HistoryFragment();
        return new PacksFragment();
    }

    private void updateTitle(int tabId) {
        ActionBar bar = getSupportActionBar();
        if (bar == null || tabId == R.id.nav_packs) {
            return; // the Packs tab sets its own title and pack count
        }
        int title = tabId == R.id.nav_icons ? R.string.nav_icons : tabId == R.id.nav_saved ? R.string.nav_saved : R.string.nav_history;
        bar.setTitle(title);
        bar.setSubtitle(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (reloadTheme) {
            reloadTheme = false;
            recreate();
        }
        if (reloadApp) {
            reloadApp = false;
            recreate();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_host, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.pref) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        } else if (id == R.id.about) {
            startActivity(new Intent(this, AboutActivity.class));
            return true;
        } else if (id == R.id.help) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.app_name)
                    .setMessage(R.string.about_help)
                    .setPositiveButton(R.string.ok, null)
                    .show();
            return true;
        } else if (id == R.id.report) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("message/rfc822");
            String version = "";
            try {
                PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
                version = pInfo.versionName;
            } catch (PackageManager.NameNotFoundException e) {
            }
            i.putExtra(Intent.EXTRA_EMAIL, new String[]{"uzoftinc+mico@gmail.com"});
            i.putExtra(Intent.EXTRA_SUBJECT, "Report Issue: " + getString(R.string.app_name) + " " + version);
            i.putExtra(Intent.EXTRA_TEXT, "");
            try {
                startActivity(Intent.createChooser(i, "Send mail..."));
            } catch (android.content.ActivityNotFoundException ex) {
                Toast.makeText(MainActivity.this, "There are no email clients installed.", Toast.LENGTH_SHORT).show();
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** "Share" from the Packs tab: renders the list into one image and shares it. */
    public void shareListScreenshot(RecyclerView list) {
        Toast.makeText(getApplicationContext(), getString(R.string.generating), Toast.LENGTH_LONG).show();
        Bitmap image = renderList(list);
        if (image == null) {
            shareFailed();
            return;
        }
        App.getInstance().getBackgroundExecutor().execute(() -> {
            try {
                File file = File.createTempFile("micopacks-", ".png", getExternalCacheDir());
                try (FileOutputStream out = new FileOutputStream(file)) {
                    if (!image.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new java.io.IOException();
                }
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".dev.ukanth.iconmgr.provider", file);
                Intent share = new Intent(Intent.ACTION_SEND).setType("image/png")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) startActivity(Intent.createChooser(share, null));
                });
            } catch (java.io.IOException | IllegalArgumentException e) {
                runOnUiThread(this::shareFailed);
            } finally {
                image.recycle();
            }
        });
    }

    private void shareFailed() {
        Toast.makeText(this, R.string.unable_screenshot, Toast.LENGTH_SHORT).show();
    }

    /** Bind and draw views on the UI thread. Keep just one output bitmap for the full list. */
    @androidx.annotation.UiThread
    private Bitmap renderList(RecyclerView view) {
        RecyclerView.Adapter<?> adapter = view.getAdapter();
        int width = view.getWidth();
        if (adapter == null || width == 0) return null;
        return drawRows(view, adapter, width);
    }

    private <T extends RecyclerView.ViewHolder> Bitmap drawRows(RecyclerView view,
                                                               RecyclerView.Adapter<T> adapter, int width) {
        java.util.List<View> rows = new java.util.ArrayList<>();
        int height = 0;
        for (int i = 0; i < adapter.getItemCount(); i++) {
            T holder = adapter.createViewHolder(view, adapter.getItemViewType(i));
            adapter.bindViewHolder(holder, i);
            View row = holder.itemView;
            row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            row.layout(0, 0, width, row.getMeasuredHeight());
            rows.add(row);
            height += row.getHeight();
        }
        if (height == 0) return null;
        // Downscale long lists to keep the bitmap below one eighth of the app heap.
        float scale = (float) Math.min(1, Math.sqrt(Runtime.getRuntime().maxMemory() / (32.0 * width * height)));
        Bitmap image = Bitmap.createBitmap(Math.max(1, Math.round(width * scale)),
                Math.max(1, Math.round(height * scale)), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.scale(scale, scale);
        canvas.drawColor(Color.BLACK);
        for (View row : rows) {
            row.draw(canvas);
            canvas.translate(0, row.getHeight());
        }
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.YELLOW);
        paint.setTextSize(50);
        canvas.drawText("Micopacks", 400, 60 - height, paint);
        return image;
    }
}
