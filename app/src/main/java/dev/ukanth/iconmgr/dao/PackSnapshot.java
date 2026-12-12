package dev.ukanth.iconmgr.dao;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Only installed launcher components, never the entire pack catalogue. */
@Entity
public class PackSnapshot {
    @PrimaryKey @NonNull public String packPkg = "";
    public long versionCode;
    public int appsHash;
    public int total;
    public String coverage;
}
