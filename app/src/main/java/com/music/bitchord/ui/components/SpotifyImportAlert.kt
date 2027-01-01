package com.music.bitchord.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.SpotifyCsvParser
import com.music.bitchord.data.spotify.SpotifyImportTrack
import com.music.bitchord.data.spotify.SpotifyImporter
import com.music.bitchord.data.spotify.SpotifyMatchConfidence
import com.music.bitchord.data.spotify.SpotifyReviewedTrack
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val IMPORT_LANGUAGES = listOf(
    "Tamil",
    "Telugu",
    "Kannada",
    "Malayalam",
    "Hindi",
    "English",
    "Multilingual",
    "No Preference",
    "Manual / Other",
)

private enum class ImportSourceMode { LINK, CSV }
private enum class ReviewFilter { ALL, NEEDS_REVIEW, UNMATCHED }

private val SpotifyGreen = Color(0xFF1ED760)
private val ConfidenceAmber = Color(0xFFF5A623)
private val ConfidenceRed = Color(0xFFE91429)

/**
 * Import a Spotify playlist from either a public playlist URL or an Exportify CSV file,
 * review every matched track, manually search/correct mismatches, and import only the
 * approved results as a Dizoxify playlist.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun SpotifyImportAlert(
    hazeState: HazeState,
    signedIn: Boolean,
    /** Called once the user approves the matches; [privacy] is meaningful only when signed in. */
    onImported: (title: String, privacy: PlaylistPrivacy, songs: List<Song>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(ImportSourceMode.LINK) }
    var link by remember { mutableStateOf("") }
    var csvFileName by remember { mutableStateOf<String?>(null) }
    var csvPlaylistTitle by remember { mutableStateOf("") }
    var csvTracks by remember { mutableStateOf<List<SpotifyImportTrack>?>(null) }

    var privacy by remember { mutableStateOf(PlaylistPrivacy.PRIVATE) }
    var selectedLanguage by remember { mutableStateOf("No Preference") }
    var customLanguageInput by remember { mutableStateOf("") }

    var working by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }

    // Review state
    var reviewPlaylistTitle by remember { mutableStateOf("") }
    var reviewedTracks by remember { mutableStateOf<List<SpotifyReviewedTrack>?>(null) }
    var reviewFilter by remember { mutableStateOf(ReviewFilter.ALL) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var manualQuery by remember { mutableStateOf("") }
    var manualResults by remember { mutableStateOf<List<Song>>(emptyList()) }
    var manualSearching by remember { mutableStateOf(false) }

    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            failed = false
            status = "Reading CSV file…"
            try {
                val displayName = withContext(Dispatchers.IO) {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor ->
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx != -1 && cursor.moveToFirst()) cursor.getString(idx) else null
                        }
                }
                val rawText = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not open selected CSV file.")
                }
                val (suggestedTitle, parsed) = SpotifyCsvParser.parse(rawText, displayName)
                csvFileName = displayName ?: "Selected CSV"
                csvPlaylistTitle = suggestedTitle
                csvTracks = parsed
                status = "Loaded ${parsed.size} tracks from CSV. Tap Match & Review to continue."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                csvTracks = null
                csvFileName = null
                status = e.message ?: "Failed to read CSV file."
                failed = true
            }
        }
    }

    fun startMatching() {
        val effectiveLanguage = if (selectedLanguage == "Manual / Other") {
            customLanguageInput.trim().ifBlank { null }
        } else {
            selectedLanguage
        }
        working = true
        failed = false
        status = context.getString(R.string.spotify_import_fetching)

        scope.launch {
            try {
                val (name, sourceTracks) = when (mode) {
                    ImportSourceMode.LINK -> {
                        val id = SpotifyImporter.extractPlaylistId(link)
                            ?: error(context.getString(R.string.spotify_import_invalid))
                        SpotifyImporter.fetchPlaylistTracks(id)
                    }
                    ImportSourceMode.CSV -> {
                        val parsed = csvTracks ?: error("Select an Exportify CSV file first.")
                        val title = csvPlaylistTitle.trim().ifBlank { "Imported Spotify Playlist" }
                        title to parsed
                    }
                }

                val reviewed = SpotifyImporter.resolveWithCandidates(sourceTracks, effectiveLanguage) { done, total ->
                    status = context.getString(R.string.spotify_import_matching, done, total)
                }
                reviewPlaylistTitle = name
                reviewedTracks = reviewed
                reviewFilter = ReviewFilter.ALL
                status = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = context.getString(R.string.spotify_import_failed, e.message.orEmpty())
                failed = true
            }
            working = false
        }
    }

    fun commitImport() {
        val list = reviewedTracks ?: return
        val approved = list.filter { it.included && it.matched != null }.mapNotNull { it.matched }
        if (approved.isEmpty()) {
            status = "Select at least one matched track to import."
            failed = true
            return
        }
        val finalTitle = reviewPlaylistTitle.trim().ifBlank { "Imported Spotify Playlist" }
        onImported(finalTitle, privacy, approved)
        onDismiss()
    }

    fun runManualSearch() {
        val q = manualQuery.trim()
        if (q.isEmpty()) return
        manualSearching = true
        scope.launch {
            manualResults = SpotifyImporter.searchAlternatives(q)
            manualSearching = false
        }
    }

    fun replaceMatch(index: Int, song: Song) {
        val current = reviewedTracks ?: return
        if (index !in current.indices) return
        reviewedTracks = current.toMutableList().also { list ->
            val old = list[index]
            val mergedCandidates = buildList {
                add(song)
                old.candidates.forEach { c -> if (none { it.videoId == c.videoId }) add(c) }
            }.take(8)
            list[index] = old.copy(
                matched = song,
                candidates = mergedCandidates,
                confidence = SpotifyMatchConfidence.EXACT,
                included = true,
            )
        }
        editingIndex = null
        manualResults = emptyList()
    }

    val currentReview = reviewedTracks
    val activeEditIdx = editingIndex

    AlertScaffold(hazeState = hazeState, onDismiss = { if (!working) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                // ── MANUAL CORRECTION SUB-VIEW ───────────────────────────────────
                currentReview != null && activeEditIdx != null && activeEditIdx in currentReview.indices -> {
                    val item = currentReview[activeEditIdx]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Fix Match",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    editingIndex = null
                                    manualResults = emptyList()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Text(
                        text = buildString {
                            append(item.source.title)
                            if (item.source.artist.isNotBlank()) append(" · ${item.source.artist}")
                            item.source.durationMs?.let { append(" · ${formatMs(it)}") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SpotifyGreen,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 10.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.weight(1f)) {
                            PillTextField(
                                value = manualQuery,
                                onValueChange = { manualQuery = it },
                                placeholder = "Search YouTube Music…",
                                enabled = !manualSearching,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { runManualSearch() }),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SpotifyGreen)
                                .clickable(enabled = !manualSearching) { runManualSearch() },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (manualSearching) {
                                CircularProgressIndicator(
                                    color = Color.Black,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = Color.Black,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    val displayCandidates = if (manualResults.isNotEmpty()) manualResults else item.candidates
                    Text(
                        text = if (manualResults.isNotEmpty()) "Search results" else "Suggested matches",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 6.dp),
                    )

                    if (displayCandidates.isEmpty()) {
                        Text(
                            text = "No results yet. Try refining the search query above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 18.dp),
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            displayCandidates.forEach { song ->
                                val isCurrent = item.matched?.videoId == song.videoId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isCurrent) SpotifyGreen.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                        )
                                        .border(
                                            width = if (isCurrent) 1.dp else 0.dp,
                                            color = if (isCurrent) SpotifyGreen else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable { replaceMatch(activeEditIdx, song) }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CandidateThumb(song.thumbnailUrl)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isCurrent) SpotifyGreen else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = listOfNotNull(song.artist, song.durationText).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isCurrent) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = SpotifyGreen,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── MATCH REVIEW SCREEN ──────────────────────────────────────────
                currentReview != null -> {
                    val exactCount = currentReview.count { it.confidence == SpotifyMatchConfidence.EXACT }
                    val checkCount = currentReview.count { it.confidence == SpotifyMatchConfidence.HIGH || it.confidence == SpotifyMatchConfidence.LOW }
                    val missingCount = currentReview.count { it.confidence == SpotifyMatchConfidence.NONE }
                    val selectedCount = currentReview.count { it.included && it.matched != null }

                    Text(
                        text = "Review Matches",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$exactCount exact · $checkCount check · $missingCount missing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                    )

                    PillTextField(
                        value = reviewPlaylistTitle,
                        onValueChange = { reviewPlaylistTitle = it },
                        placeholder = "Playlist name",
                        enabled = true,
                    )

                    Spacer(Modifier.height(10.dp))

                    // Filter chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val filters = listOf(
                            ReviewFilter.ALL to "All (${currentReview.size})",
                            ReviewFilter.NEEDS_REVIEW to "Check ($checkCount)",
                            ReviewFilter.UNMATCHED to "Missing ($missingCount)",
                        )
                        filters.forEach { (f, label) ->
                            val active = reviewFilter == f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(if (active) SpotifyGreen else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { reviewFilter = f }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    val indexedFiltered = currentReview.mapIndexed { idx, entry -> idx to entry }.filter { (_, entry) ->
                        when (reviewFilter) {
                            ReviewFilter.ALL -> true
                            ReviewFilter.NEEDS_REVIEW ->
                                entry.confidence == SpotifyMatchConfidence.LOW || entry.confidence == SpotifyMatchConfidence.HIGH
                            ReviewFilter.UNMATCHED -> entry.confidence == SpotifyMatchConfidence.NONE
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (indexedFiltered.isEmpty()) {
                            Text(
                                text = "Nothing in this filter — everything looks good!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                            )
                        } else {
                            indexedFiltered.forEach { (origIdx, entry) ->
                                ReviewTrackRow(
                                    entry = entry,
                                    onToggleInclude = {
                                        if (entry.matched == null) return@ReviewTrackRow
                                        reviewedTracks = currentReview.toMutableList().also { list ->
                                            list[origIdx] = entry.copy(included = !entry.included)
                                        }
                                    },
                                    onEdit = {
                                        manualQuery = listOf(entry.source.title, entry.source.artist)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" ")
                                        manualResults = emptyList()
                                        editingIndex = origIdx
                                    },
                                )
                            }
                        }
                    }

                    if (failed && status != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = status!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = ConfidenceRed,
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "$selectedCount of ${currentReview.size} tracks selected for import",
                        style = MaterialTheme.typography.labelSmall,
                        color = SpotifyGreen,
                    )
                }

                // ── SOURCE SELECTION (LINK OR EXPORTIFY CSV) ────────────────────
                else -> {
                    Text(
                        text = stringResource(R.string.spotify_import_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = status ?: when (mode) {
                            ImportSourceMode.LINK -> stringResource(
                                if (signedIn) R.string.spotify_import_description
                                else R.string.spotify_import_description_local,
                            )
                            ImportSourceMode.CSV -> "Pick an Exportify CSV file to match tracks, review every result, and fix mismatches."
                        },
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                        color = when {
                            status == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            failed -> ConfidenceRed
                            else -> SpotifyGreen
                        },
                        textAlign = TextAlign.Center,
                    )

                    // Mode toggle pills: Link | Exportify CSV
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(percent = 50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        listOf(
                            ImportSourceMode.LINK to "Playlist Link",
                            ImportSourceMode.CSV to "Exportify CSV",
                        ).forEach { (m, label) ->
                            val selected = mode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(if (selected) SpotifyGreen else Color.Transparent)
                                    .clickable(enabled = !working) {
                                        mode = m
                                        status = null
                                        failed = false
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    when (mode) {
                        ImportSourceMode.LINK -> {
                            PillTextField(
                                value = link,
                                onValueChange = {
                                    link = it
                                    if (failed) {
                                        status = null
                                        failed = false
                                    }
                                },
                                placeholder = stringResource(R.string.spotify_import_hint),
                                enabled = !working,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { if (link.isNotBlank() && !working) startMatching() }),
                            )
                        }
                        ImportSourceMode.CSV -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        width = 1.dp,
                                        color = if (csvTracks != null) SpotifyGreen else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable(enabled = !working) {
                                        csvPicker.launch(
                                            arrayOf(
                                                "text/csv",
                                                "text/comma-separated-values",
                                                "application/csv",
                                                "text/plain",
                                                "*/*",
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(SpotifyGreen.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.UploadFile,
                                        contentDescription = null,
                                        tint = SpotifyGreen,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = csvFileName ?: "Select Exportify CSV file",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = csvTracks?.let { "${it.size} tracks parsed · Tap to change file" }
                                            ?: "Export from exportify.net and pick the .csv here",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (csvTracks != null) {
                                Spacer(Modifier.height(10.dp))
                                PillTextField(
                                    value = csvPlaylistTitle,
                                    onValueChange = { csvPlaylistTitle = it },
                                    placeholder = "Playlist name",
                                    enabled = !working,
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.spotify_import_language_preference),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IMPORT_LANGUAGES.forEach { lang ->
                            val selected = lang == selectedLanguage
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(if (selected) SpotifyGreen else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable(enabled = !working) { selectedLanguage = lang }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = lang,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                    color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (selectedLanguage == "Manual / Other") {
                        Spacer(Modifier.height(8.dp))
                        PillTextField(
                            value = customLanguageInput,
                            onValueChange = { customLanguageInput = it },
                            placeholder = stringResource(R.string.spotify_import_language_hint),
                            enabled = !working,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                        )
                    }
                    if (signedIn) {
                        Text(
                            text = stringResource(R.string.who_can_see_it),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PlaylistPrivacy.entries.forEach { option ->
                                val selected = option == privacy
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(if (selected) SpotifyGreen else MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable(enabled = !working) { privacy = option }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AlertRule()
        when {
            currentReview != null && activeEditIdx != null -> {
                AlertAction(
                    label = "Back to review",
                    emphasised = false,
                    onClick = {
                        editingIndex = null
                        manualResults = emptyList()
                    },
                )
            }
            currentReview != null -> {
                val approvedCount = currentReview.count { it.included && it.matched != null }
                AlertAction(
                    label = "Import $approvedCount tracks",
                    emphasised = true,
                    onClick = ::commitImport,
                    enabled = approvedCount > 0,
                )
                AlertRule()
                AlertAction(
                    label = stringResource(R.string.cancel),
                    emphasised = false,
                    onClick = onDismiss,
                )
            }
            else -> {
                val readyToMatch = when (mode) {
                    ImportSourceMode.LINK -> link.isNotBlank()
                    ImportSourceMode.CSV -> csvTracks != null
                }
                AlertAction(
                    label = "Match & Review",
                    emphasised = true,
                    onClick = ::startMatching,
                    enabled = readyToMatch && !working,
                )
                AlertRule()
                AlertAction(
                    label = stringResource(R.string.cancel),
                    emphasised = false,
                    onClick = onDismiss,
                    enabled = !working,
                )
            }
        }
    }
}

@Composable
private fun ReviewTrackRow(
    entry: SpotifyReviewedTrack,
    onToggleInclude: () -> Unit,
    onEdit: () -> Unit,
) {
    val (badgeLabel, badgeColor) = when (entry.confidence) {
        SpotifyMatchConfidence.EXACT -> "Exact" to SpotifyGreen
        SpotifyMatchConfidence.HIGH -> "Good" to SpotifyGreen.copy(alpha = 0.85f)
        SpotifyMatchConfidence.LOW -> "Check" to ConfidenceAmber
        SpotifyMatchConfidence.NONE -> "Missing" to ConfidenceRed
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (entry.included) 0.9f else 0.45f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Approval checkbox
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (entry.included && entry.matched != null) SpotifyGreen else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = when {
                        entry.matched == null -> MaterialTheme.colorScheme.outline
                        entry.included -> SpotifyGreen
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    shape = CircleShape,
                )
                .clickable(enabled = entry.matched != null, onClick = onToggleInclude),
            contentAlignment = Alignment.Center,
        ) {
            if (entry.included && entry.matched != null) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
            }
        }

        CandidateThumb(entry.matched?.thumbnailUrl)

        Column(Modifier.weight(1f)) {
            Text(
                text = entry.matched?.title ?: entry.source.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.matched?.let { m ->
                    listOfNotNull(m.artist, m.durationText).joinToString(" · ")
                } ?: "Spotify: ${entry.source.artist}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val matched = entry.matched
            if (matched != null && !matched.title.equals(entry.source.title, ignoreCase = true)) {
                Text(
                    text = "from: ${entry.source.title}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(badgeColor.copy(alpha = 0.18f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = badgeColor,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Change match", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                Text(
                    text = if (entry.matched == null) "Search" else "Change",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun CandidateThumb(url: String?) {
    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(6.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF2A2A2A)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(0xFFB3B3B3), modifier = Modifier.size(18.dp))
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${if (sec < 10) "0" else ""}$sec"
}
