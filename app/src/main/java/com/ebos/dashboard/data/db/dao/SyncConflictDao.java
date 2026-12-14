package com.ebos.dashboard.data.db.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.SyncConflictEntity;

import java.util.List;

@Dao
public interface SyncConflictDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(SyncConflictEntity conflict);

    @Query("SELECT * FROM sync_conflict WHERE tenantId = :tenantId AND resolution = 'UNRESOLVED' ORDER BY id")
    List<SyncConflictEntity> unresolved(String tenantId);

    @Query("UPDATE sync_conflict SET resolution = :resolution, resolvedAtMs = :now WHERE operationId = :operationId")
    void resolve(String operationId, String resolution, long now);
}
