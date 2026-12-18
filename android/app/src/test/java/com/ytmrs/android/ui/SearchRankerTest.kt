package com.ytmrs.android.ui

import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRankerTest {
    private fun track(
        id: String,
        title: String,
        artist: String,
        album: String? = null,
        video: Boolean = false,
        artistId: String? = "UC_OFFICIAL",
    ) = Track(
        id = id,
        title = title,
        artists = listOf(Link(artist, artistId)),
        album = album?.let { Link(it, "MPREb_1") },
        video = video,
    )

    @Test
    fun filtersUnrelatedTracksAndUnofficialSlowedVersions() {
        val raw = listOf(
            track("1", "Blinding Lights", "The Weeknd"),
            track("2", "blinding lights (Best Part + Slowed)", "érror"),
            track("3", "blinding lights (Best Part)", "érror"),
            track("4", "Completely Unrelated", "Random Guy"),
        )
        val ranked = SearchRanker.rankAndFilterTracks("Blinding Lights", raw)
        assertEquals(listOf("1"), ranked.map { it.id })
    }

    @Test
    fun keepsKaraokeWhenUserExplicitlyRequestsKaraoke() {
        val raw = listOf(
            track("1", "Despacito (Instrumental, Playback, Karaoke)", "Grupo Raoul Sanchez"),
            track("2", "Despacito [Karaoke Version]", "Party Tyme Karaoke"),
            track("3", "Unrelated Song", "Other Artist"),
        )
        val ranked = SearchRanker.rankAndFilterTracks("Despacito karaoke", raw)
        assertEquals(listOf("1", "2"), ranked.map { it.id })
    }

    @Test
    fun promotesLiveVersionWhenQueryRequestsEnVivo() {
        val raw = listOf(
            track("1", "De Música Ligera (Remasterizado 2007)", "Soda Stereo"),
            track("2", "De Música Ligera (En Vivo)", "Soda Stereo"),
        )
        val ranked = SearchRanker.rankAndFilterTracks("De Música Ligera en vivo", raw)
        assertEquals("2", ranked.first().id)
    }

    @Test
    fun handlesTyposAndDiacriticsWithoutLosingTopHit() {
        val raw = listOf(
            track("1", "Canción Animal (Remasterizado 2007)", "Soda Stereo"),
            track("2", "Gyal You a Party Animal", "Charly Black"),
            track("3", "Siente El Mundial", "Animalize21"),
        )
        val ranked = SearchRanker.rankAndFilterTracks("Cancion Animal", raw)
        assertEquals(listOf("1"), ranked.map { it.id })

        val typoRaw = listOf(
            track("1", "Antología", "Shakira"),
            track("2", "Moscas En La Casa", "Shakira"),
        )
        val typoRanked = SearchRanker.rankAndFilterTracks("Shakira Antologiaa", typoRaw)
        assertEquals("1", typoRanked.first().id)
    }

    @Test
    fun preservesLyricMatchTop1AndDropsUnrelatedTail() {
        val raw = listOf(
            track("1", "Ferxxo 100", "Feid"),
            track("2", "Rojo Vivo", "Octavio Mesa"),
            track("3", "Intensa Tu", "Ivan Villazon"),
        )
        val ranked = SearchRanker.rankAndFilterTracks("te mando musica por notas de voz", raw)
        assertEquals(listOf("1"), ranked.map { it.id })
    }

    @Test
    fun filtersWrongPartialArtistOnMultiWordArtistQuery() {
        val raw = listOf(
            track("1", "The First Time", "Damiano David"),
            track("2", "Donde se Mueve La Tierra", "Damiano"),
            track("3", "Born With a Broken Heart", "Damiano David"),
        )
        val ranked = SearchRanker.rankAndFilterTracks("Damiano David", raw)
        assertEquals(listOf("1", "3"), ranked.map { it.id })
    }

    @Test
    fun deduplicatesIdenticalTitleAndArtist() {
        val raw = listOf(
            track("1", "Mocca", "Lalo Ebratt"),
            track("1", "Mocca", "Lalo Ebratt"),
            track("2", "Mocca", "Lalo Ebratt"),
        )
        val ranked = SearchRanker.rankAndFilterTracks("Mocca Lalo Ebratt", raw)
        assertEquals(1, ranked.size)
    }

    @Test
    fun pickTopResultAvoidsFalseSubstringArtistMatch() {
        val song = track("1", "Mocca", "Lalo Ebratt")
        val shortArtist = Card("Mo", "Artista", emptyList(), Target.Artist("UC1"), round = true)
        val top = SearchRanker.pickTopResult("Mocca Lalo Ebratt", listOf(song), listOf(shortArtist), emptyList())
        assertTrue(top?.target is Target.Song)
        assertFalse(top?.target is Target.Artist)
    }
}
