package com.ebos.dashboard.dashboard;

import java.util.List;

/** Everything the dashboard screen shows, already decided. The screen only draws it. */
public final class DashboardModel {

    public static final class Tile {
        /** Dashboard item key, same strings as the server (SALES_BILLED, CASH_BALANCE ...). */
        public final String key;
        /** Minor units; null = no figure for this date. */
        public final Long minor;

        public Tile(String key, Long minor) {
            this.key = key;
            this.minor = minor;
        }
    }

    public static final class Bar {
        public final String date;
        public final String label;
        public final Long minor;
        public final boolean selected;

        public Bar(String date, String label, Long minor, boolean selected) {
            this.date = date;
            this.label = label;
            this.minor = minor;
            this.selected = selected;
        }
    }

    /** The user may not use the dashboard at all. */
    public final boolean noAccess;
    /** Allowed, but nothing has been synced yet. */
    public final boolean empty;
    public final List<BranchInfo> branches;
    /** Null = all branches. */
    public final String selectedBranchId;
    public final String date;
    public final String prevDate;
    public final String nextDate;
    public final int branchesReported;
    public final int branchesTotal;
    public final List<Tile> tiles;
    public final List<Bar> bars;

    public DashboardModel(boolean noAccess, boolean empty, List<BranchInfo> branches, String selectedBranchId,
                          String date, String prevDate, String nextDate, int branchesReported, int branchesTotal,
                          List<Tile> tiles, List<Bar> bars) {
        this.noAccess = noAccess;
        this.empty = empty;
        this.branches = branches;
        this.selectedBranchId = selectedBranchId;
        this.date = date;
        this.prevDate = prevDate;
        this.nextDate = nextDate;
        this.branchesReported = branchesReported;
        this.branchesTotal = branchesTotal;
        this.tiles = tiles;
        this.bars = bars;
    }
}
