package com.ebos.dashboard.sync;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ConflictPolicyTest {

    @Test
    public void defaultIsManualReview() {
        assertEquals(ConflictStrategy.MANUAL_REVIEW, ConflictPolicy.defaults().strategyFor("anything"));
    }

    @Test
    public void nonFinancialRecordsMayBeServerWins() {
        ConflictPolicy p = ConflictPolicy.defaults().register("product_description", ConflictStrategy.SERVER_WINS);
        assertEquals(ConflictStrategy.SERVER_WINS, p.strategyFor("product_description"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void financialRecordsCannotBeServerWins() {
        ConflictPolicy.defaults().register("stock_adjustment", ConflictStrategy.SERVER_WINS);
    }
}
