package com.ytmrs.android.model

data class Thumb(
    val url: String,
    val width: Int,
    val height: Int,
) {
    companion object {
        fun pick(thumbs: List<Thumb>, minPx: Int): String? {
            return thumbs
                .filter { it.width >= minPx }
                .minByOrNull { it.width }
                ?.url
                ?: thumbs.maxByOrNull { it.width }?.url
        }

        fun sized(url: String, px: Int): String {
            if (url.contains("googleusercontent.com") || url.contains("ggpht.com")) {
                val idx = url.lastIndexOf('=')
                if (idx != -1) {
                    return "${url.substring(0, idx)}=s$px-l90-rj"
                }
            }
            return url
        }

        fun isLetterboxed4x3(thumbs: List<Thumb>, url: String?): Boolean {
            if (url == null) return false
            if (url.contains("ytimg.com") && (url.contains("hqdefault") || url.contains("sddefault") || url.contains("0.jpg"))) {
                return true
            }
            val best = thumbs.maxByOrNull { it.width } ?: return false
            if (best.width <= 0 || best.height <= 0) return false
            val ratio = best.width.toFloat() / best.height.toFloat()
            return url.contains("ytimg.com") && ratio in 1.25f..1.42f
        }
    }
}

data class Link(
    val name: String,
    val id: String?,
)

data class Track(
    val id: String,
    val title: String,
    val artists: List<Link>,
    val album: Link? = null,
    val durationSec: Int? = null,
    val thumbs: List<Thumb> = emptyList(),
    val musicVideo: Boolean = false,
    val video: Boolean = false,
    val explicit: Boolean = false,
    val isEpisode: Boolean = false,
) {
    fun artistLine(): String = artists.joinToString(", ") { it.name }
}

sealed interface Target {
    data class Song(val track: Track) : Target
    data class Album(val id: String) : Target
    data class Playlist(val id: String) : Target
    data class Artist(val id: String) : Target
}

data class Card(
    val title: String,
    val subtitle: String,
    val thumbs: List<Thumb>,
    val target: Target,
    val round: Boolean,
)

data class Chip(
    val title: String,
    val params: String?,
    val selected: Boolean,
)

sealed interface ShelfKind {
    data class Cards(val items: List<Card>) : ShelfKind
    data class Songs(val tracks: List<Track>, val rows: Int) : ShelfKind
}

data class Shelf(
    val title: String,
    val strapline: String?,
    val strapThumb: String?,
    val kind: ShelfKind,
)

data class HomePage(
    val chips: List<Chip>,
    val shelves: List<Shelf>,
    val continuation: String?,
)

enum class NavTab {
    HOME,
    EXPLORE,
    RADIO,
    LIBRARY,
    JAM,
    SETTINGS,
}

enum class SearchFilter(val label: String, val params: String) {
    ALL("Todo", ""),
    SONGS("Canciones", "EgWKAQIIAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D"),
    ALBUMS("Álbumes", "EgWKAQIYAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D"),
    ARTISTS("Artistas", "EgWKAQIgAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D"),
    PLAYLISTS("Listas de reproducción", "EgeKAQQoADgBahIQAxAEEAkQDhAKEAUQERAQEBU%3D"),
    COMMUNITY("Listas de la comunidad", "EgeKAQQoAEABahIQAxAEEAkQDhAKEAUQERAQEBU%3D"),
    VIDEOS("Vídeos", "EgWKAQIQAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D"),
    PODCASTS("Pódcasts", "EgWKAQJQAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D"),
}

data class CollectionPage(
    val id: String,
    val isAlbum: Boolean,
    val saveId: String?,
    val owned: Boolean = false,
    val title: String,
    val subtitle: String,
    val artists: List<Link>,
    val description: String?,
    val thumbs: List<Thumb>,
    val tracks: List<Track>,
    val setIds: List<String?> = emptyList(),
    val continuation: String?,
)

data class ArtistPage(
    val id: String,
    val name: String,
    val banner: List<Thumb>,
    val subscribers: String?,
    val description: String?,
    val topSongs: List<Track>,
    val albums: List<Card>,
    val playlists: List<Card>,
    val similar: List<Card>,
)

data class LyricPart(
    val startMs: Long,
    val durMs: Long,
    val text: String,
)

data class LyricLine(
    val startMs: Long,
    val durMs: Long,
    val text: String,
    val instrumental: Boolean = false,
    val parts: List<LyricPart> = emptyList(),
    val translation: String? = null,
)

data class LyricsSource(
    val providerName: String,
    val synced: Boolean,
    val lines: List<LyricLine>,
    val language: String? = null,
)

data class LyricsResult(
    val videoId: String,
    val sources: List<LyricsSource>,
)

sealed interface DetailRoute {
    data class Album(val id: String) : DetailRoute
    data class Playlist(val id: String) : DetailRoute
    data class Artist(val id: String) : DetailRoute
    data class Mood(val params: String) : DetailRoute
}

data class Mood(
    val title: String,
    val params: String,
    val colorArgb: Long,
)

data class MoodGroup(
    val title: String,
    val moods: List<Mood>,
)

data class MoodPage(
    val params: String,
    val title: String,
    val shelves: List<Shelf>,
)

data class Charts(
    val top: List<Track>,
    val playlists: List<Card>,
    val artistIds: List<String>,
)

data class ExplorePage(
    val newAlbums: List<Card>,
    val topSongs: List<Track>,
    val charts: List<Card>,
    val moods: List<MoodGroup>,
    val podcasts: List<Card> = emptyList(),
)

enum class SongRating {
    LIKE,
    DISLIKE,
    INDIFFERENT,
}

enum class LibraryTab(val label: String) {
    PLAYLISTS("Listas de reproducción"),
    LIKED("Canciones que te gustan"),
    ALBUMS("Álbumes"),
    ARTISTS("Artistas"),
    PODCASTS("Pódcasts"),
    HISTORY("Historial"),
    DOWNLOADS("Descargas"),
}


