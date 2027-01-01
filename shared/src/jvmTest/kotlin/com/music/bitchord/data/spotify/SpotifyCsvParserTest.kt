package com.music.bitchord.data.spotify

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SpotifyCsvParserTest {

    @Test
    fun parsesExportifyCsvWithBomQuotesAndSemicolonArtists() {
        val csv = "\uFEFFTrack URI,Track Name,Album Name,Artist Name(s),Release Date,Duration (ms)\r\n" +
            "spotify:track:1,\"Snooze\",SOS (Deluxe),\"SZA\",2022-12-09,201800\r\n" +
            "spotify:track:2,\"Pink, + \"\"White\"\"\",Blonde,\"Frank Ocean; Pharrell\",2016-08-20,184000\r\n" +
            "spotify:track:3,Get You,Freudian,Daniel Caesar,2017-08-25,260000\n"

        val (title, tracks) = SpotifyCsvParser.parse(csv, "late_night_drive.csv")
        assertEquals("late night drive", title)
        assertEquals(3, tracks.size)

        assertEquals("Snooze", tracks[0].title)
        assertEquals("SZA", tracks[0].artist)
        assertEquals("SOS (Deluxe)", tracks[0].album)
        assertEquals(201800L, tracks[0].durationMs)

        assertEquals("Pink, + \"White\"", tracks[1].title)
        assertEquals("Frank Ocean, Pharrell", tracks[1].artist)
        assertEquals("Blonde", tracks[1].album)
        assertEquals(184000L, tracks[1].durationMs)

        assertEquals("Get You", tracks[2].title)
        assertEquals("Daniel Caesar", tracks[2].artist)
    }

    @Test
    fun parsesGenericCsvWithMmSsDuration() {
        val csv = "title,artist,duration\n" +
            "Nights,Frank Ocean,5:07\n" +
            "Blue Lights,Jorja Smith,\n"

        val (title, tracks) = SpotifyCsvParser.parse(csv, null)
        assertEquals("Imported Spotify Playlist", title)
        assertEquals(2, tracks.size)
        assertEquals(307_000L, tracks[0].durationMs)
        assertNull(tracks[1].durationMs)
    }

    @Test
    fun rejectsCsvWithoutTrackNameColumn() {
        assertFailsWith<IllegalArgumentException> {
            SpotifyCsvParser.parse("foo,bar\n1,2\n")
        }
    }
}
