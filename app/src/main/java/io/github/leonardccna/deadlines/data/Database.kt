package io.github.leonardccna.deadlines.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import io.github.leonardccna.deadlines.model.CourseUnit
import io.github.leonardccna.deadlines.model.Deadline
import io.github.leonardccna.deadlines.model.Kind
import kotlinx.coroutines.flow.Flow
import java.time.Instant

class Converters {
    @TypeConverter fun fromInstant(value: Instant): Long = value.toEpochMilli()
    @TypeConverter fun toInstant(value: Long): Instant = Instant.ofEpochMilli(value)
    @TypeConverter fun fromKind(value: Kind): String = value.name
    @TypeConverter fun toKind(value: String): Kind = Kind.valueOf(value)
}

@Dao
interface DeadlineDao {
    @Query("SELECT * FROM deadlines ORDER BY due")
    fun observeAll(): Flow<List<Deadline>>

    @Query("SELECT * FROM deadlines WHERE id = :id")
    suspend fun get(id: Long): Deadline?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(deadline: Deadline): Long

    @Update
    suspend fun update(deadline: Deadline)

    @Delete
    suspend fun delete(deadline: Deadline)
}

@Dao
interface UnitDao {
    @Query("SELECT * FROM units ORDER BY code")
    fun observeAll(): Flow<List<CourseUnit>>

    @Query("SELECT * FROM units WHERE code = :code COLLATE NOCASE")
    suspend fun byCode(code: String): CourseUnit?

    @Query("SELECT COUNT(*) FROM units")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(unit: CourseUnit): Long
}

@Database(entities = [Deadline::class, CourseUnit::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun deadlines(): DeadlineDao
    abstract fun units(): UnitDao

    companion object {
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "deadlines.db").build()

        fun inMemory(context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }
}
