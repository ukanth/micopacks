package dev.ukanth.iconmgr.dao;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {History.class, ApplyEvent.class, PackSnapshot.class, PackUpdate.class}, version = 3, exportSchema = true)
public abstract class HistoryDatabase extends RoomDatabase {
    private static volatile HistoryDatabase instance;

    public abstract HistoryDao historyDao();

    /** v2 adds the apply log (History rows are untouched) */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `ApplyEvent` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `packPkg` TEXT, `packName` TEXT, `launcherPkg` TEXT, `time` INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_ApplyEvent_time` ON `ApplyEvent` (`time`)");
        }
    };

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS PackSnapshot (packPkg TEXT NOT NULL PRIMARY KEY, "
                    + "versionCode INTEGER NOT NULL, appsHash INTEGER NOT NULL, total INTEGER NOT NULL, coverage TEXT)");
            db.execSQL("CREATE TABLE IF NOT EXISTS PackUpdate (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "packPkg TEXT, packName TEXT, time INTEGER NOT NULL, iconDelta INTEGER NOT NULL, "
                    + "compared INTEGER NOT NULL, before INTEGER NOT NULL, after INTEGER NOT NULL, "
                    + "personalCount INTEGER NOT NULL, gained TEXT, lost TEXT)");
        }
    };

    public static HistoryDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (HistoryDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(), HistoryDatabase.class, "history-db")
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                            .fallbackToDestructiveMigrationOnDowngrade()
                            .build();
                }
            }
        }
        return instance;
    }
}
