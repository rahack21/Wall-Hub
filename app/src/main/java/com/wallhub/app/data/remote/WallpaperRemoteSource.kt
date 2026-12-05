package com.wallhub.app.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.wallhub.app.data.model.Wallpaper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/**
 * Firestore collection `wallpapers`. Each document:
 * title, category, imageUrl, thumbUrl, width, height, tags[], author, featuredDate ("yyyy-MM-dd"), createdAt
 */
class WallpaperRemoteSource(private val db: FirebaseFirestore) {

    private val collection get() = db.collection("wallpapers")

    /** Live feed: emits again whenever a wallpaper is added, edited or removed in Firestore. */
    fun observeAll(): Flow<List<Wallpaper>> = callbackFlow {
        val registration = collection
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toWallpaperOrNull() })
            }
        awaitClose { registration.remove() }
    }

    /**
     * Today's featured wallpaper: a document whose `featuredDate` equals today wins,
     * otherwise a stable pick (same all day) from the latest uploads.
     */
    suspend fun featuredFor(date: LocalDate): Wallpaper? {
        val pinned = runCatching {
            collection.whereEqualTo("featuredDate", date.toString()).limit(1).get().await()
        }.getOrNull()?.documents?.firstNotNullOfOrNull { it.toWallpaperOrNull() }
        if (pinned != null) return pinned

        val recent = runCatching {
            collection.orderBy("createdAt", Query.Direction.DESCENDING).limit(100).get().await()
        }.getOrNull()?.documents?.mapNotNull { it.toWallpaperOrNull() }.orEmpty()
        if (recent.isEmpty()) return null

        val stable = recent.sortedBy { it.id }
        return stable[(date.toEpochDay() % stable.size).toInt()]
    }
}

private fun DocumentSnapshot.toWallpaperOrNull(): Wallpaper? = runCatching {
    val imageUrl = getString("imageUrl") ?: return null
    Wallpaper(
        id = id,
        title = getString("title").orEmpty(),
        category = getString("category") ?: "Other",
        imageUrl = imageUrl,
        thumbUrl = getString("thumbUrl") ?: imageUrl,
        width = getLong("width")?.toInt() ?: 0,
        height = getLong("height")?.toInt() ?: 0,
        tags = (get("tags") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        author = getString("author").orEmpty(),
        featuredDate = getString("featuredDate"),
        createdAt = when (val v = get("createdAt")) {
            is Timestamp -> v.toDate().time
            is Number -> v.toLong()
            else -> 0L
        },
    )
}.getOrNull()
