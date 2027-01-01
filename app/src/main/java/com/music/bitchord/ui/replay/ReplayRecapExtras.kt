package com.music.bitchord.ui.replay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.stats.ArtistRediscovery
import com.music.bitchord.data.stats.MonthlyRecapCard
import com.music.bitchord.data.stats.ReplaySummary
import com.music.bitchord.ui.components.PAGE_GUTTER
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RecapGreen = Color(0xFF1ED760)
private val HeatLevelsDark = listOf(
    Color(0xFF222226),
    Color(0xFF0E4429),
    Color(0xFF006D32),
    Color(0xFF169C46),
    Color(0xFF1ED760),
)
private val HeatLevelsLight = listOf(
    Color(0xFFE6E8EB),
    Color(0xFF9BE9A8),
    Color(0xFF40C463),
    Color(0xFF30A14E),
    Color(0xFF169C46),
)

/** Consecutive-day listening streaks, styled with Dizoxify/Spotify green. */
@Composable
internal fun RecapStreaksSection(summary: ReplaySummary, dark: Boolean) {
    val textColor = if (dark) Color.White else Color.Black
    val subColor = textColor.copy(alpha = 0.6f)
    val cardBg = textColor.copy(alpha = 0.08f)

    Column(Modifier.padding(horizontal = PAGE_GUTTER + 4.dp)) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = RecapGreen,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = "Listening streaks",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.W800,
                color = textColor,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StreakTile(
                value = "${summary.currentStreakDays}",
                unit = if (summary.currentStreakDays == 1) "day" else "days",
                label = "CURRENT",
                accent = summary.currentStreakDays > 0,
                textColor = textColor,
                subColor = subColor,
                bg = cardBg,
                modifier = Modifier.weight(1f),
            )
            StreakTile(
                value = "${summary.longestStreakDays}",
                unit = if (summary.longestStreakDays == 1) "day" else "days",
                label = "LONGEST",
                accent = false,
                textColor = textColor,
                subColor = subColor,
                bg = cardBg,
                modifier = Modifier.weight(1f),
            )
            StreakTile(
                value = "${summary.activeDaysCount}",
                unit = "days",
                label = "ACTIVE",
                accent = false,
                textColor = textColor,
                subColor = subColor,
                bg = cardBg,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StreakTile(
    value: String,
    unit: String,
    label: String,
    accent: Boolean,
    textColor: Color,
    subColor: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (accent) RecapGreen.copy(alpha = 0.16f) else bg)
            .border(
                width = if (accent) 1.dp else 0.dp,
                color = if (accent) RecapGreen.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.W800,
            color = if (accent) RecapGreen else textColor,
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall,
            color = subColor,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = subColor,
            letterSpacing = 1.sp,
        )
    }
}

/** GitHub/Spotify-style monthly calendar heatmap of listening intensity. */
@Composable
internal fun MonthlyHeatmapSection(summary: ReplaySummary, dark: Boolean) {
    val today = LocalDate.now()
    val month = YearMonth.from(today)
    val monthPrefix = month.toString()
    val monthDays = summary.dayListeningMs.filterKeys { it.startsWith(monthPrefix) }
    val maxMs = monthDays.values.maxOrNull()?.takeIf { it > 0L } ?: 1L
    val palette = if (dark) HeatLevelsDark else HeatLevelsLight
    val textColor = if (dark) Color.White else Color.Black
    val subColor = textColor.copy(alpha = 0.55f)
    val firstDayOffset = month.atDay(1).dayOfWeek.value - 1 // Monday = 0
    val daysInMonth = month.lengthOfMonth()
    val totalCells = firstDayOffset + daysInMonth
    val weeks = (totalCells + 6) / 7
    val monthLabel = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }

    Column(Modifier.padding(horizontal = PAGE_GUTTER + 4.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Calendar heatmap",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.W800,
                color = textColor,
            )
            Text(
                text = monthLabel,
                style = MaterialTheme.typography.labelMedium,
                color = RecapGreen,
            )
        }
        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(textColor.copy(alpha = 0.08f))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Weekday headers
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = subColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Calendar grid rows
            for (week in 0 until weeks) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (dow in 0 until 7) {
                        val cellIndex = week * 7 + dow
                        val dayNum = cellIndex - firstDayOffset + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val key = "$monthPrefix-%02d".format(Locale.ROOT, dayNum)
                            val ms = monthDays[key] ?: 0L
                            val level = when {
                                ms <= 0L -> 0
                                ms < maxMs * 0.25 -> 1
                                ms < maxMs * 0.50 -> 2
                                ms < maxMs * 0.78 -> 3
                                else -> 4
                            }
                            val isToday = dayNum == today.dayOfMonth
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette[level])
                                    .then(
                                        if (isToday) Modifier.border(1.5.dp, textColor, RoundedCornerShape(6.dp))
                                        else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$dayNum",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (level >= 3 && dark) Color.Black else textColor.copy(alpha = if (ms > 0L) 0.9f else 0.45f),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Less", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = subColor)
                Spacer(Modifier.width(6.dp))
                palette.forEach { color ->
                    Box(
                        Modifier
                            .padding(horizontal = 2.dp)
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text("More", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = subColor)
            }
        }
    }
}

/** "You played this artist again after X months" rediscovery cards. */
@Composable
internal fun RediscoveriesSection(
    rediscoveries: List<ArtistRediscovery>,
    dark: Boolean,
    onOpenArtist: (String?, String) -> Unit,
) {
    if (rediscoveries.isEmpty()) return
    val textColor = if (dark) Color.White else Color.Black
    val subColor = textColor.copy(alpha = 0.65f)

    Column(Modifier.padding(horizontal = PAGE_GUTTER + 4.dp)) {
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Rediscovered",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.W800,
            color = textColor,
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rediscoveries.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(textColor.copy(alpha = 0.08f))
                        .clickable { onOpenArtist(item.browseId, item.artistName) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (item.artworkUrl != null) {
                        AsyncImage(
                            model = item.artworkUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(46.dp).clip(CircleShape),
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(RecapGreen.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.artistName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = RecapGreen,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "You played ${item.artistName} again",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Back after ${item.gapMonths} months away",
                            style = MaterialTheme.typography.bodySmall,
                            color = subColor,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(RecapGreen.copy(alpha = 0.18f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${item.gapMonths}mo",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RecapGreen,
                        )
                    }
                }
            }
        }
    }
}

/** Detailed month-by-month recap card carousel. */
@Composable
internal fun MonthlyRecapCardsSection(cards: List<MonthlyRecapCard>, dark: Boolean) {
    if (cards.isEmpty()) return
    val context = LocalContext.current
    val textColor = if (dark) Color.White else Color.Black
    val subColor = textColor.copy(alpha = 0.6f)

    Column {
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Monthly recaps",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.W800,
            color = textColor,
            modifier = Modifier.padding(horizontal = PAGE_GUTTER + 4.dp),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER + 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(cards, key = { it.month.toString() }) { card ->
                val title = card.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
                    .replaceFirstChar { it.titlecase(Locale.getDefault()) }
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(textColor.copy(alpha = 0.09f))
                        .padding(14.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = RecapGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (card.topSongArt != null) {
                            AsyncImage(
                                model = card.topSongArt,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF282828)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = subColor, modifier = Modifier.size(22.dp))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = card.topSongTitle ?: "No top song",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = card.topSongArtist ?: card.topArtistName.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = subColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "${formatListening(context, card.totalMs)} · ${card.totalPlays} plays · ${card.activeDays} days",
                        style = MaterialTheme.typography.labelSmall,
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
