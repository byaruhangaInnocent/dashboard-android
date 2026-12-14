package com.ebos.dashboard.data.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.SessionEntity;

@Dao
public interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(SessionEntity session);

    @Query("SELECT * FROM session WHERE id = 1")
    SessionEntity get();

    @Query("SELECT * FROM session WHERE id = 1")
    LiveData<SessionEntity> observe();

    @Query("UPDATE session SET lastServerContactMs = :ms WHERE id = 1")
    void touchServerContact(long ms);

    @Query("UPDATE session SET selectedBranchId = :branchId WHERE id = 1")
    void selectBranch(String branchId);

    @Query("DELETE FROM session")
    void clear();
}
