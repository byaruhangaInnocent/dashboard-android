package com.ebos.dashboard.data.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.SyncErrorEntity;

import java.util.List;

@Dao
public interface SyncErrorDao {
    @Insert
    void insert(SyncErrorEntity error);

    @Query("SELECT * FROM sync_error WHERE tenantId = :tenantId ORDER BY id DESC LIMIT :limit")
    LiveData<List<SyncErrorEntity>> observeRecent(String tenantId, int limit);

    @Query("SELECT * FROM sync_error WHERE tenantId = :tenantId ORDER BY id DESC LIMIT :limit")
    List<SyncErrorEntity> recent(String tenantId, int limit);

    /** Keep the log bounded. */
    @Query("DELETE FROM sync_error WHERE tenantId = :tenantId AND id NOT IN "
            + "(SELECT id FROM sync_error WHERE tenantId = :tenantId ORDER BY id DESC LIMIT :keep)")
    void trim(String tenantId, int keep);
}
