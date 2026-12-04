package ro.example.lifecyclejava;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface AriciDao {
    @Insert
    long insert(AriciIIC arici);

    @Query("SELECT * FROM arici ORDER BY id DESC")
    List<AriciIIC> selectAll();

    @Query("SELECT * FROM arici WHERE id = :id LIMIT 1")
    AriciIIC selectById(int id);

    @Update
    int update(AriciIIC arici);

    @Delete
    int delete(AriciIIC arici);
}