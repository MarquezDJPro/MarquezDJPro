package com.example.ui.sheets

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.model.BetaFeedbackEntry
import com.example.model.FeedbackCategory
import com.example.ui.components.HorizontalScrollWithArrows
import com.example.ui.components.LazyColumnScrollArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily

@Composable
fun FeedbackSheet(
    feedbackEntries: List<BetaFeedbackEntry>,
    deviceDiagnostics: String,
    onSubmitFeedback: (Int, FeedbackCategory, String) -> Unit,
    onClearHistory: () -> Unit,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var rating by rememberSaveable { mutableIntStateOf(5) }
    var category by rememberSaveable { mutableStateOf(FeedbackCategory.LAYOUT) }
    var message by rememberSaveable { mutableStateOf("") }
    val catScrollState = rememberScrollState()
    val reportListState = rememberLazyListState()

    val formattedReport = remember(rating, category, message, deviceDiagnostics) {
        buildString {
            appendLine("Marquez DJ Pro Beta Feedback (v${BuildConfig.VERSION_NAME})")
            appendLine("Rating: $rating/5 ★")
            appendLine("Category: ${category.label}")
            appendLine("Notes: ${message.ifBlank { "(No extra notes)" }}")
            appendLine("Diagnostics: $deviceDiagnostics")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .padding(10.dp)
            .testTag("beta_feedback_sheet"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "BETA TESTER FEEDBACK • v${BuildConfig.VERSION_NAME}",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = SpaceGroteskFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Report sound quality, layout collisions, stems, or feature ideas directly",
                    color = palette.warningAmber,
                    fontSize = 9.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StudioHardwareButton(
                label = "EXIT",
                tone = StudioTone.DANGER_RED,
                active = true,
                minHeight = 38.dp,
                fontSizeSp = 10,
                tag = "feedback_close_btn",
                onClick = onClose
            )
        }

        // Two-Column Console Body
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // LEFT PANE: Rating, Category, Notes & Submit / Email / Copy Actions
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (star in 1..5) {
                            val selected = star <= rating
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 30.dp, minHeight = 30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) palette.warningAmber.copy(alpha = 0.22f) else palette.surfaceElevated)
                                    .border(
                                        1.dp,
                                        if (selected) palette.warningAmber else palette.border,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable { rating = star }
                                    .testTag("feedback_star_$star")
                                    .semantics { contentDescription = "Rate $star out of 5 stars" },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (selected) "★" else "☆",
                                    color = if (selected) palette.warningAmber else palette.textSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalScrollWithArrows(
                        scrollState = catScrollState,
                        accentColor = palette.deckA,
                        tagPrefix = "fb_cats",
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp)
                    ) {
                        FeedbackCategory.entries.forEach { cat ->
                            val chosen = category == cat
                            StudioHardwareButton(
                                label = cat.label,
                                tone = if (chosen) StudioTone.PRIMARY_CYAN else StudioTone.GHOST,
                                active = chosen,
                                minHeight = 28.dp,
                                minWidth = 52.dp,
                                fontSizeSp = 8,
                                horizontalPadding = 6.dp,
                                tag = "feedback_cat_${cat.name.lowercase()}",
                                onClick = { category = cat }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    placeholder = {
                        Text(
                            text = "Tell us how audio quality, layout, or stems feel on your phone...",
                            fontSize = 10.sp
                        )
                    },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("feedback_message_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    StudioHardwareButton(
                        label = "SUBMIT FEEDBACK",
                        tone = StudioTone.PLAY_GREEN,
                        active = true,
                        minHeight = 38.dp,
                        fontSizeSp = 9,
                        tag = "feedback_submit_btn",
                        onClick = {
                            onSubmitFeedback(rating, category, message)
                            message = ""
                        },
                        modifier = Modifier.weight(1.2f)
                    )

                    StudioHardwareButton(
                        label = "COPY",
                        tone = StudioTone.TITANIUM,
                        minHeight = 38.dp,
                        fontSizeSp = 9,
                        tag = "feedback_copy_btn",
                        onClick = {
                            clipboard.setText(AnnotatedString(formattedReport))
                            onShowMessage("Beta feedback report copied to clipboard")
                        }
                    )

                    StudioHardwareButton(
                        label = "EMAIL DEV",
                        tone = StudioTone.PRIMARY_CYAN,
                        minHeight = 38.dp,
                        fontSizeSp = 9,
                        tag = "feedback_email_btn",
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:jezlynmarquez@gmail.com")
                                    putExtra(Intent.EXTRA_SUBJECT, "[Marquez DJ Pro Beta] ${category.label} ($rating★)")
                                    putExtra(Intent.EXTRA_TEXT, formattedReport)
                                }
                                context.startActivity(intent)
                            }.onFailure {
                                clipboard.setText(AnnotatedString(formattedReport))
                                onShowMessage("No email app found — report copied to clipboard")
                            }
                        }
                    )
                }
            }

            // RIGHT PANE: Device Diagnostics + Saved Tester Log with Up/Down Arrows
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "DEVICE DIAGNOSTICS",
                    color = palette.deckA,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Text(
                    text = deviceDiagnostics,
                    color = palette.textSecondary,
                    fontSize = 9.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SUBMITTED REPORTS (${feedbackEntries.size})",
                        color = palette.fxPurple,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    if (feedbackEntries.isNotEmpty()) {
                        Text(
                            text = "CLEAR",
                            color = palette.cueRed,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily,
                            modifier = Modifier
                                .clickable(onClick = onClearHistory)
                                .padding(horizontal = 4.dp)
                                .testTag("feedback_clear_btn")
                        )
                    }
                }

                if (feedbackEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No beta reports submitted yet.\nYour feedback shapes v${BuildConfig.APP_NUMERIC_VERSION} release!",
                            color = palette.textSecondary,
                            fontSize = 10.sp
                        )
                    }
                } else {
                    LazyColumnScrollArrows(
                        listState = reportListState,
                        accentColor = palette.fxPurple,
                        tagPrefix = "feedback_list",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LazyColumn(
                            state = reportListState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(feedbackEntries, key = { it.id }) { entry ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.surfaceElevated)
                                        .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = "${"★".repeat(entry.rating)} • ${entry.category.label}",
                                        color = palette.warningAmber,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                    Text(
                                        text = entry.message,
                                        color = palette.textPrimary,
                                        fontSize = 10.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
