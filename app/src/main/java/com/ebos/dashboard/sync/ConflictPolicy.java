package com.ebos.dashboard.sync;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Decides what a CONFLICT verdict means for each kind of record.
 * Default is MANUAL_REVIEW. Financial and stock records can never be set to SERVER_WINS,
 * and no strategy here is "last write wins".
 */
public final class ConflictPolicy {

    /** Entities whose conflicts must always be reviewed by a person. */
    public static final Set<String> PROTECTED = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "sale", "transaction", "expense", "payment", "stock_adjustment", "stock_transfer",
            "customer_debt", "supplier_debt", "loan")));

    private final Map<String, ConflictStrategy> overrides = new HashMap<>();

    public ConflictPolicy register(String entity, ConflictStrategy strategy) {
        if (strategy == ConflictStrategy.SERVER_WINS && PROTECTED.contains(entity)) {
            throw new IllegalArgumentException("Conflicts on '" + entity + "' must be reviewed manually");
        }
        overrides.put(entity, strategy);
        return this;
    }

    public ConflictStrategy strategyFor(String entity) {
        ConflictStrategy s = overrides.get(entity);
        return s == null ? ConflictStrategy.MANUAL_REVIEW : s;
    }

    public static ConflictPolicy defaults() {
        return new ConflictPolicy();
    }
}
