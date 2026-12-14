package com.ebos.dashboard.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.util.Pair;
import androidx.lifecycle.ViewModelProvider;

import com.ebos.dashboard.EbosApp;
import com.ebos.dashboard.R;
import com.ebos.dashboard.dashboard.BranchInfo;
import com.ebos.dashboard.databinding.ActivityReportsBinding;
import com.ebos.dashboard.databinding.ItemDayRowBinding;
import com.ebos.dashboard.databinding.ItemReportRowBinding;
import com.ebos.dashboard.reports.ReportsBuilder;
import com.ebos.dashboard.reports.ReportsModel;
import com.ebos.dashboard.util.Money;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * Sales report, profit and loss, and business value, worked out on the phone from the stored figures with the
 * same arithmetic as the web reports page. Works offline; every report states the dates it covers.
 */
public class ReportsActivity extends AppCompatActivity {

    private ActivityReportsBinding ui;
    private ReportsViewModel vm;
    private ReportsModel current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = ActivityReportsBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());

        vm = new ViewModelProvider(this).get(ReportsViewModel.class);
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

        ui.modeGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                vm.setMode(modeFor(ids.get(0)));
                showMode();
            }
        });
        ui.rangeGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty() && ids.get(0) != R.id.rangeCustom) {
                vm.setPreset(presetFor(ids.get(0)));
            }
        });
        ui.rangeCustom.setOnClickListener(v -> showRangePicker());

        syncChips();
        showMode();
    }

    @Override
    protected void onResume() {
        super.onResume();
        vm.refreshToday();
    }

    // ------------------------------------------------------------------ rendering

    private void render(ReportsModel m) {
        if (m == null) {
            return;
        }
        current = m;
        ui.branchButton.setVisibility(!m.noAccess && m.branches.size() > 1 ? View.VISIBLE : View.GONE);
        ui.branchButton.setText(branchLabel(m));
        syncChips();
        ui.rangeText.setText(getString(R.string.range_text, formatDate(m.from), formatDate(m.to)));

        if (m.noAccess || m.empty) {
            ui.modeGroup.setVisibility(View.GONE);
            ui.rangeSection.setVisibility(View.GONE);
            ui.salesContent.setVisibility(View.GONE);
            ui.plCard.setVisibility(View.GONE);
            ui.bvContent.setVisibility(View.GONE);
            showMessage(m.noAccess ? R.string.reports_no_access : R.string.reports_empty);
            return;
        }
        ui.modeGroup.setVisibility(View.VISIBLE);

        // Sales report
        ui.totalsContainer.removeAllViews();
        addRow(ui.totalsContainer, R.string.report_total_sales, m.totalSales, false, false);
        addRow(ui.totalsContainer, R.string.report_total_profit, m.totalProfit, false, false);
        addRow(ui.totalsContainer, R.string.report_total_expenses, m.totalExpenses, false, false);

        ui.chartCard.setVisibility(m.chartAvailable && !m.days.isEmpty() ? View.VISIBLE : View.GONE);
        ui.chartHiddenText.setVisibility(!m.chartAvailable ? View.VISIBLE : View.GONE);
        if (m.chartAvailable) {
            ui.barChart.setBars(m.bars);
        }
        ui.daysContainer.removeAllViews();
        for (int i = m.days.size() - 1; i >= 0; i--) {          // newest first on a small screen
            ReportsModel.Day d = m.days.get(i);
            ItemDayRowBinding row = ItemDayRowBinding.inflate(getLayoutInflater(), ui.daysContainer, false);
            row.dayDate.setText(formatDate(d.date));
            row.daySales.setText(Money.formatUgx(d.sales));
            row.dayDetail.setText(getString(R.string.day_detail, Money.formatUgx(d.profit), Money.formatUgx(d.expenses)));
            ui.daysContainer.addView(row.getRoot());
        }

        // Profit and loss
        ui.plContainer.removeAllViews();
        addRow(ui.plContainer, R.string.pl_revenue, m.revenue, false, false);
        addRow(ui.plContainer, R.string.pl_cogs, m.costOfGoods, false, false);
        addRow(ui.plContainer, R.string.pl_gross, m.grossProfit, true, false);
        addRow(ui.plContainer, R.string.pl_expenses, m.totalExpenses, false, false);
        addRow(ui.plContainer, R.string.pl_net, m.netProfit, true, true);

        // Business value
        ui.bvSummaryContainer.removeAllViews();
        ui.bvDetailContainer.removeAllViews();
        ReportsModel.BusinessValue bv = m.businessValue;
        if (bv != null) {
            addRow(ui.bvSummaryContainer, R.string.bv_assets, bv.totalAssets, false, false);
            addRow(ui.bvSummaryContainer, R.string.bv_liabilities, bv.totalLiabilities, false, false);
            addRow(ui.bvSummaryContainer, R.string.bv_net, bv.netValue, true, true);
            addRow(ui.bvDetailContainer, R.string.bv_stock, bv.stock, false, false);
            addRow(ui.bvDetailContainer, R.string.bv_cash, bv.cash, false, false);
            addRow(ui.bvDetailContainer, R.string.bv_bank, bv.bank, false, false);
            addRow(ui.bvDetailContainer, R.string.bv_mobile, bv.mobile, false, false);
            addRow(ui.bvDetailContainer, R.string.bv_customer_debt, bv.customerDebt, false, false);
            addRow(ui.bvDetailContainer, R.string.bv_supplier_debt, bv.supplierDebt, false, false);
            ui.bvAsOfText.setText(bv.asOf == null ? "" : getString(R.string.bv_as_of, formatDate(bv.asOf)));
        }
        showMode();
    }

    /** Shows the pieces that belong to the chosen report. */
    private void showMode() {
        ReportsViewModel.Mode mode = vm.mode();
        ReportsModel m = current;
        boolean ready = m != null && !m.noAccess && !m.empty;
        if (!ready) {
            return;
        }
        boolean sales = mode == ReportsViewModel.Mode.SALES;
        boolean pl = mode == ReportsViewModel.Mode.PROFIT_LOSS;
        boolean bv = mode == ReportsViewModel.Mode.BUSINESS_VALUE;
        ui.rangeSection.setVisibility(bv ? View.GONE : View.VISIBLE);
        ui.salesContent.setVisibility(sales && !m.days.isEmpty() ? View.VISIBLE : View.GONE);
        ui.plCard.setVisibility(pl && !m.days.isEmpty() ? View.VISIBLE : View.GONE);
        ui.bvContent.setVisibility(bv && m.businessValue != null ? View.VISIBLE : View.GONE);
        if ((sales || pl) && m.days.isEmpty()) {
            showMessage(R.string.reports_no_days);
        } else {
            ui.messageText.setVisibility(View.GONE);
        }
    }

    private void addRow(LinearLayout parent, int label, long value, boolean bold, boolean colorBySign) {
        ItemReportRowBinding row = ItemReportRowBinding.inflate(getLayoutInflater(), parent, false);
        row.rowLabel.setText(label);
        row.rowValue.setText(Money.formatUgx(value));
        if (bold) {
            row.rowLabel.setTypeface(row.rowLabel.getTypeface(), android.graphics.Typeface.BOLD);
        }
        if (colorBySign && value < 0) {
            row.rowValue.setTextColor(getColor(R.color.ebos_red));
        }
        parent.addView(row.getRoot(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void showMessage(int res) {
        ui.messageText.setText(res);
        ui.messageText.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------------------------ controls

    private void syncChips() {
        int chip = chipFor(vm.preset());
        if (ui.rangeGroup.getCheckedChipId() != chip) {
            ui.rangeGroup.check(chip);
        }
        int mode = chipFor(vm.mode());
        if (ui.modeGroup.getCheckedChipId() != mode) {
            ui.modeGroup.check(mode);
        }
    }

    private static ReportsViewModel.Mode modeFor(int id) {
        if (id == R.id.chipPl) {
            return ReportsViewModel.Mode.PROFIT_LOSS;
        } else if (id == R.id.chipBv) {
            return ReportsViewModel.Mode.BUSINESS_VALUE;
        }
        return ReportsViewModel.Mode.SALES;
    }

    private static int chipFor(ReportsViewModel.Mode mode) {
        switch (mode) {
            case PROFIT_LOSS: return R.id.chipPl;
            case BUSINESS_VALUE: return R.id.chipBv;
            default: return R.id.chipSales;
        }
    }

    private static ReportsBuilder.Preset presetFor(int id) {
        if (id == R.id.rangeLast7) {
            return ReportsBuilder.Preset.LAST_7;
        } else if (id == R.id.rangeThisMonth) {
            return ReportsBuilder.Preset.THIS_MONTH;
        } else if (id == R.id.rangeLastMonth) {
            return ReportsBuilder.Preset.LAST_MONTH;
        } else if (id == R.id.rangeLast90) {
            return ReportsBuilder.Preset.LAST_90;
        }
        return ReportsBuilder.Preset.LAST_30;
    }

    private static int chipFor(ReportsBuilder.Preset p) {
        if (p == null) {
            return R.id.rangeCustom;
        }
        switch (p) {
            case LAST_7: return R.id.rangeLast7;
            case THIS_MONTH: return R.id.rangeThisMonth;
            case LAST_MONTH: return R.id.rangeLastMonth;
            case LAST_90: return R.id.rangeLast90;
            default: return R.id.rangeLast30;
        }
    }

    private void showRangePicker() {
        LocalDate from = current != null ? LocalDate.parse(current.from) : LocalDate.now().minusDays(29);
        LocalDate to = current != null ? LocalDate.parse(current.to) : LocalDate.now();
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.pick_range)
                .setSelection(new Pair<>(toMillis(from), toMillis(to)))
                .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection != null && selection.first != null && selection.second != null) {
                vm.setCustomRange(fromMillis(selection.first), fromMillis(selection.second));
            }
        });
        // However the picker closes, the chips must show what is really selected.
        picker.addOnDismissListener(d -> syncChips());
        picker.show(getSupportFragmentManager(), "range");
    }

    private static long toMillis(LocalDate d) {
        return d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    private static LocalDate fromMillis(long ms) {
        return Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate();
    }

    private String branchLabel(ReportsModel m) {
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
            return LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()));
        } catch (DateTimeParseException e) {
            return iso;
        }
    }
}
