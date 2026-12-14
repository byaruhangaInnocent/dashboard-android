package com.ebos.dashboard.sync;

/** Time source, replaceable in tests. */
public interface Clock {
    long nowMs();

    Clock SYSTEM = System::currentTimeMillis;
}
