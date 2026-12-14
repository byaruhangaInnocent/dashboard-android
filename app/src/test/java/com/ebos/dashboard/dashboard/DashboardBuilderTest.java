package com.ebos.dashboard.dashboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class DashboardBuilderTest {

    private static final List<BranchInfo> TWO = Arrays.asList(new BranchInfo("A", "Main"), new BranchInfo("B", "Kira"));

    private static MetricRow row(String branch, String date, Long sales, Long cash) {
        return new MetricRow(branch, date, sales, 10L, cash, 5L, 1L, 100L, 7L, 3L);
    }

    private static DashboardModel.Tile tile(DashboardModel m, String key) {
        for (DashboardModel.Tile t : m.tiles) {
            if (t.key.equals(key)) {
                return t;
            }
        }
        return null;
    }

    @Test
    public void allBranchesAddsUpOnLatestDate() {
        List<MetricRow> rows = Arrays.asList(
                row("A", "2026-12-05", 100L, 1000L), row("A", "2026-12-06", 200L, 2000L), row("B", "2026-12-06", 300L, 500L));
        DashboardModel m = DashboardBuilder.build(null, true, TWO, rows, null, null);
        assertEquals("2026-12-06", m.date);
        assertEquals(500L, (long) tile(m, DashboardBuilder.SALES).minor);
        assertEquals(2500L, (long) tile(m, DashboardBuilder.CASH).minor);
        assertEquals(2, m.branchesReported);
        assertEquals(2, m.branchesTotal);
        assertEquals(8, m.tiles.size());
    }

    @Test
    public void selectedBranchOnlyCountsThatBranch() {
        List<MetricRow> rows = Arrays.asList(row("A", "2026-12-06", 200L, 2000L), row("B", "2026-12-06", 300L, 500L));
        DashboardModel m = DashboardBuilder.build(null, true, TWO, rows, "B", null);
        assertEquals("B", m.selectedBranchId);
        assertEquals(300L, (long) tile(m, DashboardBuilder.SALES).minor);
        assertEquals(1, m.branchesTotal);
    }

    @Test
    public void unknownSelectedBranchFallsBackToAll() {
        List<MetricRow> rows = Collections.singletonList(row("A", "2026-12-06", 200L, 2000L));
        DashboardModel m = DashboardBuilder.build(null, true, TWO, rows, "GONE", null);
        assertNull(m.selectedBranchId);
        assertEquals(2, m.branchesTotal);
        assertEquals(1, m.branchesReported);
    }

    @Test
    public void restrictedUserOnlySeesAllowedTiles() {
        List<MetricRow> rows = Collections.singletonList(row("A", "2026-12-06", 200L, 2000L));
        DashboardModel m = DashboardBuilder.build("SALES_BILLED,CASH_BALANCE", true, TWO, rows, null, null);
        assertEquals(2, m.tiles.size());
        assertEquals(DashboardBuilder.SALES, m.tiles.get(0).key);
        assertEquals(DashboardBuilder.CASH, m.tiles.get(1).key);
        assertEquals(DashboardBuilder.TREND_DAYS, m.bars.size());
    }

    @Test
    public void noTrendChartWithoutSalesItem() {
        List<MetricRow> rows = Collections.singletonList(row("A", "2026-12-06", 200L, 2000L));
        DashboardModel m = DashboardBuilder.build("CASH_BALANCE", true, TWO, rows, null, null);
        assertEquals(1, m.tiles.size());
        assertTrue(m.bars.isEmpty());
    }

    @Test
    public void dashOrEmptyMeansNoItems() {
        List<MetricRow> rows = Collections.singletonList(row("A", "2026-12-06", 200L, 2000L));
        assertTrue(DashboardBuilder.build("-", true, TWO, rows, null, null).tiles.isEmpty());
        assertTrue(DashboardBuilder.build("", true, TWO, rows, null, null).tiles.isEmpty());
    }

    @Test
    public void missingFigureIsNullNeverZero() {
        MetricRow noSales = new MetricRow("A", "2026-12-06", null, null, 9L, null, null, null, null, null);
        DashboardModel m = DashboardBuilder.build(null, true, TWO, Collections.singletonList(noSales), null, null);
        assertNull(tile(m, DashboardBuilder.SALES).minor);
        assertEquals(9L, (long) tile(m, DashboardBuilder.CASH).minor);
    }

    @Test
    public void oneBranchMissingAFigureStillSumsTheOthers() {
        MetricRow a = new MetricRow("A", "2026-12-06", null, null, null, null, null, null, null, null);
        MetricRow b = row("B", "2026-12-06", 300L, 1L);
        DashboardModel m = DashboardBuilder.build(null, true, TWO, Arrays.asList(a, b), null, null);
        assertEquals(300L, (long) tile(m, DashboardBuilder.SALES).minor);
    }

    @Test
    public void dateNavigationUsesAvailableDays() {
        List<MetricRow> rows = Arrays.asList(row("A", "2026-12-01", 1L, 1L), row("A", "2026-12-04", 2L, 1L), row("A", "2026-12-06", 3L, 1L));
        DashboardModel latest = DashboardBuilder.build(null, true, TWO, rows, null, null);
        assertEquals("2026-12-06", latest.date);
        assertEquals("2026-12-04", latest.prevDate);
        assertNull(latest.nextDate);
        DashboardModel mid = DashboardBuilder.build(null, true, TWO, rows, null, "2026-12-04");
        assertEquals("2026-12-01", mid.prevDate);
        assertEquals("2026-12-06", mid.nextDate);
        assertEquals(2L, (long) tile(mid, DashboardBuilder.SALES).minor);
    }

    @Test
    public void requestedDateWithNoDataFallsBackToLatest() {
        List<MetricRow> rows = Collections.singletonList(row("A", "2026-12-06", 3L, 1L));
        assertEquals("2026-12-06", DashboardBuilder.build(null, true, TWO, rows, null, "2026-01-01").date);
    }

    @Test
    public void trendHasFourteenDaysWithGapsAndSelectedLast() {
        List<MetricRow> rows = Arrays.asList(row("A", "2026-12-06", 600L, 1L), row("A", "2026-12-03", 300L, 1L));
        DashboardModel m = DashboardBuilder.build(null, true, TWO, rows, null, null);
        assertEquals(14, m.bars.size());
        DashboardModel.Bar last = m.bars.get(13);
        assertEquals("2026-12-06", last.date);
        assertEquals("6", last.label);
        assertTrue(last.selected);
        assertEquals(600L, (long) last.minor);
        assertEquals("2026-12-03", m.bars.get(10).date);
        assertEquals(300L, (long) m.bars.get(10).minor);
        assertNull(m.bars.get(11).minor);
        assertFalse(m.bars.get(12).selected);
        assertEquals("2026-11-23", m.bars.get(0).date);
    }

    @Test
    public void noDashboardPermissionShowsNothing() {
        DashboardModel m = DashboardBuilder.build(null, false, TWO,
                Collections.singletonList(row("A", "2026-12-06", 3L, 1L)), null, null);
        assertTrue(m.noAccess);
        assertTrue(m.tiles.isEmpty());
        assertNull(m.date);
    }

    @Test
    public void nothingSyncedYetIsEmptyNotZero() {
        DashboardModel m = DashboardBuilder.build(null, true, TWO, new ArrayList<MetricRow>(), null, null);
        assertTrue(m.empty);
        assertFalse(m.noAccess);
        assertTrue(m.tiles.isEmpty());
    }

    @Test
    public void rowsOfBranchesTheUserCannotSeeAreIgnored() {
        List<MetricRow> rows = Arrays.asList(row("A", "2026-12-06", 100L, 1L), row("OTHER", "2026-12-06", 999L, 1L));
        DashboardModel m = DashboardBuilder.build(null, true, TWO, rows, null, null);
        assertEquals(100L, (long) tile(m, DashboardBuilder.SALES).minor);
    }

    @Test
    public void negativeFiguresAreKept() {
        List<MetricRow> rows = Collections.singletonList(
                new MetricRow("A", "2026-12-06", 5L, -40L, 1L, 1L, 1L, 1L, 1L, 1L));
        DashboardModel m = DashboardBuilder.build(null, true, TWO, rows, null, null);
        assertEquals(-40L, (long) tile(m, DashboardBuilder.PROFIT).minor);
    }
}
