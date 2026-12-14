package com.ebos.dashboard.inventory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ebos.dashboard.dashboard.BranchInfo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class InventoryBuilderTest {

    private static final List<BranchInfo> TWO = Arrays.asList(new BranchInfo("A", "Main"), new BranchInfo("B", "Kira"));

    private static InvRow item(String branch, String key, String name, String qty, String reorder) {
        return new InvRow(branch, key, key, name, "Drinks",
                qty == null ? null : new BigDecimal(qty), reorder == null ? null : new BigDecimal(reorder),
                1200L, 1500L, 1800L, 10000L);
    }

    private static InvMeta meta(String branch, String asOf, int threshold, Long stock) {
        return new InvMeta(branch, asOf, threshold, stock);
    }

    private static InventoryModel all(List<InvRow> items, List<DeadRow> dead, List<InvMeta> metas) {
        return InventoryBuilder.build(true, TWO, items, dead, metas, null, InventoryModel.Filter.ALL, "");
    }

    @Test
    public void availabilityFollowsTheServerRules() {
        List<InvRow> items = Arrays.asList(
                item("A", "1", "Soda", "20", "5"),      // in stock
                item("A", "2", "Water", "5", "5"),      // at reorder level = low
                item("A", "3", "Juice", "0", "5"),      // out
                item("A", "4", "Beer", "-2", "5"),      // negative = out
                item("A", "5", "Gum", null, "5"));      // no quantity: counted as a product, not as stock
        InventoryModel m = all(items, new ArrayList<DeadRow>(), Collections.singletonList(meta("A", "2026-12-06", 90, 50000L)));
        assertEquals(5, m.productCount);
        assertEquals(1, m.inStock);
        assertEquals(1, m.low);
        assertEquals(2, m.out);
    }

    @Test
    public void noReorderLevelMeansNeverLowButStillOutAtZero() {
        InventoryModel m = all(Arrays.asList(item("A", "1", "Soda", "1", null), item("A", "2", "Tea", "0", null)),
                new ArrayList<DeadRow>(), Collections.singletonList(meta("A", "2026-12-06", 90, 1L)));
        assertEquals(1, m.inStock);
        assertEquals(0, m.low);
        assertEquals(1, m.out);
    }

    @Test
    public void allFilterShowsLowAndOutFirstThenByName() {
        List<InvRow> items = Arrays.asList(
                item("A", "1", "Zebra", "20", "5"), item("A", "2", "Apple", "20", "5"),
                item("A", "3", "Mango", "1", "5"));
        InventoryModel m = all(items, new ArrayList<DeadRow>(), Collections.singletonList(meta("A", "2026-12-06", 90, 1L)));
        assertEquals("Mango", m.products.get(0).row.name);
        assertEquals("Apple", m.products.get(1).row.name);
        assertEquals("Zebra", m.products.get(2).row.name);
    }

    @Test
    public void lowFilterListsOutFirstThenMostUrgent() {
        List<InvRow> items = Arrays.asList(
                item("A", "1", "HalfLeft", "5", "10"),   // 0.5
                item("A", "2", "NearlyOut", "1", "10"),  // 0.1
                item("A", "3", "Gone", "0", "10"),       // out
                item("A", "4", "Fine", "50", "10"));
        InventoryModel m = InventoryBuilder.build(true, TWO, items, new ArrayList<DeadRow>(),
                Collections.singletonList(meta("A", "2026-12-06", 90, 1L)), null, InventoryModel.Filter.LOW, "");
        assertEquals(3, m.products.size());
        assertEquals("Gone", m.products.get(0).row.name);
        assertEquals("NearlyOut", m.products.get(1).row.name);
        assertEquals("HalfLeft", m.products.get(2).row.name);
    }

    @Test
    public void outFilterOnlyShowsOutOfStock() {
        List<InvRow> items = Arrays.asList(item("A", "1", "Gone", "0", "10"), item("A", "2", "Low", "3", "10"));
        InventoryModel m = InventoryBuilder.build(true, TWO, items, new ArrayList<DeadRow>(),
                Collections.singletonList(meta("A", "2026-12-06", 90, 1L)), null, InventoryModel.Filter.OUT, "");
        assertEquals(1, m.products.size());
        assertEquals("Gone", m.products.get(0).row.name);
    }

    @Test
    public void searchMatchesNameCodeAndCategoryIgnoringCase() {
        List<InvRow> items = Arrays.asList(
                new InvRow("A", "k1", "SKU-77", "Cola", "Soft drinks", BigDecimal.ONE, null, null, null, null, null),
                new InvRow("A", "k2", "X", "Bread", "Bakery", BigDecimal.ONE, null, null, null, null, null));
        List<InvMeta> metas = Collections.singletonList(meta("A", "2026-12-06", 90, 1L));
        assertEquals("Cola", search(items, metas, "cOLa"));
        assertEquals("Cola", search(items, metas, "sku-77"));
        assertEquals("Bread", search(items, metas, "bakery"));
        assertEquals(0, InventoryBuilder.build(true, TWO, items, new ArrayList<DeadRow>(), metas, null,
                InventoryModel.Filter.ALL, "nothing").products.size());
    }

    private static String search(List<InvRow> items, List<InvMeta> metas, String q) {
        InventoryModel m = InventoryBuilder.build(true, TWO, items, new ArrayList<DeadRow>(), metas, null,
                InventoryModel.Filter.ALL, q);
        assertEquals(1, m.products.size());
        return m.products.get(0).row.name;
    }

    @Test
    public void summaryIsNotAffectedBySearchOrFilter() {
        List<InvRow> items = Arrays.asList(item("A", "1", "Soda", "20", "5"), item("A", "2", "Juice", "0", "5"));
        InventoryModel m = InventoryBuilder.build(true, TWO, items, new ArrayList<DeadRow>(),
                Collections.singletonList(meta("A", "2026-12-06", 90, 1L)), null, InventoryModel.Filter.OUT, "juice");
        assertEquals(2, m.productCount);
        assertEquals(1, m.inStock);
        assertEquals(1, m.out);
        assertEquals(1, m.products.size());
    }

    @Test
    public void selectedBranchOnlyShowsThatBranch() {
        List<InvRow> items = Arrays.asList(item("A", "1", "Soda", "20", "5"), item("B", "1", "Soda", "3", "5"));
        List<InvMeta> metas = Arrays.asList(meta("A", "2026-12-06", 90, 100L), meta("B", "2026-12-05", 90, 200L));
        InventoryModel m = InventoryBuilder.build(true, TWO, items, new ArrayList<DeadRow>(), metas, "B",
                InventoryModel.Filter.ALL, "");
        assertEquals(1, m.products.size());
        assertEquals("Kira", m.products.get(0).branchName);
        assertEquals(200L, (long) m.stockValue);
        assertEquals("2026-12-05", m.asOf);
        assertFalse(m.showBranchNames);
    }

    @Test
    public void allBranchesSumsStockValueUsesOldestDateAndShowsBranchNames() {
        List<InvMeta> metas = Arrays.asList(meta("A", "2026-12-06", 60, 100L), meta("B", "2026-12-05", 90, 200L));
        InventoryModel m = all(Arrays.asList(item("A", "1", "Soda", "20", "5"), item("B", "1", "Soda", "3", "5")),
                new ArrayList<DeadRow>(), metas);
        assertEquals(300L, (long) m.stockValue);
        assertEquals("2026-12-05", m.asOf);
        assertEquals(90, m.thresholdDays);
        assertTrue(m.showBranchNames);
        assertEquals(2, m.products.size());
    }

    @Test
    public void unknownBranchSelectionFallsBackToAll() {
        InventoryModel m = InventoryBuilder.build(true, TWO, Collections.singletonList(item("A", "1", "Soda", "1", "1")),
                new ArrayList<DeadRow>(), Collections.singletonList(meta("A", "2026-12-06", 90, 1L)), "GONE",
                InventoryModel.Filter.ALL, "");
        assertNull(m.selectedBranchId);
    }

    @Test
    public void rowsOfBranchesTheUserCannotSeeAreIgnored() {
        InventoryModel m = all(Arrays.asList(item("A", "1", "Soda", "20", "5"), item("OTHER", "1", "Secret", "1", "5")),
                new ArrayList<DeadRow>(), Collections.singletonList(meta("A", "2026-12-06", 90, 1L)));
        assertEquals(1, m.productCount);
        assertEquals("Soda", m.products.get(0).row.name);
    }

    @Test
    public void deadStockListsBiggestValueFirstWithShareOfStock() {
        List<DeadRow> dead = Arrays.asList(
                new DeadRow("A", "1", "Old tin", null, 2500L, true),
                new DeadRow("A", "2", "Stale rice", 200L, 7500L, false));
        InventoryModel m = InventoryBuilder.build(true, TWO, new ArrayList<InvRow>(), dead,
                Collections.singletonList(meta("A", "2026-12-06", 120, 100000L)), null, InventoryModel.Filter.DEAD, "");
        assertEquals(2, m.deadCount);
        assertEquals(10000L, (long) m.deadValue);
        assertEquals(new BigDecimal("10.0"), m.deadSharePct);
        assertEquals(120, m.thresholdDays);
        assertEquals("Stale rice", m.dead.get(0).row.name);
        assertEquals("Old tin", m.dead.get(1).row.name);
        assertTrue(m.products.isEmpty());
    }

    @Test
    public void deadShareIsNullWhenStockValueUnknownOrZero() {
        List<DeadRow> dead = Collections.singletonList(new DeadRow("A", "1", "Old tin", 100L, 2500L, false));
        assertNull(InventoryBuilder.build(true, TWO, new ArrayList<InvRow>(), dead,
                Collections.singletonList(meta("A", "2026-12-06", 90, null)), null, InventoryModel.Filter.ALL, "").deadSharePct);
        assertNull(InventoryBuilder.build(true, TWO, new ArrayList<InvRow>(), dead,
                Collections.singletonList(meta("A", "2026-12-06", 90, 0L)), null, InventoryModel.Filter.ALL, "").deadSharePct);
    }

    @Test
    public void thresholdDefaultsToNinetyWhenUnknown() {
        InventoryModel m = all(Collections.singletonList(item("A", "1", "Soda", "1", "1")), new ArrayList<DeadRow>(),
                Collections.singletonList(meta("A", "2026-12-06", 0, 1L)));
        assertEquals(90, m.thresholdDays);
    }

    @Test
    public void noInventoryPermissionShowsNothing() {
        InventoryModel m = InventoryBuilder.build(false, TWO, Collections.singletonList(item("A", "1", "Soda", "1", "1")),
                new ArrayList<DeadRow>(), Collections.singletonList(meta("A", "2026-12-06", 90, 1L)), null,
                InventoryModel.Filter.ALL, "");
        assertTrue(m.noAccess);
        assertTrue(m.products.isEmpty());
    }

    @Test
    public void nothingSyncedYetIsEmptyNotZero() {
        InventoryModel m = all(new ArrayList<InvRow>(), new ArrayList<DeadRow>(), new ArrayList<InvMeta>());
        assertTrue(m.empty);
        assertFalse(m.noAccess);
    }

    @Test
    public void aBranchWithAnEmptyProductListIsNotTheSameAsNothingSynced() {
        InventoryModel m = all(new ArrayList<InvRow>(), new ArrayList<DeadRow>(),
                Collections.singletonList(meta("A", "2026-12-06", 90, 0L)));
        assertFalse(m.empty);
        assertEquals(0, m.productCount);
    }
}
