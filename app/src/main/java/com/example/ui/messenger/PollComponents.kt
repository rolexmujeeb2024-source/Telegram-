package com.example.ui.messenger

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.services.telegram.PollData
import com.example.services.telegram.PollDraft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TelegramBlue
import kotlin.math.roundToInt

@Composable
fun CreatePollDialog(
    strings: AFgramStrings,
    onSendPoll: (PollDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var isAnonymous by remember { mutableStateOf(true) }
    var isMultipleChoice by remember { mutableStateOf(false) }
    var isQuiz by remember { mutableStateOf(false) }
    var correctIndex by remember { mutableStateOf<Int?>(null) }
    var explanation by remember { mutableStateOf("") }

    val nonEmptyOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
    val canSend = question.isNotBlank() &&
        nonEmptyOptions.size >= 2 &&
        (!isQuiz || (correctIndex != null && options.getOrNull(correctIndex!!)?.isNotBlank() == true))

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .heightIn(max = 720.dp)
                .testTag("create_poll_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Poll,
                        contentDescription = null,
                        tint = TelegramBlue,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.createPollTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("create_poll_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.closeButtonDesc)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = question,
                        onValueChange = { if (it.length <= 255) question = it },
                        label = { Text(strings.pollQuestionLabel) },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("poll_question_input"),
                    )

                    Text(
                        text = strings.pollOptionsLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = TelegramBlue,
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (isQuiz) {
                        Text(
                            text = strings.pollSelectCorrectHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    options.forEachIndexed { idx, value ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isQuiz) {
                                RadioButton(
                                    selected = correctIndex == idx,
                                    onClick = { correctIndex = idx },
                                    modifier = Modifier.testTag("poll_quiz_correct_radio_$idx"),
                                )
                            }
                            OutlinedTextField(
                                value = value,
                                onValueChange = { next ->
                                    if (next.length <= 100) options[idx] = next
                                },
                                placeholder = { Text(String.format(strings.pollOptionHint, idx + 1)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("poll_option_input_$idx"),
                            )
                            if (options.size > 2) {
                                IconButton(
                                    onClick = {
                                        if (correctIndex == idx) {
                                            correctIndex = null
                                        } else if (correctIndex != null && correctIndex!! > idx) {
                                            correctIndex = correctIndex!! - 1
                                        }
                                        options.removeAt(idx)
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("poll_remove_option_$idx"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = strings.actionDelete,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (options.size < 10) {
                        OutlinedButton(
                            onClick = { options.add("") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("poll_add_option_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addOptionButton)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    PollSettingToggleRow(
                        label = strings.pollAnonymousToggle,
                        checked = isAnonymous,
                        testTag = "poll_anonymous_switch",
                        onCheckedChange = { isAnonymous = it },
                    )
                    PollSettingToggleRow(
                        label = strings.pollMultipleToggle,
                        checked = isMultipleChoice && !isQuiz,
                        enabled = !isQuiz,
                        testTag = "poll_multiple_switch",
                        onCheckedChange = { isMultipleChoice = it },
                    )
                    PollSettingToggleRow(
                        label = strings.pollQuizToggle,
                        checked = isQuiz,
                        testTag = "poll_quiz_switch",
                        onCheckedChange = { checked ->
                            isQuiz = checked
                            if (checked) {
                                isMultipleChoice = false
                                if (correctIndex == null) {
                                    val firstFilled = options.indexOfFirst { it.isNotBlank() }
                                    if (firstFilled >= 0) correctIndex = firstFilled
                                }
                            }
                        },
                    )

                    if (isQuiz) {
                        OutlinedTextField(
                            value = explanation,
                            onValueChange = { if (it.length <= 200) explanation = it },
                            label = { Text(strings.pollExplanationLabel) },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("poll_explanation_input"),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("poll_cancel_button"),
                    ) {
                        Text(strings.cancelButton)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val filtered = mutableListOf<String>()
                            var mappedCorrect: Int? = null
                            options.forEachIndexed { rawIdx, rawText ->
                                val t = rawText.trim()
                                if (t.isNotEmpty()) {
                                    if (rawIdx == correctIndex) {
                                        mappedCorrect = filtered.size
                                    }
                                    filtered.add(t)
                                }
                            }
                            onSendPoll(
                                PollDraft(
                                    question = question.trim(),
                                    options = filtered,
                                    isAnonymous = isAnonymous,
                                    isMultipleChoice = isMultipleChoice && !isQuiz,
                                    isQuiz = isQuiz,
                                    correctOptionIndex = if (isQuiz) mappedCorrect else null,
                                    solution = if (isQuiz && explanation.isNotBlank()) explanation.trim() else null,
                                ),
                            )
                            onDismiss()
                        },
                        enabled = canSend,
                        colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("poll_send_button"),
                    ) {
                        Text(strings.pollSendButton)
                    }
                }
            }
        }
    }
}

@Composable
private fun PollSettingToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = TelegramBlue),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
fun PollMessageCard(
    poll: PollData,
    isOutgoing: Boolean,
    strings: AFgramStrings,
    onVote: (List<ByteArray>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedMultiple = remember(poll.id, poll.options) {
        mutableStateListOf<String>().apply {
            poll.options.filter { it.isChosen }.forEach { add(it.optionHex) }
        }
    }

    val titleColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isOutgoing) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val showResults = poll.hasVoted || poll.isClosed
    val typeLabel = buildString {
        append(
            when {
                poll.isQuiz -> strings.pollQuizLabel
                !poll.isPublicVoters -> strings.pollAnonymousLabel
                else -> strings.mediaPoll
            },
        )
        if (poll.isClosed) {
            append(" • ")
            append(strings.pollClosedLabel)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("poll_card_${poll.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = poll.question,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = titleColor,
            )
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
            )
        }

        poll.options.forEachIndexed { idx, opt ->
            val pct = if (poll.totalVoters > 0) {
                ((opt.votersCount * 100f) / poll.totalVoters).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
            val barTarget = if (showResults && poll.totalVoters > 0) {
                (opt.votersCount.toFloat() / poll.totalVoters.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val animatedBar by animateFloatAsState(
                targetValue = barTarget,
                animationSpec = tween(durationMillis = 360),
                label = "pollBar_$idx",
            )

            val isWrongQuizChoice = poll.isQuiz && showResults && opt.isChosen && !opt.isCorrect
            val isRightQuizChoice = poll.isQuiz && showResults && opt.isCorrect
            val accentColor = when {
                isRightQuizChoice -> SuccessGreen
                isWrongQuizChoice -> MaterialTheme.colorScheme.error
                isOutgoing -> Color.White
                else -> TelegramBlue
            }
            val trackBg = if (isOutgoing) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer
            val fillBg = when {
                isRightQuizChoice -> SuccessGreen.copy(alpha = 0.28f)
                isWrongQuizChoice -> MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                isOutgoing -> Color.White.copy(alpha = 0.26f)
                else -> TelegramBlue.copy(alpha = 0.18f)
            }

            val isMultiSelected = selectedMultiple.contains(opt.optionHex)
            val clickable = !poll.isClosed && !(poll.isQuiz && poll.hasVoted)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(trackBg)
                    .border(
                        width = if (opt.isChosen || isRightQuizChoice || isMultiSelected) 1.2.dp else 0.dp,
                        color = if (opt.isChosen || isRightQuizChoice || isMultiSelected) accentColor else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable(enabled = clickable) {
                        if (poll.isMultipleChoice && !poll.hasVoted) {
                            if (isMultiSelected) {
                                selectedMultiple.remove(opt.optionHex)
                            } else {
                                selectedMultiple.add(opt.optionHex)
                            }
                        } else {
                            onVote(listOf(opt.optionBytes))
                        }
                    }
                    .testTag("poll_option_${poll.id}_$idx"),
            ) {
                if (showResults) {
                    Box(
                        modifier = Modifier
                            .matchParentSize(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedBar)
                                .background(fillBg),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showResults) {
                        Text(
                            text = "$pct%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.width(38.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (isMultiSelected || opt.isChosen) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = opt.text,
                            tint = if (isMultiSelected || opt.isChosen) accentColor else subColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = opt.text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (opt.isChosen) FontWeight.SemiBold else FontWeight.Normal,
                        color = titleColor,
                        modifier = Modifier.weight(1f),
                    )
                    if (showResults && (opt.isChosen || isRightQuizChoice)) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Multiple-choice vote submit button before voting
        if (poll.isMultipleChoice && !poll.hasVoted && !poll.isClosed && selectedMultiple.isNotEmpty()) {
            Button(
                onClick = {
                    val chosen = poll.options
                        .filter { selectedMultiple.contains(it.optionHex) }
                        .map { it.optionBytes }
                    if (chosen.isNotEmpty()) onVote(chosen)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isOutgoing) Color.White else TelegramBlue,
                    contentColor = if (isOutgoing) TelegramBlue else Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("poll_submit_multiple_${poll.id}"),
            ) {
                Text(strings.pollSendButton, fontWeight = FontWeight.SemiBold)
            }
        }

        // Quiz explanation card when revealed
        if (poll.isQuiz && showResults && !poll.solution.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isOutgoing) Color.Black.copy(alpha = 0.18f) else TelegramBlue.copy(alpha = 0.09f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = if (isOutgoing) Color.White else TelegramBlue,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = poll.solution,
                        style = MaterialTheme.typography.bodySmall,
                        color = titleColor,
                    )
                }
            }
        }

        // Footer: total votes + retract vote button for non-quiz open polls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (poll.totalVoters > 0) {
                    String.format(strings.pollVotesFormat, poll.totalVoters)
                } else {
                    strings.pollNoVotesYet
                },
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
                modifier = Modifier.weight(1f),
            )
            if (poll.hasVoted && !poll.isQuiz && !poll.isClosed) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onVote(emptyList()) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("poll_retract_${poll.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = strings.pollRetractVote,
                        tint = if (isOutgoing) Color.White else TelegramBlue,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = strings.pollRetractVote,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOutgoing) Color.White else TelegramBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
