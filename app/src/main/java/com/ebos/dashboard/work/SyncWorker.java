package com.ebos.dashboard.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.ebos.dashboard.EbosApp;
import com.ebos.dashboard.sync.SyncOutcome;

/** Background entry point. All logic lives in SyncRunner/SyncEngine. */
public class SyncWorker extends Worker {

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        SyncOutcome outcome = ((EbosApp) getApplicationContext()).container().syncRunner().syncNow();
        switch (outcome) {
            case SUCCESS:
            case ALREADY_RUNNING:
            case FORBIDDEN:
                return Result.success();
            case OFFLINE:
            case RETRY_LATER:
                return Result.retry();
            default:
                // AUTH_REQUIRED / ACCOUNT_DISABLED were handled by the runner; FAILED needs a fix, not a retry.
                return Result.failure();
        }
    }
}
