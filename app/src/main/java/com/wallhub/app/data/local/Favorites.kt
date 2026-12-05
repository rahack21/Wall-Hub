package com.wallhub.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.wallhub.app.data.model.Wallpaper
import kotlinx.coroutines.flow.Flow

/** Full copy of the wallpaper so favorites still open when offline or removed from the feed. */
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val imageUrl: String,
    val thumbUrl: String,
    val width: Int,
    val height: Int,
    val tags: String,
    val author: String,
    val addedAt: Long,
)

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE id = :id)")
    suspend fun exists(id: String): Boolean
}

@Database(entities = [FavoriteEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
}

private const val TAG_SEPARATOR = "\u001F"

fun Wallpaper.toEntity() = FavoriteEntity(
    id = id, title = title, category = category, imageUrl = imageUrl, thumbUrl = thumbUrl,
    width = width, height = height, tags = tags.joinToString(TAG_SEPARATOR), author = author,
    addedAt = System.currentTimeMillis(),
)

fun FavoriteEntity.toModel() = Wallpaper(
    id = id, title = title, category = category, imageUrl = imageUrl, thumbUrl = thumbUrl,
    width = width, height = height,
    tags = if (tags.isEmpty()) emptyList() else tags.split(TAG_SEPARATOR),
    author = author, createdAt = addedAt,
)
