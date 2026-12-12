package dev.ukanth.iconmgr.preview;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.IconPackUtil;
import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.dao.IPObj;
import dev.ukanth.iconmgr.iconpack.AppFilter;
import dev.ukanth.iconmgr.iconpack.AppFilterCache;

final class PreviewPages extends RecyclerView.Adapter<PreviewPages.Page> {
    private final PreviewModel model;
    private final List<IPObj> packs;
    private final PreviewLayout layout;
    private final int columns, rows, scale;
    private final boolean labels;

    PreviewPages(PreviewModel model, List<IPObj> packs, PreviewLayout layout,
                 int columns, int rows, int scale, boolean labels) {
        this.model = model;
        this.packs = packs;
        this.layout = layout;
        this.columns = columns;
        this.rows = rows;
        this.scale = scale;
        this.labels = labels;
    }

    static class Page extends RecyclerView.ViewHolder {
        final LinearLayout root;
        volatile String pkg;

        Page(LinearLayout root) {
            super(root);
            this.root = root;
        }
    }

    @NonNull
    @Override
    public Page onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        LinearLayout root = new LinearLayout(parent.getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));
        int inset = Math.round(12 * root.getResources().getDisplayMetrics().density);
        root.setPadding(inset, inset, inset, inset);
        return new Page(root);
    }

    @Override
    public int getItemCount() {
        return packs.size();
    }

    @Override
    public void onViewRecycled(@NonNull Page page) {
        page.pkg = null;
    }

    @Override
    public void onBindViewHolder(@NonNull Page page, int position) {
        String pkg = packs.get(position).getIconPkg();
        page.pkg = pkg;
        LinearLayout root = page.root;
        root.removeAllViews();
        Context context = root.getContext();
        float density = root.getResources().getDisplayMetrics().density;
        int edge = Math.round(density * 52 * scale / 100);
        int offset = (rows - (layout.grid.size() + columns - 1) / columns) * columns;
        for (int row = 0; row < rows; row++) {
            LinearLayout line = new LinearLayout(context);
            root.addView(line, new LinearLayout.LayoutParams(-1, 0, 1));
            for (int col = 0; col < columns; col++) {
                int index = row * columns + col - offset;
                View cell = index >= 0 && index < layout.grid.size()
                        ? cell(page, pkg, layout.grid.get(index), edge, labels)
                        : new View(context);
                line.addView(cell, new LinearLayout.LayoutParams(0, -1, 1));
            }
        }
        if (!layout.dock.isEmpty()) {
            LinearLayout dock = new LinearLayout(context);
            GradientDrawable background = new GradientDrawable();
            background.setColor(0x42000000);
            background.setCornerRadius(32 * density);
            dock.setBackground(background);
            root.addView(dock, new LinearLayout.LayoutParams(-1, 0, 0.9f));
            for (String key : layout.dock) {
                dock.addView(cell(page, pkg, key, edge, false), new LinearLayout.LayoutParams(0, -1, 1));
            }
        }
    }

    private View cell(Page page, String pkg, String key, int edge, boolean showLabel) {
        Context context = page.root.getContext();
        LinearLayout cell = new LinearLayout(context) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int width = MeasureSpec.getSize(widthSpec);
                int height = MeasureSpec.getSize(heightSpec);
                int reserve = 0;
                if (showLabel) {
                    View text = getChildAt(1);
                    text.measure(widthSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                    reserve = text.getMeasuredHeight();
                }
                getChildAt(0).getLayoutParams().height = Math.max(1,
                        Math.min(edge, Math.min(width, height - reserve)));
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        String label = model.labels.get(key);
        cell.setContentDescription(label);
        ImageView image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cell.addView(image, new LinearLayout.LayoutParams(-1, edge));
        if (showLabel) {
            TextView title = new TextView(context);
            title.setGravity(Gravity.CENTER);
            title.setTextSize(12);
            title.setTextColor(Color.WHITE);
            title.setShadowLayer(5, 0, 2, Color.BLACK);
            title.setSingleLine();
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setText(label);
            cell.addView(title);
        }
        App app = App.getInstance();
        app.getBackgroundExecutor().execute(() -> {
            if (!pkg.equals(page.pkg)) return;
            AppFilter filter = AppFilterCache.get(app, pkg);
            String drawable = filter.drawableFor(key);
            Bitmap themed = drawable == null ? null : new IconPackUtil().loadThumbnail(pkg, drawable, edge);
            Bitmap icon = themed != null ? themed :
                    IconPackUtil.drawableToBitmap(model.apps.get(key).loadIcon(app.getPackageManager()));
            image.post(() -> {
                if (!pkg.equals(page.pkg)) return;
                image.setImageBitmap(icon);
                if (themed == null) cell.setContentDescription(context.getString(R.string.preview_original, label));
            });
        });
        return cell;
    }
}
