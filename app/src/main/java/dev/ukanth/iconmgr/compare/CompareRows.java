package dev.ukanth.iconmgr.compare;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.IconPackUtil;
import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.dao.IPObj;

final class CompareRows extends ListAdapter<Comparison.Row, CompareRows.Holder> {
    interface Listener {
        void open(Comparison.Row row, IPObj pack, String drawable);
    }

    private final List<IPObj> packs;
    private final Listener listener;
    private final IconPackUtil util = new IconPackUtil();

    CompareRows(List<IPObj> packs, Listener listener) {
        super(new DiffUtil.ItemCallback<Comparison.Row>() {
            @Override
            public boolean areItemsTheSame(@NonNull Comparison.Row a, @NonNull Comparison.Row b) {
                return a.component.equals(b.component);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Comparison.Row a, @NonNull Comparison.Row b) {
                return a.label.equals(b.label) && a.personal == b.personal
                        && java.util.Arrays.equals(a.icons, b.icons);
            }
        });
        this.packs = packs;
        this.listener = listener;
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView label;
        final View[] cells;
        volatile Comparison.Row bound;

        Holder(LinearLayout line, int columns) {
            super(line);
            line.setGravity(Gravity.CENTER_VERTICAL);
            label = new TextView(line.getContext());
            label.setGravity(Gravity.CENTER);
            label.setTextSize(13);
            line.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            cells = new View[columns];
            for (int i = 0; i < columns; i++) {
                cells[i] = LayoutInflater.from(line.getContext()).inflate(R.layout.compare_cell, line, false);
                line.addView(cells[i]);
            }
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        LinearLayout line = new LinearLayout(parent.getContext());
        line.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return new Holder(line, packs.size());
    }

    @Override
    public void onViewRecycled(@NonNull Holder holder) {
        holder.bound = null;
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Comparison.Row row = getItem(position);
        holder.bound = row;
        holder.label.setText(row.label);
        Context context = holder.itemView.getContext();
        int size = Math.round(46 * context.getResources().getDisplayMetrics().density);
        for (int i = 0; i < packs.size(); i++) {
            IPObj pack = packs.get(i);
            String drawable = row.icons[i];
            View cell = holder.cells[i];
            ImageView image = cell.findViewById(R.id.compare_icon);
            TextView gap = cell.findViewById(R.id.compare_gap);
            cell.setContentDescription(context.getString(drawable == null ? R.string.compare_missing
                    : R.string.compare_label, row.label, pack.getIconName()));
            cell.setOnClickListener(v -> listener.open(row, pack, drawable));
            image.setImageDrawable(null);
            image.setVisibility(drawable == null ? View.GONE : View.VISIBLE);
            gap.setVisibility(drawable == null ? View.VISIBLE : View.GONE);
            if (drawable == null) continue;
            App.getInstance().getBackgroundExecutor().execute(() -> {
                if (holder.bound != row) return;
                Bitmap icon = util.loadThumbnail(pack.getIconPkg(), drawable, size);
                image.post(() -> {
                    if (holder.bound == row) image.setImageBitmap(icon);
                });
            });
        }
    }
}
