package dev.ukanth.iconmgr.dao;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@androidx.annotation.Keep
@Entity
public class PackUpdate {
    @PrimaryKey(autoGenerate = true) public long id;
    public String packPkg;
    public String packName;
    public long time;
    public int iconDelta;
    public int compared;
    public int before;
    public int after;
    public int personalCount;
    public String gained;
    public String lost;

    public int gainedCount() {
        return gained.isEmpty() ? 0 : gained.split("\n").length;
    }

    public int lostCount() {
        return lost.isEmpty() ? 0 : lost.split("\n").length;
    }
}
