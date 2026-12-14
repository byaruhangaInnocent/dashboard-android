package com.ebos.dashboard.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.ebos.dashboard.EbosApp;
import com.ebos.dashboard.R;
import com.ebos.dashboard.dashboard.BranchInfo;
import com.ebos.dashboard.databinding.ActivityInventoryBinding;
import com.ebos.dashboard.inventory.InventoryModel;
import com.ebos.dashboard.util.Money;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * Products and dead stock for the signed-in business, read from the local database (works offline).
 * The figures are the desktop app's own latest snapshot; the "as of" line says how fresh they are.
 */
public class InventoryActivity extends AppCompatActivity {

    private ActivityInventoryBinding ui;
    private InventoryViewModel vm;
    private final InventoryAdapter adapter = new InventoryAdapter();
    private InventoryModel current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = ActivityInventoryBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());

        ui.list.setLayoutManager(new LinearLayoutManager(this));
        ui.list.setAdapter(adapter);
        vm = new ViewModelProvider(this).get(InventoryViewModel.class);
        vm.model().observe(this, this::render);

        // The server ended the session (revoked, or account/business disabled).
        ((EbosApp) getApplication()).container().sessionEnded().observe(this, disabled -> {
            if (disabled == null) {
                return;
            }
            Intent i = new Intent(this, LoginActivity.class).putExtra("accountRemoved", disabled);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        });

        ui.backButton.setOnClickListener(v -> finish());
        ui.branchButton.setOnClickListener(v -> chooseBranch());
        ui.chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                vm.setFilter(filterFor(checkedIds.get(0)));
            }
        });
        ui.searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                vm.setQuery(s.toString());
            }
        });
    }

    private void render(InventoryModel m) {
        if (m == null) {
            return;
        }
        current = m;

        ui.branchButton.setVisibility(!m.noAccess && m.branches.size() > 1 ? View.VISIBLE : View.GONE);
        ui.branchButton.setText(branchLabel(m));

        if (m.noAccess || m.empty) {
            ui.summaryCard.setVisibility(View.GONE);
            ui.asOfText.setVisibility(View.GONE);
            ui.chipGroup.setEnabled(false);
            ui.deadSummaryText.setVisibility(View.GONE);
            adapter.submit(java.util.Collections.<InventoryModel.ProductLine>emptyList(),
                    java.util.Collections.<InventoryModel.DeadLine>emptyList(), false);
            showMessage(m.noAccess ? R.string.inventory_no_access : R.string.inventory_empty);
            return;
        }
        ui.chipGroup.setEnabled(true);

        // Keep the chip in step with the remembered filter (for example after the screen is rotated).
        int chip = chipFor(m.filter);
        if (ui.chipGroup.getCheckedChipId() != chip) {
            ui.chipGroup.check(chip);
        }

        ui.summaryCard.setVisibility(View.VISIBLE);
        ui.statStockValue.setText(Money.formatUgx(m.stockValue));
        ui.statProducts.setText(String.valueOf(m.productCount));
        ui.statLow.setText(String.valueOf(m.low));
        ui.statOut.setText(String.valueOf(m.out));

        if (m.asOf != null) {
            ui.asOfText.setText(getString(R.string.as_of, formatDate(m.asOf)));
            ui.asOfText.setVisibility(View.VISIBLE);
        } else {
            ui.asOfText.setVisibility(View.GONE);
        }

        if (m.filter == InventoryModel.Filter.DEAD) {
            String value = Money.formatUgx(m.deadValue);
            ui.deadSummaryText.setText(m.deadSharePct == null
                    ? getString(R.string.dead_summary_no_share, m.deadCount, value, m.thresholdDays)
                    : getString(R.string.dead_summary, m.deadCount, value, m.deadSharePct.toPlainString(), m.thresholdDays));
            ui.deadSummaryText.setVisibility(View.VISIBLE);
        } else {
            ui.deadSummaryText.setVisibility(View.GONE);
        }

        adapter.submit(m.products, m.dead, m.showBranchNames);
        boolean nothing = m.filter == InventoryModel.Filter.DEAD ? m.dead.isEmpty() : m.products.isEmpty();
        if (!nothing) {
            ui.messageText.setVisibility(View.GONE);
        } else if (!m.query.isEmpty()) {
            showMessage(R.string.inventory_no_match);
        } else if (m.filter == InventoryModel.Filter.DEAD) {
            showMessage(R.string.inventory_no_dead);
        } else if (m.productCount == 0) {
            showMessage(R.string.inventory_no_products);
        } else {
            showMessage(R.string.inventory_no_match);
        }
    }

    private void showMessage(int res) {
        ui.messageText.setText(res);
        ui.messageText.setVisibility(View.VISIBLE);
    }

    private static InventoryModel.Filter filterFor(int chipId) {
        if (chipId == R.id.chipLow) {
            return InventoryModel.Filter.LOW;
        } else if (chipId == R.id.chipOut) {
            return InventoryModel.Filter.OUT;
        } else if (chipId == R.id.chipDead) {
            return InventoryModel.Filter.DEAD;
        }
        return InventoryModel.Filter.ALL;
    }

    private static int chipFor(InventoryModel.Filter f) {
        switch (f) {
            case LOW: return R.id.chipLow;
            case OUT: return R.id.chipOut;
            case DEAD: return R.id.chipDead;
            default: return R.id.chipAll;
        }
    }

    private String branchLabel(InventoryModel m) {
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
                    vm.selectBranch(which == 0 ? null : branches.get(which - 1).id);
                    dialog.dismiss();
                })
                .show();
    }

    private String formatDate(String iso) {
        try {
            return LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault()));
        } catch (DateTimeParseException e) {
            return iso;
        }
    }
}
