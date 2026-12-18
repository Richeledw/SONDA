package com.ytmrs.android.ui

import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.Shelf
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFeedComposerTest {
    private fun track(id: String) = Track(
        id = id,
        title = "Song $id",
        artists = listOf(Link("Artist", null)),
    )

    private fun albumCard(id: String) = Card(
        title = "Album $id",
        subtitle = "Artist",
        thumbs = emptyList(),
        target = Target.Album(id),
        round = false,
    )

    @Test
    fun composeRemovesDuplicatesAcrossShelvesAndDemotesRecentlySeen() {
        val now = 1_750_000_000_000L
        val seen = mapOf(
            "t:v1" to now - 3600_000L, // seen 1h ago
            "t:v2" to now - 7200_000L, // seen 2h ago
        )
        val shelves = listOf(
            Shelf(
                title = "Row 1",
                strapline = null,
                strapThumb = null,
                kind = ShelfKind.Songs(listOf(track("v1"), track("v2"), track("v3")), rows = 4),
            ),
            Shelf(
                title = "Row 2",
                strapline = null,
                strapThumb = null,
                kind = ShelfKind.Songs(listOf(track("v3"), track("v4")), rows = 4),
            ),
            Shelf(
                title = "Row 3",
                strapline = null,
                strapThumb = null,
                kind = ShelfKind.Cards(listOf(albumCard("a1"), albumCard("a1"), albumCard("a2"))),
            ),
        )

        val composed = HomeFeedComposer.compose(shelves, seen, now)
        val allKeys = mutableListOf<String>()
        for (s in composed) {
            when (val k = s.kind) {
                is ShelfKind.Songs -> k.tracks.forEach { allKeys.add(HomeFeedComposer.itemKey(it)) }
                is ShelfKind.Cards -> k.items.forEach { allKeys.add(HomeFeedComposer.itemKey(it)) }
            }
        }
        // Zero duplicates across the entire screen
        assertEquals(allKeys.size, allKeys.toSet().size)

        // Row 1 should put fresh v3 first, then older-seen v2, then most-recently-seen v1
        val row1 = composed.first { it.title == "Row 1" }.kind as ShelfKind.Songs
        assertEquals(listOf("v3", "v2", "v1"), row1.tracks.map { it.id })

        // Row 2 has v3 removed (already in Row 1), leaving only v4
        val row2 = composed.first { it.title == "Row 2" }.kind as ShelfKind.Songs
        assertEquals(listOf("v4"), row2.tracks.map { it.id })
    }

    @Test
    fun seenItemsExpireAfter7Days() {
        val now = 1_750_000_000_000L
        val eightDaysAgo = now - (8L * 24L * 3600L * 1000L)
        val oneDayAgo = now - (24L * 3600L * 1000L)
        val pruned = HomeFeedComposer.pruneSeen(
            mapOf("t:old" to eightDaysAgo, "t:recent" to oneDayAgo),
            now,
        )
        assertFalse("t:old" in pruned)
        assertTrue("t:recent" in pruned)
    }

    @Test
    fun stalenessThresholdIs6Hours() {
        val now = 1_750_000_000_000L
        assertFalse(HomeFeedComposer.isStale(now - (5L * 3600L * 1000L), now))
        assertTrue(HomeFeedComposer.isStale(now - (6L * 3600L * 1000L), now))
        assertTrue(HomeFeedComposer.isStale(0L, now))
    }
}
