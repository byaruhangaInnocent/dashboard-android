package com.ebos.dashboard.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ebos.dashboard.R;
import com.ebos.dashboard.databinding.ItemDeadBinding;
import com.ebos.dashboard.databinding.ItemInventoryBinding;
import com.ebos.dashboard.inventory.InventoryModel;
import com.ebos.dashboard.util.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Draws product rows or dead-stock rows (never both at once). */
public class InventoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_PRODUCT = 0;
    private static final int TYPE_DEAD = 1;

    private final List<Object> rows = new ArrayList<>();
    private boolean showBranch;

    public void submit(List<InventoryModel.ProductLine> products, List<InventoryModel.DeadLine> dead, boolean showBranchNames) {
        rows.clear();
        rows.addAll(products);
        rows.addAll(dead);
        showBranch = showBranchNames;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position) instanceof InventoryModel.DeadLine ? TYPE_DEAD : TYPE_PRODUCT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_DEAD) {
            return new DeadHolder(ItemDeadBinding.inflate(inflater, parent, false));
        }
        return new ProductHolder(ItemInventoryBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object row = rows.get(position);
        if (holder instanceof ProductHolder) {
            ((ProductHolder) holder).bind((InventoryModel.ProductLine) row, showBranch);
        } else {
            ((DeadHolder) holder).bind((InventoryModel.DeadLine) row, showBranch);
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static String quantity(BigDecimal q) {
        if (q == null) {
            return "\u2014";
        }
        BigDecimal t = q.stripTrailingZeros();
        return (t.scale() < 0 ? t.setScale(0) : t).toPlainString();
    }

    private static String join(String a, String b, String c) {
        StringBuilder sb = new StringBuilder();
        for (String s : new String[] {a, b, c}) {
            if (s != null && !s.trim().isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(" \u00b7 ");
                }
                sb.append(s.trim());
            }
        }
        return sb.toString();
    }

    static final class ProductHolder extends RecyclerView.ViewHolder {
        private final ItemInventoryBinding ui;

        ProductHolder(ItemInventoryBinding ui) {
            super(ui.getRoot());
            this.ui = ui;
        }

        void bind(InventoryModel.ProductLine line, boolean showBranch) {
            Context c = ui.getRoot().getContext();
            ui.productName.setText(line.row.name.isEmpty() ? line.row.key : line.row.name);
            ui.productMeta.setText(join(line.row.category, line.row.code, showBranch ? line.branchName : null));
            ui.productQty.setText(quantity(line.row.quantity));
            int color = R.color.ebos_navy;
            int badge = 0;
            if (line.status == InventoryModel.Status.OUT) {
                color = R.color.ebos_red;
                badge = R.string.status_out;
            } else if (line.status == InventoryModel.Status.LOW) {
                color = R.color.ebos_amber;
                badge = R.string.status_low;
            }
            ui.productQty.setTextColor(c.getColor(color));
            if (badge == 0) {
                ui.productBadge.setVisibility(android.view.View.GONE);
            } else {
                ui.productBadge.setText(badge);
                ui.productBadge.setTextColor(c.getColor(color));
                ui.productBadge.setVisibility(android.view.View.VISIBLE);
            }
            ui.productPrices.setText(c.getString(R.string.inventory_prices,
                    Money.formatUgx(line.row.cost), Money.formatUgx(line.row.minPrice), Money.formatUgx(line.row.price)));
            ui.productValue.setText(c.getString(R.string.inventory_value, Money.formatUgx(line.row.stockValue)));
        }
    }

    static final class DeadHolder extends RecyclerView.ViewHolder {
        private final ItemDeadBinding ui;

        DeadHolder(ItemDeadBinding ui) {
            super(ui.getRoot());
            this.ui = ui;
        }

        void bind(InventoryModel.DeadLine line, boolean showBranch) {
            Context c = ui.getRoot().getContext();
            ui.deadName.setText(line.row.name);
            String when;
            if (line.row.neverSold) {
                when = c.getString(R.string.dead_never_sold);
            } else if (line.row.daysSinceLastSale != null) {
                when = c.getString(R.string.dead_days_ago, line.row.daysSinceLastSale);
            } else {
                when = null;
            }
            ui.deadMeta.setText(join(when, showBranch ? line.branchName : null, null));
            ui.deadValue.setText(Money.formatUgx(line.row.stockValue));
        }
    }
}
