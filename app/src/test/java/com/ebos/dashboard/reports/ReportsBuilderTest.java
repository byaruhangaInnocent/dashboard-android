package com.ebos.dashboard.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ebos.dashboard.dashboard.BranchInfo;
import com.ebos.dashboard.dashboard.MetricRow;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class ReportsBuilderTest {

    private static final List<BranchInfo> TWO = Arrays.asList(new BranchInfo("A", "Main"), new BranchInfo("B", "Kira"));
    private static final LocalDate D1 = LocalDate.parse("2026-12-01");
    private static final LocalDate D7 = LocalDate.parse("2026-12-07");

    /** sales, profit, expenses only. */
    private static MetricRow flow(String branch, String date, Long sales, Long profit, Long expenses) {
        return new MetricRow(branch, date, sales, profit, expenses, null, null, null, null, null, null);
    }

    /** balances only. */
    private static MetricRow bal(String branch, String date, Long stock, Long cash, Long bank, Long mobile, Long cd, Long sd) {
        return new MetricRow(branch, date, null, null, null, cash, bank, mobile, stock, cd, sd);
    }

    private static ReportsModel build(List<MetricRow> rows, String branch, LocalDate from, LocalDate to) {
        return ReportsBuilder.build(true, TWO, rows, branch, from, to);
    }

    @Test
    public void salesReportAddsBranchesPerDayAndTotalsThem() {
        List<MetricRow> rows = Arrays.asList(
                flow("A", "2026-12-02", 1000L, 300L, 100L), flow("B", "2026-12-02", 500L, 100L, 50L),
                flow("A", "2026-12-03", 2000L, 600L, 0L));
        ReportsModel m = build(rows, null, D1, D7);
        assertEquals(2, m.days.size());
        assertEquals("2026-12-02", m.days.get(0).date);
        assertEquals(1500L, m.days.get(0).sales);
        assertEquals(400L, m.days.get(0).profit);
        assertEquals(150L, m.days.get(0).expenses);
        assertEquals(3500L, m.totalSales);
        assertEquals(1000L, m.totalProfit);
        assertEquals(150L, m.totalExpenses);
    }

    @Test
    public void missingFiguresCountAsZeroLikeTheWeb() {
        ReportsModel m = build(Collections.singletonList(flow("A", "2026-12-02", 1000L, null, null)), null, D1, D7);
        assertEquals(1000L, m.totalSales);
        assertEquals(0L, m.totalProfit);
        assertEquals(0L, m.totalExpenses);
    }

    @Test
    public void rangeIncludesBothEndDatesAndNothingOutside() {
        List<MetricRow> rows = Arrays.asList(
                flow("A", "2026-11-30", 1L, 0L, 0L), flow("A", "2026-12-01", 10L, 0L, 0L),
                flow("A", "2026-12-07", 100L, 0L, 0L), flow("A", "2026-12-08", 1000L, 0L, 0L));
        ReportsModel m = build(rows, null, D1, D7);
        assertEquals(110L, m.totalSales);
        assertEquals(2, m.days.size());
    }

    @Test
    public void profitAndLossUsesTheWebArithmetic() {
        ReportsModel m = build(Arrays.asList(flow("A", "2026-12-02", 1000L, 300L, 100L),
                flow("A", "2026-12-03", 2000L, 500L, 900L)), null, D1, D7);
        assertEquals(3000L, m.revenue);
        assertEquals(2200L, m.costOfGoods);        // revenue - profit
        assertEquals(800L, m.grossProfit);         // profit
        assertEquals(1000L, m.totalExpenses);
        assertEquals(-200L, m.netProfit);          // profit - expenses, may be negative
    }

    @Test
    public void businessValueUsesEachBranchsNewestDayWhateverTheRange() {
        List<MetricRow> rows = Arrays.asList(
                bal("A", "2026-10-01", 1L, 1L, 1L, 1L, 1L, 1L),           // old, ignored
                bal("A", "2026-11-20", 1000L, 200L, 300L, 40L, 500L, 600L),
                bal("B", "2026-11-25", 2000L, 20L, 30L, 4L, 50L, 60L));
        ReportsModel.BusinessValue bv = build(rows, null, D1, D7).businessValue;
        assertNotNull(bv);
        assertEquals(3000L, bv.stock);
        assertEquals(220L, bv.cash);
        assertEquals(330L, bv.bank);
        assertEquals(44L, bv.mobile);
        assertEquals(550L, bv.customerDebt);
        assertEquals(660L, bv.supplierDebt);
        assertEquals(3000L + 220 + 330 + 44 + 550, bv.totalAssets);
        assertEquals(660L, bv.totalLiabilities);
        assertEquals(bv.totalAssets - 660L, bv.netValue);
        assertEquals(2, bv.branchesCounted);
        assertEquals("2026-11-20", bv.asOf);        // the older of the two newest days
    }

    @Test
    public void businessValueMissingBalancesCountAsZero() {
        ReportsModel.BusinessValue bv = build(Collections.singletonList(
                bal("A", "2026-11-20", null, 100L, null, null, null, null)), null, D1, D7).businessValue;
        assertEquals(100L, bv.totalAssets);
        assertEquals(0L, bv.totalLiabilities);
        assertEquals(100L, bv.netValue);
    }

    @Test
    public void selectedBranchOnlyCountsThatBranch() {
        List<MetricRow> rows = Arrays.asList(flow("A", "2026-12-02", 1000L, 0L, 0L), flow("B", "2026-12-02", 50L, 0L, 0L));
        ReportsModel m = build(rows, "B", D1, D7);
        assertEquals("B", m.selectedBranchId);
        assertEquals(50L, m.totalSales);
        assertEquals(1, m.branchesTotal);
    }

    @Test
    public void unknownBranchSelectionFallsBackToAllAndOtherBranchesAreIgnored() {
        List<MetricRow> rows = Arrays.asList(flow("A", "2026-12-02", 1000L, 0L, 0L), flow("SECRET", "2026-12-02", 7L, 0L, 0L));
        ReportsModel m = build(rows, "GONE", D1, D7);
        assertNull(m.selectedBranchId);
        assertEquals(1000L, m.totalSales);
    }

    @Test
    public void emptyMeansNothingSyncedNotAZeroReport() {
        ReportsModel m = build(new ArrayList<MetricRow>(), null, D1, D7);
        assertTrue(m.empty);
        assertNull(m.businessValue);
    }

    @Test
    public void aRangeWithNoFiguresIsNotEmptyButHasNoDays() {
        ReportsModel m = build(Collections.singletonList(flow("A", "2026-06-01", 1L, 0L, 0L)), null, D1, D7);
        assertFalse(m.empty);
        assertTrue(m.days.isEmpty());
        assertEquals(0L, m.totalSales);
        assertNotNull(m.businessValue);
    }

    @Test
    public void noReportsPermissionShowsNothing() {
        ReportsModel m = ReportsBuilder.build(false, TWO, Collections.singletonList(flow("A", "2026-12-02", 1L, 0L, 0L)),
                null, D1, D7);
        assertTrue(m.noAccess);
        assertTrue(m.days.isEmpty());
        assertNull(m.businessValue);
    }

    @Test
    public void swappedDatesAreCorrected() {
        ReportsModel m = build(Collections.singletonList(flow("A", "2026-12-02", 5L, 0L, 0L)), null, D7, D1);
        assertEquals("2026-12-01", m.from);
        assertEquals("2026-12-07", m.to);
        assertEquals(5L, m.totalSales);
        assertEquals(7, m.rangeDays);
    }

    @Test
    public void rangesLongerThanThePhoneHoldsAreClamped() {
        ReportsModel m = build(Collections.singletonList(flow("A", "2026-12-02", 5L, 0L, 0L)), null,
                LocalDate.parse("2020-01-01"), D7);
        assertEquals(ReportsBuilder.MAX_RANGE_DAYS, m.rangeDays);
        assertEquals("2026-12-07", m.to);
    }

    @Test
    public void chartHasOneBarPerCalendarDayWithGapsForMissingDays() {
        ReportsModel m = build(Collections.singletonList(flow("A", "2026-12-03", 700L, 0L, 0L)), null, D1, D7);
        assertTrue(m.chartAvailable);
        assertEquals(7, m.bars.size());
        assertEquals("2026-12-01", m.bars.get(0).date);
        assertNull(m.bars.get(0).minor);
        assertEquals(700L, (long) m.bars.get(2).minor);
        assertEquals("3", m.bars.get(2).label);
    }

    @Test
    public void noChartForVeryLongRanges() {
        ReportsModel m = build(Collections.singletonList(flow("A", "2026-12-03", 700L, 0L, 0L)), null,
                LocalDate.parse("2026-01-01"), D7);
        assertFalse(m.chartAvailable);
        assertTrue(m.bars.isEmpty());
        ReportsModel edge = build(Collections.singletonList(flow("A", "2026-12-03", 700L, 0L, 0L)), null,
                D7.minusDays(61), D7);
        assertTrue(edge.chartAvailable);
        assertEquals(62, edge.bars.size());
    }

    @Test
    public void presetsMeanWhatTheySay() {
        LocalDate today = LocalDate.parse("2026-12-07");
        ReportsBuilder.Range r7 = ReportsBuilder.presetRange(ReportsBuilder.Preset.LAST_7, today);
        assertEquals("2026-12-01", r7.from.toString());
        assertEquals("2026-12-07", r7.to.toString());
        assertEquals("2026-11-08", ReportsBuilder.presetRange(ReportsBuilder.Preset.LAST_30, today).from.toString());
        assertEquals("2026-09-09", ReportsBuilder.presetRange(ReportsBuilder.Preset.LAST_90, today).from.toString());
        ReportsBuilder.Range tm = ReportsBuilder.presetRange(ReportsBuilder.Preset.THIS_MONTH, today);
        assertEquals("2026-12-01", tm.from.toString());
        assertEquals("2026-12-07", tm.to.toString());
        ReportsBuilder.Range lm = ReportsBuilder.presetRange(ReportsBuilder.Preset.LAST_MONTH, today);
        assertEquals("2026-11-01", lm.from.toString());
        assertEquals("2026-11-30", lm.to.toString());
    }

    @Test
    public void lastMonthCrossesTheYearBoundaryAndHandlesLeapFebruary() {
        ReportsBuilder.Range jan = ReportsBuilder.presetRange(ReportsBuilder.Preset.LAST_MONTH, LocalDate.parse("2027-01-15"));
        assertEquals("2026-12-01", jan.from.toString());
        assertEquals("2026-12-31", jan.to.toString());
        ReportsBuilder.Range feb = ReportsBuilder.presetRange(ReportsBuilder.Preset.LAST_MONTH, LocalDate.parse("2028-03-10"));
        assertEquals("2028-02-01", feb.from.toString());
        assertEquals("2028-02-29", feb.to.toString());
    }
}
