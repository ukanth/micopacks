package dev.ukanth.iconmgr.preview;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.Prefs;
import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.dao.IPObj;
import dev.ukanth.iconmgr.util.Util;
import dev.ukanth.iconmgr.util.WindowInsetsHelper;

public class PreviewActivity extends AppCompatActivity {
    private PreviewModel model;
    private List<IPObj> packs;
    private SharedPreferences settings;
    private ViewPager2 pager;
    private ImageView wallpaper;
    private int imageRequest;
    private final ActivityResultLauncher<String[]> chooseImage = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) loadImage(uri, true);
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_preview);
        WindowInsetsHelper.applyToContent(this);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        settings = getSharedPreferences("home_preview", MODE_PRIVATE);
        wallpaper = findViewById(R.id.wallpaper);
        String image = settings.getString("image", null);
        if (image != null) loadImage(Uri.parse(image), false);
        else showPreset(settings.getBoolean("light", false));
        pager = findViewById(R.id.preview_pages);
        pager.setSaveEnabled(false);
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int index) {
                updateTitle(index);
            }
        });
        findViewById(R.id.preview_wallpaper).setOnClickListener(v -> wallpaperMenu());
        View layout = findViewById(R.id.preview_layout);
        View apply = findViewById(R.id.apply);
        layout.setEnabled(false);
        apply.setEnabled(false);
        model = new ViewModelProvider(this).get(PreviewModel.class);
        model.packs.observe(this, result -> {
            if (result.isEmpty()) {
                finish();
                return;
            }
            packs = result;
            String initial = state == null ? getIntent().getStringExtra("pack") : state.getString("pack");
            int index = 0;
            for (int i = 0; i < packs.size(); i++) {
                if (packs.get(i).getIconPkg().equals(initial)) index = i;
            }
            render(index);
            findViewById(R.id.preview_loading).setVisibility(View.GONE);
            layout.setEnabled(true);
            apply.setEnabled(true);
        });
        layout.setOnClickListener(v -> new LayoutEditor(this, settings, model,
                () -> render(pager.getCurrentItem())).show());
        apply.setOnClickListener(v -> Util.determineApply(this, packs.get(pager.getCurrentItem())));
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("pack", packs == null ? getIntent().getStringExtra("pack")
                : packs.get(pager.getCurrentItem()).getIconPkg());
    }

    private void updateTitle(int index) {
        if (packs == null) return;
        setTitle(packs.get(index).getIconName());
        if (getSupportActionBar() != null) {
            getSupportActionBar().setSubtitle(packs.size() > 1
                    ? getString(R.string.preview_swipe, index + 1, packs.size()) : getString(R.string.home_preview));
        }
    }

    static List<String> choice(SharedPreferences settings, String key) {
        String value = settings.getString(key, null);
        if (value == null) return null;
        return value.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(value.split("\n")));
    }

    private void render(int index) {
        int columns = settings.getInt("columns", 4);
        int rows = settings.getInt("rows", 5);
        PreviewLayout layout = new PreviewLayout(new ArrayList<>(model.apps.keySet()), Prefs.myApps(),
                choice(settings, "apps"), choice(settings, "dock"), model.preferredDock, columns * rows);
        pager.setAdapter(new PreviewPages(model, packs, layout, columns, rows,
                settings.getInt("size", 100), settings.getBoolean("labels", true)));
        pager.setCurrentItem(index, false);
        updateTitle(index);
        TextView extra = findViewById(R.id.preview_extra);
        extra.setVisibility(layout.selected > layout.grid.size() ? View.VISIBLE : View.GONE);
        extra.setText(getString(R.string.preview_extra, layout.grid.size(), layout.selected));
    }

    private void wallpaperMenu() {
        String[] options = {getString(R.string.preview_dark), getString(R.string.preview_light),
                getString(R.string.preview_photo)};
        new MaterialAlertDialogBuilder(this).setTitle(R.string.preview_wallpaper)
                .setItems(options, (dialog, index) -> {
                    if (index == 2) {
                        chooseImage.launch(new String[]{"image/*"});
                    } else {
                        imageRequest++;
                        showPreset(index == 1);
                        rememberImage(null);
                        settings.edit().putBoolean("light", index == 1).apply();
                    }
                }).show();
    }

    private void showPreset(boolean light) {
        wallpaper.setImageDrawable(androidx.appcompat.content.res.AppCompatResources.getDrawable(this,
                light ? R.drawable.preview_daylight : R.drawable.preview_twilight));
    }

    private void rememberImage(Uri uri) {
        String previous = settings.getString("image", null);
        String next = uri == null ? null : uri.toString();
        if (previous != null && !previous.equals(next)) {
            try {
                getContentResolver().releasePersistableUriPermission(Uri.parse(previous), Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // The provider may have revoked access already.
            }
        }
        settings.edit().putString("image", next).apply();
    }

    private void loadImage(Uri uri, boolean selected) {
        int request = ++imageRequest;
        App.getInstance().getBackgroundExecutor().execute(() -> {
            Bitmap decoded;
            try {
                decoded = decode(uri);
            } catch (IOException | RuntimeException e) {
                decoded = null;
            }
            Bitmap result = decoded;
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing() || request != imageRequest) return;
                if (result == null) {
                    if (!selected) {
                        rememberImage(null);
                        showPreset(settings.getBoolean("light", false));
                    }
                    Toast.makeText(this, R.string.preview_failed, Toast.LENGTH_SHORT).show();
                    return;
                }
                wallpaper.setImageBitmap(result);
                if (selected) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        rememberImage(uri);
                    } catch (SecurityException ignored) {
                        // A provider can grant access only for this session.
                    }
                }
            });
        });
    }

    private Bitmap decode(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri),
                    (decoder, info, source) -> {
                        int longest = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        decoder.setTargetSampleSize(Math.max(1, longest / 1600));
                    });
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 2400) {
            options.inSampleSize *= 2;
        }
        try (InputStream stream = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(stream, null, options);
        }
    }
}
