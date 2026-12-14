package com.ebos.dashboard.inventory;

import com.ebos.dashboard.dashboard.BranchInfo;

import java.math.BigDecimal;
import java.util.List;

/** Everything the inventory screen shows, already decided. The screen only draws it. */
public final class InventoryModel {

    public enum Filter { ALL, LOW, OUT, DEAD }

    public enum Status { OK, LOW, OUT }

    public static final class ProductLine {
        public final InvRow row;
        public final String branchName;
        public final Status status;

        public ProductLine(InvRow row, String branchName, Status status) {
            this.row = row;
            this.branchName = branchName;
            this.status = status;
        }
    }

    public static final class DeadLine {
        public final DeadRow row;
        public final String branchName;

        public DeadLine(DeadRow row, String branchName) {
            this.row = row;
            this.branchName = branchName;
        }
    }

    public final boolean noAccess;
    /** Allowed, but nothing has been synced yet. */
    public final boolean empty;
    public final List<BranchInfo> branches;
    /** Null = all branches. */
    public final String selectedBranchId;
    /** Oldest "as of" date among the branches shown: the figures are no fresher than that. */
    public final String asOf;
    /** The server's headline stock value (sum over the branches shown); null if none was sent. */
    public final Long stockValue;
    public final int productCount;
    public final int inStock;
    public final int low;
    public final int out;
    public final int deadCount;
    public final Long deadValue;
    /** Dead stock as a percentage of stock value, one decimal; null when stock value is unknown or zero. */
    public final BigDecimal deadSharePct;
    public final int thresholdDays;
    public final boolean showBranchNames;
    public final Filter filter;
    public final String query;
    public final List<ProductLine> products;
    public final List<DeadLine> dead;

    public InventoryModel(boolean noAccess, boolean empty, List<BranchInfo> branches, String selectedBranchId,
                          String asOf, Long stockValue, int productCount, int inStock, int low, int out,
                          int deadCount, Long deadValue, BigDecimal deadSharePct, int thresholdDays,
                          boolean showBranchNames, Filter filter, String query,
                          List<ProductLine> products, List<DeadLine> dead) {
        this.noAccess = noAccess;
        this.empty = empty;
        this.branches = branches;
        this.selectedBranchId = selectedBranchId;
        this.asOf = asOf;
        this.stockValue = stockValue;
        this.productCount = productCount;
        this.inStock = inStock;
        this.low = low;
        this.out = out;
        this.deadCount = deadCount;
        this.deadValue = deadValue;
        this.deadSharePct = deadSharePct;
        this.thresholdDays = thresholdDays;
        this.showBranchNames = showBranchNames;
        this.filter = filter;
        this.query = query;
        this.products = products;
        this.dead = dead;
    }
}
