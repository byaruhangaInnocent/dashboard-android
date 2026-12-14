package com.ebos.dashboard.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.ebos.dashboard.AppContainer;
import com.ebos.dashboard.EbosApp;
import com.ebos.dashboard.R;
import com.ebos.dashboard.auth.AuthRepository;
import com.ebos.dashboard.dashboard.BranchInfo;
import com.ebos.dashboard.dashboard.DashboardBuilder;
import com.ebos.dashboard.dashboard.DashboardModel;
import com.ebos.dashboard.databinding.ActivityMainBinding;
import com.ebos.dashboard.databinding.ItemTileBinding;
import com.ebos.dashboard.util.Money;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * The dashboard. Everything on screen comes from the local database (see DashboardViewModel), so it opens
 * instantly and works offline; the card at the bottom shows how fresh the figures are.
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding ui;
    private SyncStatusViewModel vm;
    private DashboardViewModel dashboardVm;
    private DashboardModel current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());

        AppContainer container = ((EbosApp) getApplication()).container();
        vm = new ViewModelProvider(this).get(SyncStatusViewModel.class);
        dashboardVm = new ViewModelProvider(this).get(DashboardViewModel.class);

        vm.session().observe(this, s -> {
            if (s != null) {
                ui.businessName.setText(s.tenantName == null ? "" : s.tenantName);
                ui.userLine.setText(s.displayName != null && !s.displayName.isEmpty() ? s.displayName : s.email);
                ui.inventoryButton.setVisibility(s.permInventory ? View.VISIBLE : View.GONE);
                ui.reportsButton.setVisibility(s.permReports ? View.VISIBLE : View.GONE);
            }
        });
        vm.status().observe(this, this::render);
        dashboardVm.model().observe(this, this::renderDashboard);

        // The server ended the session (revoked, or account/business disabled).
        container.sessionEnded().observe(this, disabled -> {
            if (disabled == null) {
                return;
            }
            Intent i = new Intent(this, LoginActivity.class).putExtra("accountRemoved", disabled);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        });

        ui.syncButton.setOnClickListener(v -> vm.syncNow());
        ui.signOutButton.setOnClickListener(v -> signOut(false));
        ui.branchButton.setOnClickListener(v -> chooseBranch());
        ui.inventoryButton.setOnClickListener(v -> startActivity(new Intent(this, InventoryActivity.class)));
        ui.reportsButton.setOnClickListener(v -> startActivity(new Intent(this, ReportsActivity.class)));
        ui.prevDateButton.setOnClickListener(v -> {
            if (current != null && current.prevDate != null) {
                dashboardVm.showDate(current.prevDate);
            }
        });
        ui.nextDateButton.setOnClickListener(v -> {
            if (current != null && current.nextDate != null) {
                dashboardVm.showDate(current.nextDate);
            }
        });
        ui.barChart.setOnBarClick(index -> {
            if (current != null && index >= 0 && index < current.bars.size()) {
                DashboardModel.Bar bar = current.bars.get(index);
                if (bar.minor != null) {           // only days that have a figure can be opened
                    dashboardVm.showDate(bar.date);
                }
            }
        });
    }

    // ------------------------------------------------------------------ dashboard

    private void renderDashboard(DashboardModel m) {
        if (m == null) {
            return;
        }
        current = m;

        boolean showControls = !m.noAccess;
        ui.branchButton.setVisibility(showControls && m.branches.size() > 1 ? View.VISIBLE : View.GONE);
        ui.branchButton.setText(branchLabel(m));
        ui.dateRow.setVisibility(m.date != null ? View.VISIBLE : View.GONE);
        ui.reportedText.setVisibility(m.date != null ? View.VISIBLE : View.GONE);

        ui.tilesContainer.removeAllViews();
        ui.trendCard.setVisibility(View.GONE);

        if (m.noAccess) {
            showMessage(R.string.dashboard_no_access);
            return;
        }
        if (m.empty) {
            showMessage(R.string.dashboard_empty);
            return;
        }

        ui.dateText.setText(formatDate(m.date));
        ui.prevDateButton.setEnabled(m.prevDate != null);
        ui.nextDateButton.setEnabled(m.nextDate != null);
        ui.reportedText.setText(getString(R.string.branches_reported, m.branchesReported, m.branchesTotal));

        if (m.tiles.isEmpty()) {
            showMessage(R.string.dashboard_no_items);
        } else {
            ui.messageText.setVisibility(View.GONE);
            renderTiles(m.tiles);
        }
        if (!m.bars.isEmpty()) {
            ui.trendCard.setVisibility(View.VISIBLE);
            ui.barChart.setBars(m.bars);
        }
    }

    private void showMessage(int res) {
        ui.messageText.setText(res);
        ui.messageText.setVisibility(View.VISIBLE);
    }

    private void renderTiles(List<DashboardModel.Tile> tiles) {
        int margin = dp(6);
        LinearLayout row = null;
        for (int i = 0; i < tiles.size(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setBaselineAligned(false);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = dp(8);
                ui.tilesContainer.addView(row, rp);
            }
            DashboardModel.Tile t = tiles.get(i);
            ItemTileBinding tile = ItemTileBinding.inflate(getLayoutInflater(), row, false);
            tile.tileLabel.setText(tileLabel(t.key));
            tile.tileValue.setText(Money.formatUgx(t.minor));
            if (t.minor != null && t.minor < 0) {
                tile.tileValue.setTextColor(getColor(R.color.ebos_red));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            p.setMargins(i % 2 == 0 ? 0 : margin, 0, i % 2 == 0 ? margin : 0, 0);
            row.addView(tile.getRoot(), p);
        }
        if (tiles.size() % 2 == 1 && row != null) {
            View filler = new View(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 1, 1f);
            p.setMargins(margin, 0, 0, 0);
            row.addView(filler, p);
        }
    }

    private int tileLabel(String key) {
        switch (key) {
            case DashboardBuilder.SALES: return R.string.tile_sales;
            case DashboardBuilder.PROFIT: return R.string.tile_profit;
            case DashboardBuilder.CASH: return R.string.tile_cash;
            case DashboardBuilder.BANK: return R.string.tile_bank;
            case DashboardBuilder.MOBILE: return R.string.tile_mobile;
            case DashboardBuilder.STOCK: return R.string.tile_stock;
            case DashboardBuilder.CUSTOMER_DEBT: return R.string.tile_customer_debt;
            case DashboardBuilder.SUPPLIER_DEBT: return R.string.tile_supplier_debt;
            default: return R.string.app_name;
        }
    }

    private String branchLabel(DashboardModel m) {
        if (m.selectedBranchId != null) {
            for (BranchInfo b : m.branches) {
                if (b.id.equals(m.selectedBranchId)) {
                    return b.name;
                }
            }
        }
        return getString(R.string.all_branches);
    }

    private void chooseBranch() {
        if (current == null || current.branches.isEmpty()) {
            return;
        }
        final List<BranchInfo> branches = current.branches;
        String[] names = new String[branches.size() + 1];
        names[0] = getString(R.string.all_branches);
        int checked = 0;
        for (int i = 0; i < branches.size(); i++) {
            names[i + 1] = branches.get(i).name;
            if (branches.get(i).id.equals(current.selectedBranchId)) {
                checked = i + 1;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.choose_branch)
                .setSingleChoiceItems(names, checked, (dialog, which) -> {
                    dashboardVm.selectBranch(which == 0 ? null : branches.get(which - 1).id);
                    dialog.dismiss();
                })
                .show();
    }

    private String formatDate(String iso) {
        try {
            LocalDate d = LocalDate.parse(iso);
            String text = d.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault()));
            return d.equals(LocalDate.now()) ? getString(R.string.date_today, text) : text;
        } catch (DateTimeParseException e) {
            return iso;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------------ sync status (unchanged)

    private void render(SyncStatus s) {
        if (s == null) {
            return;
        }
        ui.connectionText.setText(s.online ? R.string.status_online : R.string.status_offline);
        ui.connectionText.setTextColor(getColor(s.online ? R.color.ebos_green : R.color.ebos_amber));

        if (s.syncing) {
            ui.lastSyncText.setText(R.string.syncing);
        } else if (s.neverSynced()) {
            ui.lastSyncText.setText(R.string.never_synced);
        } else {
            CharSequence rel = DateUtils.getRelativeTimeSpanString(s.lastSuccessAtMs, s.nowMs, DateUtils.MINUTE_IN_MILLIS);
            ui.lastSyncText.setText(getString(R.string.last_synced, rel));
        }
        ui.syncProgress.setVisibility(s.syncing ? View.VISIBLE : View.INVISIBLE);
        ui.syncButton.setEnabled(!s.syncing);

        ui.pendingText.setVisibility(s.pending > 0 ? View.VISIBLE : View.GONE);
        ui.pendingText.setText(getString(R.string.pending_changes, s.pending));
        ui.attentionText.setVisibility(s.needsAttention > 0 ? View.VISIBLE : View.GONE);
        ui.attentionText.setText(getString(R.string.attention_changes, s.needsAttention));
        ui.staleText.setVisibility(s.stale() ? View.VISIBLE : View.GONE);
    }

    private void signOut(boolean force) {
        vm.signOut(force, status -> runOnUiThread(() -> {
            if (status == AuthRepository.LogoutStatus.BLOCKED_PENDING_CHANGES) {
                new MaterialAlertDialogBuilder(this)
                        .setMessage(R.string.logout_blocked)
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.sign_out_anyway, (d, w) -> signOut(true))
                        .show();
            } else {
                Intent i = new Intent(this, LoginActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }
        }));
    }
}
