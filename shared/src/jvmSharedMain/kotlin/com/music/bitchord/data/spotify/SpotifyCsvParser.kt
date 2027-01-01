package com.music.bitchord.data.spotify

/**
 * Parses Exportify (and generic Spotify-exported) CSV playlists into [SpotifyImportTrack] entries.
 *
 * Supports:
 * - RFC 4180 quoted fields, escaped quotes (`""`), embedded commas & newlines
 * - UTF-8 BOM stripping (`\uFEFF`)
 * - CRLF (`\r\n`), LF (`\n`), and CR (`\r`) line endings
 * - Exportify headers (`Track Name`, `Artist Name(s)`, `Album Name`, `Duration (ms)`, `Track URI`, `ISRC`)
 * - Generic fallback headers (`title`, `track`, `name`, `artist`, `artists`, `album`, `duration`, `duration_ms`)
 * - Exportify's semicolon-delimited multi-artist lists (`"SZA; Travis Scott"` → `"SZA, Travis Scott"`)
 */
object SpotifyCsvParser {

    /**
     * Parses [rawCsv] into a pair of (suggestedPlaylistTitle, tracks).
     * Never throws on malformed trailing lines; throws [IllegalArgumentException] only when no usable rows exist.
     */
    fun parse(rawCsv: String, fileName: String? = null): Pair<String, List<SpotifyImportTrack>> {
        val cleaned = rawCsv.removePrefix("\uFEFF")
        val rows = parseRows(cleaned)
        require(rows.size >= 2) { "CSV file is empty or missing track rows." }

        val headers = rows.first().map { it.trim().lowercase() }
        val titleCol = findColumn(headers, listOf("track name", "title", "track", "song name", "song", "name"))
        val artistCol = findColumn(headers, listOf("artist name(s)", "artist names", "artist name", "artists", "artist"))
        val albumCol = findColumn(headers, listOf("album name", "album"))
        val durationCol = findColumn(headers, listOf("duration (ms)", "duration ms", "duration_ms", "duration", "length"))

        require(titleCol != -1) {
            "Could not find a 'Track Name' column. Make sure you selected an Exportify CSV file."
        }

        val tracks = mutableListOf<SpotifyImportTrack>()
        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val title = row.getOrNull(titleCol)?.trim().orEmpty()
            if (title.isEmpty()) continue

            val rawArtist = if (artistCol != -1) row.getOrNull(artistCol)?.trim().orEmpty() else ""
            val artist = rawArtist
                .split(';')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(", ")

            val album = if (albumCol != -1) {
                row.getOrNull(albumCol)?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }

            val durationMs = if (durationCol != -1) {
                parseDurationMs(row.getOrNull(durationCol)?.trim())
            } else {
                null
            }

            tracks.add(
                SpotifyImportTrack(
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durationMs,
                ),
            )
        }

        require(tracks.isNotEmpty()) { "No tracks found in CSV file." }

        val playlistTitle = fileName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.removeSuffix(".csv")
            ?.removeSuffix(".CSV")
            ?.replace('_', ' ')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "Imported Spotify Playlist"

        return playlistTitle to tracks
    }

    /** Parses CSV text into rows of field strings per RFC 4180. */
    internal fun parseRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length) {
            val c = input[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(c)
                    }
                }
                c == '"' -> {
                    inQuotes = true
                }
                c == ',' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                }
                c == '\r' -> {
                    if (i + 1 < input.length && input[i + 1] == '\n') i++
                    currentRow.add(field.toString())
                    field.setLength(0)
                    if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                c == '\n' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                    if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                else -> {
                    field.append(c)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
        }

        return rows
    }

    private fun findColumn(headers: List<String>, candidates: List<String>): Int {
        for (candidate in candidates) {
            val exact = headers.indexOfFirst { it == candidate }
            if (exact != -1) return exact
        }
        for (candidate in candidates) {
            val partial = headers.indexOfFirst { it.contains(candidate) }
            if (partial != -1) return partial
        }
        return -1
    }

    private fun parseDurationMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        // Milliseconds (Exportify format, e.g., "201800")
        raw.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
        // Fallback mm:ss or hh:mm:ss format
        val parts = raw.split(':').mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> null
        }?.takeIf { it > 0L }
    }
}
