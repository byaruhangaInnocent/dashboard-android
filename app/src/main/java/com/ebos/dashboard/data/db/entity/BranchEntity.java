package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A branch the signed-in user may access, exactly as the server listed it. */
@Entity(tableName = "branch", indices = {@Index("tenantId")})
public class BranchEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    @NonNull public String tenantId = "";
    @NonNull public String name = "";
}
