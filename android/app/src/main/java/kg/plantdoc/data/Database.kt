package kg.plantdoc.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** One diagnosis made on this phone (FR5). The photo itself is never stored. */
@Entity(tableName = "diagnoses")
data class Diagnosis(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,          // milliseconds since 1970, UTC
    val crop: String,             // "potato"
    val diseaseClass: String,     // "early_blight" | "late_blight" | "healthy"
    val confidence: Float,
    val region: String,           // region key, see Settings.REGIONS
    val shareReport: Boolean,     // user agreed to send an anonymous report (FR6)
    val reportSent: Boolean = false,
)

@Dao
interface DiagnosisDao {
    @Insert
    suspend fun insert(d: Diagnosis): Long

    @Query("SELECT * FROM diagnoses ORDER BY createdAt DESC")
    fun all(): Flow<List<Diagnosis>>

    @Query("SELECT * FROM diagnoses WHERE shareReport = 1 AND reportSent = 0 ORDER BY createdAt LIMIT 50")
    suspend fun unsent(): List<Diagnosis>

    @Query("UPDATE diagnoses SET reportSent = 1 WHERE id = :id")
    suspend fun markSent(id: Long)
}

@Database(entities = [Diagnosis::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun diagnoses(): DiagnosisDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "plantdoc.db")
                .build().also { instance = it }
        }
    }
}
