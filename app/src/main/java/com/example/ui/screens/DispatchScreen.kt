package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CampaignStatus
import com.example.data.local.SendMode
import com.example.model.ActiveDispatchState
import com.example.ui.components.StatBadgeCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer

@Composable
fun DispatchScreen(
    dispatch: ActiveDispatchState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onMinimize: () -> Unit,
    onDone: (openHistory: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler {
        if (dispatch.isFinished) onDone(false) else onMinimize()
    }

    val animatedProgress by animateFloatAsState(
        targetValue = dispatch.progressFraction,
        animationSpec = tween(durationMillis = 320),
        label = "dispatch_progress",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = when {
        dispatch.status == CampaignStatus.PAUSED -> MaterialTheme.colorScheme.tertiary
        dispatch.mode == SendMode.ONE_CLICK_BULK -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (dispatch.mode == SendMode.ONE_BY_ONE) {
                            Icons.Rounded.ScheduleSend
                        } else {
                            Icons.Rounded.Bolt
                        },
                        contentDescription = null,
                        tint = activeColor,
                    )
                    Text(
                        text = if (dispatch.mode == SendMode.ONE_BY_ONE) {
                            stringResource(R.string.dispatch_title_queue)
                        } else {
                            stringResource(R.string.dispatch_title_bulk)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                IconButton(
                    onClick = { if (dispatch.isFinished) onDone(false) else onMinimize() },
                    modifier = Modifier.testTag("dispatch_minimize_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_minimize),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Radial progress gauge
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 14.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = activeColor,
                        startAngle = -90f,
                        sweepAngle = animatedProgress * 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${dispatch.processedCount}/${dispatch.totalCount}",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = MaterialTheme.typography.labelSmall.fontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = when (dispatch.status) {
                            CampaignStatus.RUNNING -> if (dispatch.nextSendCountdownSeconds > 0) {
                                stringResource(R.string.dispatch_next_in, dispatch.nextSendCountdownSeconds)
                            } else {
                                "Dispatching…"
                            }
                            CampaignStatus.PAUSED -> stringResource(R.string.dispatch_paused)
                            CampaignStatus.COMPLETED -> stringResource(R.string.dispatch_completed)
                            CampaignStatus.CANCELLED -> stringResource(R.string.dispatch_cancelled)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = activeColor,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Stats row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatBadgeCard(
                    label = stringResource(R.string.stat_sent),
                    value = dispatch.sentCount.toString(),
                    accentColor = StatusSuccess,
                    containerColor = StatusSuccessContainer.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
                StatBadgeCard(
                    label = stringResource(R.string.stat_delivered),
                    value = dispatch.deliveredCount.toString(),
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
                StatBadgeCard(
                    label = stringResource(R.string.stat_failed),
                    value = dispatch.failedCount.toString(),
                    accentColor = StatusError,
                    containerColor = StatusErrorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(12.dp))

            // Active recipient banner
            dispatch.currentItem?.takeIf { !dispatch.isFinished }?.let { active ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.dispatch_sending_now),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${active.recipientName} • ${active.phoneNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        StatusPill(status = active.status)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Live recipient log list
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(dispatch.items, key = { it.logId }) { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.recipientName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.phoneNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(status = item.status)
                            }
                            if (!item.errorDetail.isNullOrBlank()) {
                                Text(
                                    text = item.errorDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusError,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Controls bar
            if (dispatch.isFinished) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onDone(true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("dispatch_view_history_button"),
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_view_log))
                    }
                    Button(
                        onClick = { onDone(false) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("dispatch_done_button"),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_done))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (dispatch.status == CampaignStatus.PAUSED) {
                        Button(
                            onClick = onResume,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("dispatch_resume_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_resume))
                        }
                    } else {
                        OutlinedButton(
                            onClick = onPause,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("dispatch_pause_button"),
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_pause))
                        }
                    }
                    Button(
                        onClick = onStop,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("dispatch_stop_button"),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_stop))
                    }
                }
            }
        }
    }
}
