package ro.example.lifecyclejava;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {AriciIIC.class}, version = 1, exportSchema = false)
public abstract class AriciDatabase extends RoomDatabase {
    private static volatile AriciDatabase instance;

    public abstract AriciDao ariciDao();

    public static AriciDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AriciDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AriciDatabase.class,
                            "arici_database"
                    ).build();
                }
            }
        }
        return instance;
    }
}