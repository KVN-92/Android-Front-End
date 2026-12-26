package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.ChangelogGroup
import com.kvn92.androidfrontend.core.system.ChangelogSection
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import kotlinx.coroutines.flow.SharedFlow

private sealed interface WhatsNewRow {
    data class Header(val title: String, val color: Color) : WhatsNewRow
    data class Bullet(val text: String, val dotColor: Color) : WhatsNewRow
}

/**
 * Full-screen release-notes page displaying categorized notes from bundled `CHANGELOG.md`.
 * Supports smooth D-pad / right-stick vertical scrolling via [scrollEvents].
 */
@Composable
fun WhatsNewDialog(
    section: ChangelogSection,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    scrollEvents: SharedFlow<Int>? = null
) {
    BackHandler(onBack = onDismiss)

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val pageBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardBg = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.86f)
    val listState = rememberLazyListState()

    val displayItems = remember(section, accent) {
        val groups = section.groups.ifEmpty {
            if (section.bullets.isEmpty()) emptyList() else listOf(ChangelogGroup(null, section.bullets))
        }
        buildList {
            groups.forEach { group ->
                val groupColor = categoryColor(group.heading, accent)
                if (!group.heading.isNullOrBlank()) {
                    add(WhatsNewRow.Header(title = group.heading.uppercase(), color = groupColor))
                }
                group.bullets.forEach { bullet ->
                    add(WhatsNewRow.Bullet(text = bullet, dotColor = groupColor))
                }
            }
        }
    }

    LaunchedEffect(scrollEvents, displayItems.size) {
        scrollEvents?.collect { delta ->
            val maxIdx = (displayItems.size - 1).coerceAtLeast(0)
            val target = (listState.firstVisibleItemIndex + delta).coerceIn(0, maxIdx)
            listState.animateScrollToItem(target)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("whats_new_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StylizedPageTitle(
            title = "What's New",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .background(accent.copy(alpha = 0.18f))
                            .border(1.dp, accent.copy(alpha = 0.65f), ConsolePlateShapes.Chip)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = section.versionTag,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = accent
                        )
                    }
                    section.dateText?.let { date ->
                        Text(
                            text = date,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily
                            ),
                            color = LauncherColors.TextMuted
                        )
                    }
                    ConsoleActionPillButton(
                        label = "Got It",
                        accentColor = accent,
                        primary = true,
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("whats_new_got_it_button")
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp, end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(displayItems) { idx, item ->
                    when (item) {
                        is WhatsNewRow.Header -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (idx == 0) 2.dp else 10.dp, bottom = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = item.color
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    item.color.copy(alpha = 0.65f),
                                                    item.color.copy(alpha = 0.12f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                            }
                        }
                        is WhatsNewRow.Bullet -> {
                            val formatted = remember(item.text, accent) {
                                formatChangelogBullet(item.text, accent)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ConsolePlateShapes.Control)
                                    .background(cardBg)
                                    .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 7.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(item.dotColor)
                                )
                                Text(
                                    text = formatted,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                    color = LauncherColors.TextPrimary
                                )
                            }
                        }
                    }
                }
            }
            ConsoleLazyColumnScrollbar(
                state = listState,
                accentColor = accent,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerLegendBar(
                items = listOf(
                    "▲▼" to "Scroll",
                    "A" to "Got It",
                    "B" to "Back"
                )
            )
            ConsoleActionPillButton(
                label = "Close Release Notes",
                accentColor = accent,
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            )
        }
    }
}

private fun categoryColor(heading: String?, accent: Color): Color = when (heading?.trim()?.lowercase()) {
    "added" -> LauncherColors.StatusGreen
    "improved", "changed" -> accent
    "fixed" -> LauncherColors.AccentAmber
    "removed" -> LauncherColors.StatusRed
    else -> accent
}

private val INLINE_MARKDOWN_REGEX = Regex("""\*\*([^*]+)\*\*|`([^`]+)`|\*([^*]+)\*""")

private fun formatChangelogBullet(text: String, accentColor: Color): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in INLINE_MARKDOWN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val boldText = match.groups[1]?.value
        val codeText = match.groups[2]?.value
        val italicText = match.groups[3]?.value
        when {
            boldText != null -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White))
                append(boldText)
                pop()
            }
            codeText != null -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                )
                append(codeText)
                pop()
            }
            italicText != null -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = LauncherColors.TextSecondary))
                append(italicText)
                pop()
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}
