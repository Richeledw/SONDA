package com.ytmrs.android.network

import com.ytmrs.android.model.ArtistPage
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Charts
import com.ytmrs.android.model.Chip
import com.ytmrs.android.model.CollectionPage
import com.ytmrs.android.model.HomePage
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.Mood
import com.ytmrs.android.model.MoodGroup
import com.ytmrs.android.model.MoodPage
import com.ytmrs.android.model.Shelf
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.SongRating
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import org.json.JSONArray
import org.json.JSONObject

/**
 * Parser fiel a `src/ytm.rs` (`parse_home`, `home_more`, `shelves`, `two_row`, `list_item`).
 */
object YtmParser {

    fun parseHome(root: JSONObject): HomePage {
        val sec = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?: return HomePage(emptyList(), emptyList(), null)

        val chipArray = sec.optJSONObject("header")
            ?.optJSONObject("chipCloudRenderer")
            ?.optJSONArray("chips")

        val chips = buildList {
            if (chipArray != null) {
                for (i in 0 until chipArray.length()) {
                    val c = chipArray.optJSONObject(i)?.optJSONObject("chipCloudChipRenderer") ?: continue
                    if (isPodcastsChip(c)) continue
                    val title = text(c.optJSONObject("text")) ?: continue
                    val selected = c.optBoolean("isSelected", false)
                    val ep = if (selected) c.optJSONObject("onDeselectedCommand") else c.optJSONObject("navigationEndpoint")
                    val params = ep?.optJSONObject("browseEndpoint")?.optString("params")?.takeIf { it.isNotEmpty() }
                    add(Chip(title = title, params = params, selected = selected))
                }
            }
        }

        return HomePage(
            chips = chips,
            shelves = parseShelves(sec.optJSONArray("contents")),
            continuation = parseContinuation(sec),
        )
    }

    fun parseHomeMore(root: JSONObject): HomePage {
        val sec = root.optJSONObject("continuationContents")
            ?.optJSONObject("sectionListContinuation")
            ?: return HomePage(emptyList(), emptyList(), null)

        return HomePage(
            chips = emptyList(),
            shelves = parseShelves(sec.optJSONArray("contents")),
            continuation = parseContinuation(sec),
        )
    }

    fun parseSearchTracks(root: JSONObject): List<Track> {
        return searchRows(root).mapNotNull { row ->
            row.optJSONObject("musicResponsiveListItemRenderer")?.let(::listItem)
        }
    }

    fun parseSearchCards(root: JSONObject): List<Card> {
        return searchRows(root).mapNotNull { row ->
            row.optJSONObject("musicResponsiveListItemRenderer")?.let(::listCard)
        }
    }

    fun parseSearchEpisodes(root: JSONObject): List<Track> {
        return searchRows(root).mapNotNull { row ->
            row.optJSONObject("musicResponsiveListItemRenderer")?.let(::episodeRow)
        }
    }

    fun parseExplorePodcasts(root: JSONObject): List<Card> {
        val contents = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return emptyList()
        val cards = mutableListOf<Card>()
        for (shelf in parseShelves(contents)) {
            when (val k = shelf.kind) {
                is ShelfKind.Cards -> cards.addAll(k.items)
                is ShelfKind.Songs -> Unit
            }
        }
        return cards
    }

    fun parseSuggestions(root: JSONObject): List<String> {
        val contents = root.optJSONArray("contents") ?: return emptyList()
        val sec = contents.optJSONObject(0)
            ?.optJSONObject("searchSuggestionsSectionRenderer")
            ?.optJSONArray("contents") ?: return emptyList()
        return buildList {
            for (i in 0 until sec.length()) {
                val renderer = sec.optJSONObject(i)?.optJSONObject("searchSuggestionRenderer") ?: continue
                val t = text(renderer.optJSONObject("suggestion"))
                    ?: renderer.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("searchEndpoint")
                        ?.optString("query")
                        ?.takeIf { it.isNotEmpty() }
                if (t != null) add(t)
            }
        }
    }

    private fun searchRows(v: JSONObject): List<JSONObject> {
        val sections = v.optJSONObject("contents")
            ?.optJSONObject("tabbedSearchResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return emptyList()
        return buildList {
            for (i in 0 until sections.length()) {
                val contents = sections.optJSONObject(i)
                    ?.optJSONObject("musicShelfRenderer")
                    ?.optJSONArray("contents") ?: continue
                for (j in 0 until contents.length()) {
                    contents.optJSONObject(j)?.let(::add)
                }
            }
        }
    }

    private fun isPodcastsChip(c: JSONObject): Boolean {
        val title = text(c.optJSONObject("text"))
        val params = c.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("params")
            .orEmpty()
        if (title == "Podcasts" || title == "Pódcasts") return true
        if (params.startsWith("ggNC")) {
            val rest = params.removePrefix("ggNC")
            for (i in 0 until rest.length step 8) {
                if (i + 8 <= rest.length && rest.substring(i, i + 8) == "SgQIDBAD") {
                    return true
                }
            }
        }
        return false
    }

    private fun parseContinuation(sec: JSONObject): String? {
        return sec.optJSONArray("continuations")
            ?.optJSONObject(0)
            ?.optJSONObject("nextContinuationData")
            ?.optString("continuation")
            ?.takeIf { it.isNotEmpty() }
    }

    private fun parseShelves(contents: JSONArray?): List<Shelf> {
        if (contents == null) return emptyList()
        return buildList {
            for (i in 0 until contents.length()) {
                val obj = contents.optJSONObject(i) ?: continue
                parseShelf(obj)?.let(::add)
            }
        }
    }

    private fun parseShelf(s: JSONObject): Shelf? {
        val r = s.optJSONObject("musicCarouselShelfRenderer") ?: return null
        val h = r.optJSONObject("header")?.optJSONObject("musicCarouselShelfBasicHeaderRenderer") ?: return null
        val title = text(h.optJSONObject("title")) ?: return null
        val strapline = text(h.optJSONObject("strapline"))
        val strapThumb = thumbs(
            h.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
        ).firstOrNull()?.url

        val rawItems = r.optJSONArray("contents") ?: return null
        val items = buildList {
            for (i in 0 until rawItems.length()) {
                val item = rawItems.optJSONObject(i) ?: continue
                if (!isVideo(item)) add(item)
            }
        }

        val hasListItems = items.any { it.has("musicResponsiveListItemRenderer") }
        val kind: ShelfKind = if (hasListItems) {
            val tracks = items.mapNotNull { it.optJSONObject("musicResponsiveListItemRenderer")?.let(::listItem) }
            val rows = r.optString("numItemsPerColumn").toIntOrNull() ?: 4
            if (tracks.isEmpty()) return null
            ShelfKind.Songs(tracks, rows)
        } else {
            val cards = items.mapNotNull { it.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRow) }
            if (cards.isEmpty()) return null
            ShelfKind.Cards(cards)
        }

        return Shelf(title = title, strapline = strapline, strapThumb = strapThumb, kind = kind)
    }

    private fun twoRow(r: JSONObject): Card? {
        val title = text(r.optJSONObject("title")) ?: return null
        val subtitle = text(r.optJSONObject("subtitle")).orEmpty()
        val thumbList = thumbs(r.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer"))
        val nav = r.optJSONObject("navigationEndpoint") ?: return null

        val videoId = nav.optJSONObject("watchEndpoint")?.optString("videoId")?.takeIf { it.isNotEmpty() }
        val playlistId = nav.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId")?.takeIf { it.isNotEmpty() }

        val target: Target = when {
            videoId != null -> Target.Song(
                Track(
                    id = videoId,
                    title = title,
                    artists = artistLinks(r.optJSONObject("subtitle")),
                    thumbs = thumbList,
                    musicVideo = musicVideo(listOf(nav)),
                    video = hasVideo(listOf(nav)),
                    explicit = hasExplicit(r.optJSONArray("subtitleBadges")),
                )
            )
            playlistId != null -> Target.Playlist(playlistId)
            else -> target(nav) ?: return null
        }

        return Card(
            title = title,
            subtitle = subtitle,
            thumbs = thumbList,
            target = target,
            round = target is Target.Artist,
        )
    }

    private fun listItem(r: JSONObject): Track? {
        val cols = r.optJSONArray("flexColumns") ?: return null
        val col0 = cols.optJSONObject(0)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")
            ?: return null
        val title = text(col0) ?: return null
        val id = r.optJSONObject("playlistItemData")?.optString("videoId")?.takeIf { it.isNotEmpty() }
            ?: run {
                val runs = col0.optJSONArray("runs")
                var found: String? = null
                if (runs != null) {
                    for (i in 0 until runs.length()) {
                        val vid = runs.optJSONObject(i)?.optJSONObject("navigationEndpoint")
                            ?.optJSONObject("watchEndpoint")?.optString("videoId")?.takeIf { it.isNotEmpty() }
                        if (vid != null) {
                            found = vid
                            break
                        }
                    }
                }
                found
            } ?: return null

        val artists = mutableListOf<Link>()
        var album: Link? = null
        var durationSec: Int? = null
        var inArtists = true
        for (c in 1 until cols.length()) {
            val colText = cols.optJSONObject(c)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text") ?: continue
            val runs = colText.optJSONArray("runs") ?: continue
            for (i in 0 until runs.length()) {
                val run = runs.optJSONObject(i) ?: continue
                val name = run.optString("text")
                val kind = pageType(run)
                val bId = browseId(run)
                if (c == 1 && inArtists) {
                    val trimmed = name.trim()
                    if (trimmed == "•") {
                        inArtists = false
                    } else if (trimmed != "&" && trimmed != "," && trimmed != "and" && trimmed != "y") {
                        if (kind == null || kind == "MUSIC_PAGE_TYPE_ARTIST" || kind == "MUSIC_PAGE_TYPE_USER_CHANNEL") {
                            if (!name.endsWith(" plays") && parseDuration(name) == null) {
                                artists.add(Link(name, bId))
                            }
                        }
                    }
                    if (inArtists) continue
                }
                when (kind) {
                    "MUSIC_PAGE_TYPE_ARTIST", "MUSIC_PAGE_TYPE_USER_CHANNEL" -> {
                        if (artists.none { it.name == name }) artists.add(Link(name, bId))
                    }
                    "MUSIC_PAGE_TYPE_ALBUM" -> album = Link(name, bId)
                    else -> {
                        if (durationSec == null) durationSec = parseDuration(name)
                    }
                }
            }
            inArtists = false
        }

        val fixedDur = r.optJSONArray("fixedColumns")
            ?.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optString("text")
            ?.let(::parseDuration)
        if (fixedDur != null) durationSec = fixedDur

        val parts = listOfNotNull(r.optJSONObject("overlay"), cols.optJSONObject(0))
        return Track(
            id = id,
            title = title,
            artists = artists,
            album = album,
            durationSec = durationSec,
            thumbs = thumbs(r.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")),
            musicVideo = musicVideo(parts),
            video = hasVideo(parts),
            explicit = hasExplicit(r.optJSONArray("badges")),
        )
    }

    private fun listCard(r: JSONObject): Card? {
        val nav = r.optJSONObject("navigationEndpoint") ?: return null
        val target = target(nav) ?: return null
        val cols = r.optJSONArray("flexColumns") ?: return null
        val col0 = cols.optJSONObject(0)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")
            ?: return null
        val title = text(col0) ?: return null
        val col1 = cols.optJSONObject(1)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")
        val subtitle = text(col1).orEmpty()
        return Card(
            title = title,
            subtitle = subtitle,
            thumbs = thumbs(r.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")),
            target = target,
            round = target is Target.Artist,
        )
    }

    private fun parseDuration(s: String): Int? {
        val trimmed = s.trim()
        val parts = trimmed.split(':')
        if (parts.size !in 2..3) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        return if (nums.size == 2) nums[0] * 60 + nums[1] else nums[0] * 3600 + nums[1] * 60 + nums[2]
    }

    fun parseAlbum(v: JSONObject, id: String): Pair<CollectionPage, List<Int>>? {
        val two = v.optJSONObject("contents")?.optJSONObject("twoColumnBrowseResultsRenderer") ?: return null
        val h = collectionHeader(two) ?: return null
        val title = text(h.optJSONObject("title")) ?: return null
        val subtitle = text(h.optJSONObject("subtitle")).orEmpty()
        val artists = artistLinks(h.optJSONObject("straplineTextOne"))
        val thumbList = thumbs(h.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer"))
        val albumLink = Link(title, id)

        val secContents = two.optJSONObject("secondaryContents")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
        val tracks = mutableListOf<Track>()
        val videoIndices = mutableListOf<Int>()
        if (secContents != null) {
            for (s in 0 until secContents.length()) {
                val shelfItems = secContents.optJSONObject(s)
                    ?.optJSONObject("musicShelfRenderer")
                    ?.optJSONArray("contents") ?: continue
                for (i in 0 until shelfItems.length()) {
                    val item = shelfItems.optJSONObject(i) ?: continue
                    val renderer = item.optJSONObject("musicResponsiveListItemRenderer") ?: continue
                    val parsed = listItem(renderer) ?: continue
                    val isVid = isVideo(item)
                    if (isVid) videoIndices.add(tracks.size)
                    tracks.add(
                        parsed.copy(
                            thumbs = parsed.thumbs.ifEmpty { thumbList },
                            artists = parsed.artists.ifEmpty { artists },
                            album = parsed.album ?: albumLink,
                        )
                    )
                }
            }
        }

        val buttons = h.optJSONArray("buttons")
        var saveId: String? = null
        if (buttons != null) {
            for (i in 0 until buttons.length()) {
                val b = buttons.optJSONObject(i) ?: continue
                val play = b.optJSONObject("musicPlayButtonRenderer")?.optJSONObject("playNavigationEndpoint")
                val cand = play?.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId")?.takeIf { it.isNotEmpty() }
                    ?: play?.optJSONObject("watchEndpoint")?.optString("playlistId")?.takeIf { it.isNotEmpty() }
                    ?: b.optJSONObject("downloadButtonRenderer")?.optJSONObject("command")
                        ?.optJSONObject("offlinePlaylistEndpoint")?.optString("playlistId")?.takeIf { it.isNotEmpty() }
                if (cand != null) {
                    saveId = cand
                    break
                }
            }
        }

        val desc = text(
            h.optJSONObject("description")
                ?.optJSONObject("musicDescriptionShelfRenderer")
                ?.optJSONObject("description")
        )

        val page = CollectionPage(
            id = id,
            isAlbum = true,
            saveId = saveId,
            title = title,
            subtitle = subtitle,
            artists = artists,
            description = desc,
            thumbs = thumbList,
            tracks = tracks,
            continuation = null,
        )
        return page to videoIndices
    }

    fun parsePlaylist(v: JSONObject, id: String): CollectionPage? {
        val two = v.optJSONObject("contents")?.optJSONObject("twoColumnBrowseResultsRenderer") ?: return null
        val h = collectionHeader(two) ?: return null
        val title = text(h.optJSONObject("title")) ?: return null
        val subtitle = listOfNotNull(
            text(h.optJSONObject("subtitle")),
            text(h.optJSONObject("secondSubtitle")),
        ).filter { it.isNotBlank() }.joinToString(" • ")
        val thumbList = thumbs(h.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer"))
        val owned = isOwnedPlaylist(two)
        val shelf = two.optJSONObject("secondaryContents")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
            ?.optJSONObject(0)
        val listShelf = shelf?.optJSONObject("musicPlaylistShelfRenderer")
            ?: shelf?.optJSONObject("musicShelfRenderer")
            ?: return null

        val (tracks, setIds) = parseListTracksWithIds(listShelf.optJSONArray("contents"))
        val cont = parseContinuation(listShelf)
        val desc = text(
            h.optJSONObject("description")
                ?.optJSONObject("musicDescriptionShelfRenderer")
                ?.optJSONObject("description")
        )

        return CollectionPage(
            id = id,
            isAlbum = false,
            saveId = if (owned) null else id.removePrefix("VL"),
            owned = owned,
            title = title,
            subtitle = subtitle,
            artists = artistLinks(h.optJSONObject("straplineTextOne")),
            description = desc,
            thumbs = thumbList,
            tracks = tracks,
            setIds = setIds,
            continuation = cont,
        )
    }

    fun parsePlaylistContinuation(v: JSONObject): Triple<List<Track>, List<String?>, String?> {
        val appendItems = v.optJSONArray("onResponseReceivedActions")
            ?.optJSONObject(0)
            ?.optJSONObject("appendContinuationItemsAction")
            ?.optJSONArray("continuationItems")
        if (appendItems != null) {
            val (tracks, setIds) = parseListTracksWithIds(appendItems)
            return Triple(tracks, setIds, parseContinuationFromItems(appendItems))
        }
        val cont = v.optJSONObject("continuationContents")?.optJSONObject("musicPlaylistShelfContinuation")
            ?: v.optJSONObject("continuationContents")?.optJSONObject("musicShelfContinuation")
            ?: return Triple(emptyList(), emptyList(), null)
        val (tracks, setIds) = parseListTracksWithIds(cont.optJSONArray("contents"))
        val next = parseContinuation(cont)
        return Triple(tracks, setIds, next)
    }

    private fun parseContinuationFromItems(items: JSONArray): String? {
        for (i in items.length() - 1 downTo 0) {
            val token = items.optJSONObject(i)
                ?.optJSONObject("continuationItemRenderer")
                ?.optJSONObject("continuationEndpoint")
                ?.optJSONObject("continuationCommand")
                ?.optString("token")
                ?.takeIf { it.isNotEmpty() }
            if (token != null) return token
        }
        return null
    }

    private fun parseListTracks(arr: JSONArray?): List<Track> = parseListTracksWithIds(arr).first

    private fun parseListTracksWithIds(arr: JSONArray?): Pair<List<Track>, List<String?>> {
        if (arr == null) return emptyList<Track>() to emptyList()
        val tracks = ArrayList<Track>(arr.length())
        val setIds = ArrayList<String?>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val r = obj.optJSONObject("musicResponsiveListItemRenderer")
            if (r == null) {
                val ep = obj.optJSONObject("musicMultiRowListItemRenderer")?.let(::episodeItem) ?: continue
                tracks.add(ep)
                setIds.add(null)
                continue
            }
            if (r.optString("musicItemRendererDisplayPolicy") == "MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT") {
                continue
            }
            val t = listItem(r) ?: continue
            val setId = r.optJSONObject("playlistItemData")
                ?.optString("playlistSetVideoId")
                ?.takeIf { it.isNotEmpty() }
            tracks.add(t)
            setIds.add(setId)
        }
        return tracks to setIds
    }

    private fun episodeItem(r: JSONObject): Track? {
        val id = r.optJSONObject("onTap")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.isNotEmpty() } ?: return null
        val title = text(r.optJSONObject("title")) ?: return null
        val durRuns = r.optJSONObject("playbackProgress")
            ?.optJSONObject("musicPlaybackProgressRenderer")
            ?.optJSONObject("durationText")
            ?.optJSONArray("runs")
        var durationSec: Int? = null
        if (durRuns != null) {
            for (i in 0 until durRuns.length()) {
                val s = durRuns.optJSONObject(i)?.optString("text") ?: continue
                durationSec = spokenDuration(s)
                if (durationSec != null) break
            }
        }
        return Track(
            id = id,
            title = title,
            artists = showLinks(r.optJSONObject("secondTitle")),
            durationSec = durationSec,
            thumbs = thumbs(r.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")),
            isEpisode = true,
        )
    }

    private fun episodeRow(r: JSONObject): Track? {
        val base = listItem(r) ?: return null
        val col1 = r.optJSONArray("flexColumns")
            ?.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
        val shows = showLinks(col1)
        return base.copy(
            artists = shows.ifEmpty { base.artists },
            album = null,
            isEpisode = true,
        )
    }

    private fun showLinks(v: JSONObject?): List<Link> {
        val runs = v?.optJSONArray("runs") ?: return emptyList()
        val out = mutableListOf<Link>()
        for (i in 0 until runs.length()) {
            val run = runs.optJSONObject(i) ?: continue
            if (pageType(run) == "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE") {
                val name = run.optString("text").takeIf { it.isNotBlank() } ?: continue
                out.add(Link(name, browseId(run)))
            }
        }
        return out
    }

    private fun spokenDuration(s: String): Int? {
        val parts = s.trim().split(Regex("\\s+"))
        var total = 0
        var any = false
        var i = 0
        while (i + 1 < parts.size) {
            val n = parts[i].toIntOrNull() ?: return null
            val unit = parts[i + 1].trimEnd('.')
            val mult = when (unit) {
                "hr", "hrs", "hour", "hours", "h", "Std", "時間", "시간", "ч" -> 3600
                "min", "mins", "Min", "分", "분", "мин" -> 60
                "sec", "secs", "s", "Sek", "秒", "초", "сек" -> 1
                else -> return null
            }
            total += n * mult
            any = true
            i += 2
        }
        return if (any) total else null
    }

    private fun isOwnedPlaylist(two: JSONObject): Boolean {
        val tabs = two.optJSONObject("tabs") ?: two.optJSONArray("tabs")?.optJSONObject(0)
        val sec = tabs?.optJSONObject("tabRenderer")?.optJSONObject("content")?.optJSONObject("sectionListRenderer")
        val first = sec?.optJSONArray("contents")?.optJSONObject(0) ?: return false
        return first.has("musicEditablePlaylistDetailHeaderRenderer")
    }

    private fun collectionHeader(two: JSONObject): JSONObject? {
        val tabs = two.optJSONObject("tabs") ?: two.optJSONArray("tabs")?.optJSONObject(0)
        val sec = tabs?.optJSONObject("tabRenderer")?.optJSONObject("content")?.optJSONObject("sectionListRenderer")
        val first = sec?.optJSONArray("contents")?.optJSONObject(0) ?: return null
        return first.optJSONObject("musicResponsiveHeaderRenderer")
            ?: first.optJSONObject("musicEditablePlaylistDetailHeaderRenderer")
                ?.optJSONObject("header")
                ?.optJSONObject("musicResponsiveHeaderRenderer")
    }

    fun parseArtist(v: JSONObject, id: String): ArtistPage? {
        val headerObj = v.optJSONObject("header") ?: return null
        val h = headerObj.optJSONObject("musicImmersiveHeaderRenderer")
            ?: headerObj.optJSONObject("musicVisualHeaderRenderer")
            ?: return null
        val name = text(h.optJSONObject("title")) ?: return null
        val sub = h.optJSONObject("subscriptionButton")?.optJSONObject("subscribeButtonRenderer")
        val subscribers = text(sub?.optJSONObject("subscriberCountText"))
            ?: text(sub?.optJSONObject("shortSubscriberCountText"))
        val banner = thumbs(h.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer"))
        var description = text(h.optJSONObject("description"))

        val sections = v.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: JSONArray()

        val topSongs = mutableListOf<Track>()
        val albums = mutableListOf<Card>()
        val playlists = mutableListOf<Card>()
        val similar = mutableListOf<Card>()

        for (i in 0 until sections.length()) {
            val s = sections.optJSONObject(i) ?: continue
            val shelf = s.optJSONObject("musicShelfRenderer")
            if (shelf != null && topSongs.isEmpty()) {
                topSongs.addAll(parseListTracks(shelf.optJSONArray("contents")))
                continue
            }
            if (description == null) {
                description = text(s.optJSONObject("musicDescriptionShelfRenderer")?.optJSONObject("description"))
            }
            val carousel = s.optJSONObject("musicCarouselShelfRenderer") ?: continue
            val cHeader = carousel.optJSONObject("header")?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
            val mpla = cHeader?.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)
                ?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId")
            if (mpla?.startsWith("MPLA") == true) continue

            val items = carousel.optJSONArray("contents") ?: continue
            for (j in 0 until items.length()) {
                val card = items.optJSONObject(j)?.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRow) ?: continue
                when (card.target) {
                    is Target.Album -> albums.add(card)
                    is Target.Playlist -> playlists.add(card)
                    is Target.Artist -> similar.add(card)
                    is Target.Song -> Unit
                }
            }
        }

        return ArtistPage(
            id = id,
            name = name,
            banner = banner,
            subscribers = subscribers,
            description = description,
            topSongs = topSongs,
            albums = albums,
            playlists = playlists,
            similar = similar,
        )
    }

    fun parseYoutubeLyricsBrowseId(watchJson: JSONObject): String? {
        val tabs = watchJson.optJSONObject("contents")
            ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
            ?.optJSONObject("tabbedRenderer")
            ?.optJSONObject("watchNextTabbedResultsRenderer")
            ?.optJSONArray("tabs") ?: return null
        for (i in 0 until tabs.length()) {
            val id = tabs.optJSONObject(i)
                ?.optJSONObject("tabRenderer")
                ?.optJSONObject("endpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
                ?.takeIf { it.startsWith("MPLY") }
            if (id != null) return id
        }
        return null
    }

    fun parseYoutubeLyricsText(browseJson: JSONObject): String? {
        val contents = browseJson.optJSONObject("contents")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return null
        val sb = StringBuilder()
        for (i in 0 until contents.length()) {
            val runs = contents.optJSONObject(i)
                ?.optJSONObject("musicDescriptionShelfRenderer")
                ?.optJSONObject("description")
                ?.optJSONArray("runs") ?: continue
            for (j in 0 until runs.length()) {
                sb.append(runs.optJSONObject(j)?.optString("text").orEmpty())
            }
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }

    private fun target(nav: JSONObject): Target? {
        val id = nav.optJSONObject("browseEndpoint")?.optString("browseId")?.takeIf { it.isNotEmpty() } ?: return null
        return when (pageType(nav)) {
            "MUSIC_PAGE_TYPE_ALBUM", "MUSIC_PAGE_TYPE_AUDIOBOOK" -> Target.Album(id)
            "MUSIC_PAGE_TYPE_ARTIST", "MUSIC_PAGE_TYPE_USER_CHANNEL" -> Target.Artist(id)
            "MUSIC_PAGE_TYPE_LIBRARY_ARTIST" -> Target.Artist(id.removePrefix("MPLA"))
            "MUSIC_PAGE_TYPE_PLAYLIST", "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE" -> Target.Playlist(id.removePrefix("VL"))
            else -> null
        }
    }

    private fun isVideo(item: JSONObject): Boolean {
        val two = item.optJSONObject("musicTwoRowItemRenderer")
        val row = item.optJSONObject("musicResponsiveListItemRenderer")
        val own = listOfNotNull(
            two?.optJSONObject("navigationEndpoint"),
            row?.optJSONObject("overlay"),
            row?.optJSONArray("flexColumns")?.optJSONObject(0),
            item.optJSONObject("navigationEndpoint"),
        )
        return hasVideo(own)
    }

    private fun hasVideo(parts: List<JSONObject>): Boolean {
        val t = videoType(parts)
        return t == "MUSIC_VIDEO_TYPE_OMV" || t == "MUSIC_VIDEO_TYPE_UGC" || t == "MUSIC_VIDEO_TYPE_OFFICIAL_SOURCE_MUSIC"
    }

    private fun musicVideo(parts: List<JSONObject>): Boolean = videoType(parts) == "MUSIC_VIDEO_TYPE_OMV"

    private fun videoType(parts: List<JSONObject>): String? {
        fun find(node: Any?): String? = when (node) {
            is JSONObject -> {
                val direct = node.optString("musicVideoType").takeIf { it.isNotEmpty() }
                if (direct != null) direct else {
                    val keys = node.keys()
                    var found: String? = null
                    while (keys.hasNext()) {
                        found = find(node.opt(keys.next()))
                        if (found != null) break
                    }
                    found
                }
            }
            is JSONArray -> {
                var found: String? = null
                for (i in 0 until node.length()) {
                    found = find(node.opt(i))
                    if (found != null) break
                }
                found
            }
            else -> null
        }
        return parts.firstNotNullOfOrNull(::find)
    }

    private fun hasExplicit(badges: JSONArray?): Boolean {
        if (badges == null) return false
        for (i in 0 until badges.length()) {
            val iconType = badges.optJSONObject(i)
                ?.optJSONObject("musicInlineBadgeRenderer")
                ?.optJSONObject("icon")
                ?.optString("iconType")
            if (iconType == "MUSIC_EXPLICIT_BADGE") return true
        }
        return false
    }

    private fun text(v: JSONObject?): String? {
        if (v == null) return null
        val simple = v.optString("simpleText").takeIf { it.isNotEmpty() }
        if (simple != null) return simple
        val runs = v.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    private fun thumbs(r: JSONObject?): List<Thumb> {
        val arr = r?.optJSONObject("thumbnail")?.optJSONArray("thumbnails") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val url = t.optString("url").takeIf { it.isNotEmpty() } ?: continue
                add(Thumb(url = url, width = t.optInt("width", 0), height = t.optInt("height", 0)))
            }
        }
    }

    private fun artistLinks(v: JSONObject?): List<Link> {
        val runs = v?.optJSONArray("runs") ?: return emptyList()
        return buildList {
            for (i in 0 until runs.length()) {
                val run = runs.optJSONObject(i) ?: continue
                val pt = pageType(run)
                if (pt == "MUSIC_PAGE_TYPE_ARTIST" || pt == "MUSIC_PAGE_TYPE_USER_CHANNEL") {
                    add(Link(run.optString("text"), browseId(run)))
                }
            }
        }
    }

    private fun pageType(v: JSONObject?): String? {
        val ep = v?.optJSONObject("navigationEndpoint") ?: v ?: return null
        return ep.optJSONObject("browseEndpoint")
            ?.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType")
            ?.takeIf { it.isNotEmpty() }
    }

    private fun browseId(v: JSONObject?): String? {
        val ep = v?.optJSONObject("navigationEndpoint") ?: v ?: return null
        return ep.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            ?.takeIf { it.isNotEmpty() }
    }

    fun parseMoods(root: JSONObject): List<MoodGroup> {
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return emptyList()

        return buildList {
            for (i in 0 until sections.length()) {
                val g = sections.optJSONObject(i)?.optJSONObject("gridRenderer") ?: continue
                val title = text(g.optJSONObject("header")?.optJSONObject("gridHeaderRenderer")?.optJSONObject("title"))
                    ?: continue
                val items = g.optJSONArray("items") ?: continue
                val moods = buildList {
                    for (j in 0 until items.length()) {
                        val b = items.optJSONObject(j)?.optJSONObject("musicNavigationButtonRenderer") ?: continue
                        val params = b.optJSONObject("clickCommand")
                            ?.optJSONObject("browseEndpoint")
                            ?.optString("params")
                            ?.takeIf { it.isNotEmpty() } ?: continue
                        val label = text(b.optJSONObject("buttonText")) ?: continue
                        val color = b.optJSONObject("solid")?.optLong("leftStripeColor", 0L) ?: 0L
                        add(Mood(title = label, params = params, colorArgb = color))
                    }
                }
                if (moods.isNotEmpty()) {
                    add(MoodGroup(title = title, moods = moods))
                }
            }
        }
    }

    fun parseMood(root: JSONObject, params: String): MoodPage {
        val sec = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
        val title = text(root.optJSONObject("header")?.optJSONObject("musicHeaderRenderer")?.optJSONObject("title"))
            .orEmpty()
        return MoodPage(
            params = params,
            title = title,
            shelves = parseShelves(sec?.optJSONArray("contents")),
        )
    }

    fun parseCharts(root: JSONObject): Charts {
        val top = mutableListOf<Track>()
        val playlists = mutableListOf<Card>()
        val artistIds = mutableListOf<String>()
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return Charts(top, playlists, artistIds)

        for (i in 0 until sections.length()) {
            val contents = sections.optJSONObject(i)
                ?.optJSONObject("musicCarouselShelfRenderer")
                ?.optJSONArray("contents") ?: continue
            for (j in 0 until contents.length()) {
                val item = contents.optJSONObject(j) ?: continue
                if (isVideo(item)) continue
                val twoRowObj = item.optJSONObject("musicTwoRowItemRenderer")
                if (twoRowObj != null && twoRowObj.length() > 0) {
                    val card = twoRow(twoRowObj)
                    if (card != null && card.target is Target.Playlist) {
                        playlists.add(card)
                    }
                    continue
                }
                val r = item.optJSONObject("musicResponsiveListItemRenderer") ?: continue
                val artistCard = listCard(r)
                if (artistCard != null && artistCard.target is Target.Artist) {
                    artistIds.add(artistCard.target.id)
                } else if (top.size < 100) {
                    listItem(r)?.let(top::add)
                }
            }
        }
        return Charts(top = top, playlists = playlists, artistIds = artistIds)
    }

    fun parseGridCards(root: JSONObject): List<Card> {
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return emptyList()
        return buildList {
            for (i in 0 until sections.length()) {
                val items = sections.optJSONObject(i)?.optJSONObject("gridRenderer")?.optJSONArray("items") ?: continue
                for (j in 0 until items.length()) {
                    items.optJSONObject(j)?.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRow)?.let(::add)
                }
            }
        }
    }

    fun parseSavedGridInitial(root: JSONObject): Pair<List<Card>, String?> {
        val sections = root.optJSONObject("continuationContents")
            ?.optJSONObject("sectionListContinuation")
            ?.optJSONArray("contents") ?: return emptyList<Card>() to null
        val cards = mutableListOf<Card>()
        var nextToken: String? = null
        for (i in 0 until sections.length()) {
            val grid = sections.optJSONObject(i)?.optJSONObject("gridRenderer") ?: continue
            val items = grid.optJSONArray("items")
            if (items != null) {
                for (j in 0 until items.length()) {
                    items.optJSONObject(j)?.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRow)?.let(cards::add)
                }
            }
            if (nextToken == null) {
                nextToken = parseContinuation(grid) ?: itemToken(items)
            }
        }
        return cards to nextToken
    }

    fun parsePodcastsGridInitial(root: JSONObject): Pair<List<Card>, String?> {
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return emptyList<Card>() to null
        val cards = mutableListOf<Card>()
        var nextToken: String? = null
        for (i in 0 until sections.length()) {
            val grid = sections.optJSONObject(i)?.optJSONObject("gridRenderer") ?: continue
            val items = grid.optJSONArray("items")
            if (items != null) {
                for (j in 0 until items.length()) {
                    items.optJSONObject(j)?.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRow)?.let(cards::add)
                }
            }
            if (nextToken == null) {
                nextToken = parseContinuation(grid) ?: itemToken(items)
            }
        }
        return cards to nextToken
    }

    fun parseGridContinuation(root: JSONObject): Pair<List<Card>, String?> {
        val appended = root.optJSONArray("onResponseReceivedActions")
            ?.optJSONObject(0)
            ?.optJSONObject("appendContinuationItemsAction")
            ?.optJSONArray("continuationItems")
        if (appended != null) {
            val cards = buildList {
                for (i in 0 until appended.length()) {
                    appended.optJSONObject(i)?.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRow)?.let(::add)
                }
            }
            return cards to itemToken(appended)
        }
        val grid = root.optJSONObject("continuationContents")?.optJSONObject("gridContinuation")
            ?: return emptyList<Card>() to null
        val items = grid.optJSONArray("items")
        val cards = buildList {
            if (items != null) {
                for (i in 0 until items.length()) {
                    items.optJSONObject(i)?.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRow)?.let(::add)
                }
            }
        }
        return cards to (parseContinuation(grid) ?: itemToken(items))
    }

    fun parseSubscribedArtistsInitial(root: JSONObject): Pair<List<Card>, String?> {
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return emptyList<Card>() to null
        var shelf: JSONObject? = null
        for (i in 0 until sections.length()) {
            val s = sections.optJSONObject(i)?.optJSONObject("musicShelfRenderer")
            if (s != null) {
                shelf = s
                break
            }
        }
        if (shelf == null) return emptyList<Card>() to null
        val contents = shelf.optJSONArray("contents")
        val cards = buildList {
            if (contents != null) {
                for (i in 0 until contents.length()) {
                    contents.optJSONObject(i)?.optJSONObject("musicResponsiveListItemRenderer")?.let(::listCard)?.let(::add)
                }
            }
        }
        val next = parseContinuation(shelf) ?: itemToken(contents)
        return cards to next
    }

    fun parseShelfContinuationCards(root: JSONObject): Pair<List<Card>, String?> {
        val appended = root.optJSONArray("onResponseReceivedActions")
            ?.optJSONObject(0)
            ?.optJSONObject("appendContinuationItemsAction")
            ?.optJSONArray("continuationItems")
        if (appended != null && appended.length() > 0) {
            val cards = buildList {
                for (i in 0 until appended.length()) {
                    appended.optJSONObject(i)?.optJSONObject("musicResponsiveListItemRenderer")?.let(::listCard)?.let(::add)
                }
            }
            return cards to itemToken(appended)
        }
        val more = root.optJSONObject("continuationContents")?.optJSONObject("musicShelfContinuation")
            ?: return emptyList<Card>() to null
        val contents = more.optJSONArray("contents")
        val cards = buildList {
            if (contents != null) {
                for (i in 0 until contents.length()) {
                    contents.optJSONObject(i)?.optJSONObject("musicResponsiveListItemRenderer")?.let(::listCard)?.let(::add)
                }
            }
        }
        return cards to parseContinuation(more)
    }

    fun parseHistory(root: JSONObject): List<Track> {
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return emptyList()
        val seen = HashSet<String>()
        val tracks = mutableListOf<Track>()
        for (i in 0 until sections.length()) {
            val contents = sections.optJSONObject(i)?.optJSONObject("musicShelfRenderer")?.optJSONArray("contents") ?: continue
            for (j in 0 until contents.length()) {
                val t = contents.optJSONObject(j)?.optJSONObject("musicResponsiveListItemRenderer")?.let(::listItem) ?: continue
                if (seen.add(t.id)) {
                    tracks.add(t)
                }
            }
        }
        return tracks
    }

    fun parseAccountInfo(root: JSONObject): Pair<String?, String?> {
        val header = findKey(root, "activeAccountHeaderRenderer") ?: return null to null
        val name = text(header.optJSONObject("accountName"))
        val thumbs = header.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")
        val photo = if (thumbs != null && thumbs.length() > 0) {
            thumbs.optJSONObject(thumbs.length() - 1)?.optString("url")?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        return name to photo
    }

    fun parseSongRating(root: JSONObject, videoId: String): SongRating? {
        val overlay = root.optJSONObject("playerOverlays")?.optJSONObject("playerOverlayRenderer") ?: return null
        val currentId = root.optJSONObject("currentVideoEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
        if (currentId == videoId) {
            val buttons = overlay.optJSONObject("videoActionBar")
                ?.optJSONObject("videoActionBarViewModel")
                ?.optJSONArray("buttons")
            if (buttons != null) {
                for (i in 0 until buttons.length()) {
                    val b = buttons.optJSONObject(i) ?: continue
                    val vm = b.optJSONObject("buttonViewModel") ?: b
                    val seg = vm.optJSONObject("segmentedLikeDislikeButtonViewModel")
                        ?.optJSONObject("likeButtonViewModel")
                    val likeVm = seg?.optJSONObject("likeButtonViewModel") ?: seg ?: continue
                    val entity = likeVm.optJSONObject("likeStatusEntity")
                    val key = likeVm.optString("likeStatusEntityKey").takeIf { it.isNotEmpty() }
                        ?: entity?.optString("key")?.takeIf { it.isNotEmpty() }
                    if (key != null) {
                        val mutations = root.optJSONObject("frameworkUpdates")
                            ?.optJSONObject("entityBatchUpdate")
                            ?.optJSONArray("mutations")
                        if (mutations != null) {
                            for (m in mutations.length() - 1 downTo 0) {
                                val rating = mutations.optJSONObject(m)
                                    ?.optJSONObject("payload")
                                    ?.optJSONObject("likeStatusEntity") ?: continue
                                if (rating.optString("key") == key) {
                                    ratingStatus(rating.optString("likeStatus"))?.let { return it }
                                }
                            }
                        }
                    }
                    entity?.optString("likeStatus")?.let(::ratingStatus)?.let { return it }
                }
            }
        }
        val actions = overlay.optJSONArray("actions") ?: return null
        for (i in 0 until actions.length()) {
            val btn = actions.optJSONObject(i)?.optJSONObject("likeButtonRenderer") ?: continue
            if (btn.optJSONObject("target")?.optString("videoId") == videoId) {
                return ratingStatus(btn.optString("likeStatus"))
            }
        }
        return null
    }

    private fun ratingStatus(status: String?): SongRating? = when (status) {
        "LIKE" -> SongRating.LIKE
        "DISLIKE" -> SongRating.DISLIKE
        "INDIFFERENT" -> SongRating.INDIFFERENT
        else -> null
    }

    private fun itemToken(items: JSONArray?): String? {
        if (items == null) return null
        for (i in 0 until items.length()) {
            val token = items.optJSONObject(i)
                ?.optJSONObject("continuationItemRenderer")
                ?.optJSONObject("continuationEndpoint")
                ?.optJSONObject("continuationCommand")
                ?.optString("token")
                ?.takeIf { it.isNotEmpty() }
            if (token != null) return token
        }
        return null
    }

    fun parseRadioPanel(root: JSONObject, isContinuation: Boolean): Pair<List<Pair<Track, Boolean>>, String?> {
        val panel = if (isContinuation) {
            root.optJSONObject("continuationContents")?.optJSONObject("playlistPanelContinuation")
        } else {
            root.optJSONObject("contents")
                ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
                ?.optJSONObject("tabbedRenderer")
                ?.optJSONObject("watchNextTabbedResultsRenderer")
                ?.optJSONArray("tabs")
                ?.optJSONObject(0)
                ?.optJSONObject("tabRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicQueueRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("playlistPanelRenderer")
        } ?: return emptyList<Pair<Track, Boolean>>() to null

        val contents = panel.optJSONArray("contents")
        val items = buildList {
            if (contents != null) {
                for (i in 0 until contents.length()) {
                    val entry = contents.optJSONObject(i) ?: continue
                    val wrapped = entry.optJSONObject("playlistPanelVideoWrapperRenderer")
                        ?.optJSONObject("primaryRenderer")
                        ?.optJSONObject("playlistPanelVideoRenderer")
                    val r = wrapped ?: entry.optJSONObject("playlistPanelVideoRenderer") ?: continue
                    val track = panelItem(r) ?: continue
                    val isVid = hasVideo(listOfNotNull(r.optJSONObject("navigationEndpoint")))
                    add(track to isVid)
                }
            }
        }
        val token = panel.optJSONArray("continuations")
            ?.optJSONObject(0)
            ?.optJSONObject("nextRadioContinuationData")
            ?.optString("continuation")
            ?.takeIf { it.isNotEmpty() }
        return items to token
    }

    private fun panelItem(r: JSONObject): Track? {
        val id = r.optString("videoId").takeIf { it.isNotEmpty() } ?: return null
        val title = text(r.optJSONObject("title")) ?: return null
        val byline = r.optJSONObject("longBylineText")
        val artists = artistLinks(byline).toMutableList()
        if (artists.isEmpty()) {
            val fallbackName = byline?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
                ?.takeIf { it.isNotEmpty() }
            if (fallbackName != null) {
                artists.add(Link(name = fallbackName, id = null))
            }
        }
        var album: Link? = null
        val runs = byline?.optJSONArray("runs")
        if (runs != null) {
            for (i in 0 until runs.length()) {
                val run = runs.optJSONObject(i) ?: continue
                if (pageType(run) == "MUSIC_PAGE_TYPE_ALBUM") {
                    album = Link(
                        name = run.optString("text"),
                        id = browseId(run),
                    )
                    break
                }
            }
        }
        val nav = listOfNotNull(r.optJSONObject("navigationEndpoint"))
        return Track(
            id = id,
            title = title,
            artists = artists,
            album = album,
            durationSec = text(r.optJSONObject("lengthText"))?.let(::parseDuration),
            thumbs = thumbs(r),
            musicVideo = musicVideo(nav),
            video = hasVideo(nav),
            explicit = hasExplicit(r.optJSONArray("badges")),
        )
    }

    private fun findKey(obj: Any?, targetKey: String): JSONObject? {
        when (obj) {
            is JSONObject -> {
                if (obj.has(targetKey)) return obj.optJSONObject(targetKey)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val found = findKey(obj.opt(keys.next()), targetKey)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until obj.length()) {
                    val found = findKey(obj.opt(i), targetKey)
                    if (found != null) return found
                }
            }
        }
        return null
    }
}
