package com.wallhub.app.data.model

data class Wallpaper(
    val id: String,
    val title: String,
    val category: String,
    val imageUrl: String,
    val thumbUrl: String,
    val width: Int,
    val height: Int,
    val tags: List<String> = emptyList(),
    val author: String = "",
    val featuredDate: String? = null,
    val createdAt: Long = 0L,
) {
    val orientation: Orientation
        get() = if (height >= width) Orientation.PORTRAIT else Orientation.LANDSCAPE

    val longSide: Int get() = maxOf(width, height)

    val qualityLabel: String
        get() = when {
            longSide >= 3840 -> "4K"
            longSide >= 2560 -> "2K"
            longSide >= 1920 -> "FHD"
            else -> "HD"
        }

    /** width / height, with a phone-shaped fallback when dimensions are missing. */
    val aspectRatio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height else 9f / 16f
}

enum class Orientation(val label: String) {
    ANY("Any"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
}

/** "At least this resolution" filter, compared against the image's long side. */
enum class ResolutionFilter(val label: String, val minLongSide: Int) {
    ANY("Any", 0),
    HD("HD+", 1280),
    FHD("Full HD+", 1920),
    QHD("2K+", 2560),
    UHD("4K", 3840),
}
