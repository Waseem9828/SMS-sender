package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.SendMode
import com.example.data.sms.SmsUtils
import com.example.ui.PulseSmsUiState

private val DELAY_PRESETS = listOf(1, 2, 3, 5, 10, 30)

@Composable
fun ComposeScreen(
    uiState: PulseSmsUiState,
    onSelectMode: (SendMode) -> Unit,
    onMessageChanged: (String) -> Unit,
    onInsertVariable: (String) -> Unit,
    onDelayChanged: (Int) -> Unit,
    onSkipDuplicatesChanged: (Boolean) -> Unit,
    onOpenContacts: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenManualAdd: () -> Unit,
    onOpenPasteBulk: () -> Unit,
    onSelectAllContacts: () -> Unit,
    onClearSelection: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onOpenSmsSettings: () -> Unit,
    onStartSendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedRecipients = uiState.selectedRecipients
    val firstRecipient = selectedRecipients.firstOrNull()
    val previewText = remember(uiState.messageBody, firstRecipient) {
        if (uiState.messageBody.isBlank()) ""
        else if (firstRecipient != null) SmsUtils.resolveTemplate(uiState.messageBody, firstRecipient)
        else uiState.messageBody
            .replace("{name}", "Aarav", ignoreCase = true)
            .replace("{phone}", "+91 98765 43210", ignoreCase = true)
    }
    val segmentInfo = remember(previewText) { SmsUtils.calculateSmsSegments(previewText) }
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero atmospheric banner header
            ComposeHeroBanner(
                hasSmsPermission = uiState.hasSmsPermission,
                hasTelephonyHardware = uiState.hasTelephonyHardware,
                selectedCount = selectedRecipients.size,
                onRequestSmsPermission = onRequestSmsPermission,
            )

            // Actionable SMS permission card when missing or blocked by Restricted Settings / AppOps
            AnimatedVisibility(visible = !uiState.hasSmsPermission || uiState.smsPermissionAppOpsBlocked) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sms_permission_banner_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.perm_sms_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = if (uiState.smsPermissionAppOpsBlocked) {
                                stringResource(R.string.perm_sms_appops_body)
                            } else {
                                stringResource(R.string.perm_sms_card_body)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onRequestSmsPermission,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("compose_grant_sms_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.perm_sms_missing),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenSmsSettings,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("compose_open_sms_settings_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.perm_sms_settings_button),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Mode switcher: One-by-One vs One-Click Bulk
            ModeSelectorCard(
                mode = uiState.sendMode,
                onSelectMode = onSelectMode,
            )

            // Recipients summary card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.recipients_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (selectedRecipients.isEmpty()) {
                                    stringResource(R.string.recipients_none)
                                } else {
                                    val dupNote = if (uiState.duplicateCountRemoved > 0) {
                                        " • ${uiState.duplicateCountRemoved} dup skipped"
                                    } else ""
                                    "${selectedRecipients.size} selected$dupNote"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selectedRecipients.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                        if (selectedRecipients.isNotEmpty()) {
                            TextButton(
                                onClick = onClearSelection,
                                modifier = Modifier.testTag("compose_clear_recipients_button"),
                            ) {
                                Text(stringResource(R.string.action_clear))
                            }
                        } else if (uiState.allContacts.isNotEmpty()) {
                            TextButton(
                                onClick = onSelectAllContacts,
                                modifier = Modifier.testTag("compose_select_all_button"),
                            ) {
                                Text("Select All (${uiState.allContacts.size})")
                            }
                        }
                    }

                    // Preview pills of selected contacts
                    if (selectedRecipients.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            selectedRecipients.take(6).forEach { person ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = person.name.firstOrNull()?.uppercaseChar()?.toString() ?: "#",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                        Text(
                                            text = person.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (selectedRecipients.size > 6) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "+${selectedRecipients.size - 6} more",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Action buttons row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenContacts,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("compose_pick_contacts_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GroupAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Contacts",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenManualAdd,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("compose_manual_add_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Add #",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenPasteBulk,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("compose_paste_bulk_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Paste",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Message composer card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.message_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${segmentInfo.charCount} ch • ${segmentInfo.segmentCount.coerceAtLeast(1)} SMS" +
                                if (segmentInfo.isUnicode) " • UNI" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    OutlinedTextField(
                        value = uiState.messageBody,
                        onValueChange = onMessageChanged,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.message_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        },
                        minLines = 4,
                        maxLines = 8,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("message_body_input"),
                    )

                    // Variable chips & templates button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SuggestionChip(
                            onClick = { onInsertVariable("{name}") },
                            label = {
                                Text(
                                    text = "+ {name}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            modifier = Modifier.testTag("insert_name_var_chip"),
                        )
                        SuggestionChip(
                            onClick = { onInsertVariable("{phone}") },
                            label = {
                                Text(
                                    text = "+ {phone}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            modifier = Modifier.testTag("insert_phone_var_chip"),
                        )
                        SuggestionChip(
                            onClick = onOpenTemplates,
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = "Templates",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            modifier = Modifier.testTag("open_templates_chip"),
                        )
                    }

                    // Live personalized preview bubble
                    AnimatedVisibility(visible = previewText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomEnd = 16.dp,
                                bottomStart = 4.dp,
                            ),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (firstRecipient != null) {
                                        "Preview for ${firstRecipient.name}"
                                    } else {
                                        "Sample preview"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = previewText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Delivery cadence card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (uiState.sendMode == SendMode.ONE_BY_ONE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.delay_label),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            if (uiState.estimatedTotalSeconds > 0) {
                                Text(
                                    text = "~${SmsUtils.formatDuration(uiState.estimatedTotalSeconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DELAY_PRESETS.forEach { sec ->
                                FilterChip(
                                    selected = uiState.delaySeconds == sec,
                                    onClick = { onDelayChanged(sec) },
                                    label = {
                                        Text(
                                            text = "${sec}s",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("delay_chip_${sec}s"),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.delay_helper),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.bulk_mode_notice),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Deduplicate switch row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onSkipDuplicatesChanged(!uiState.skipDuplicates) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.dedupe_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = uiState.skipDuplicates,
                            onCheckedChange = onSkipDuplicatesChanged,
                            modifier = Modifier.testTag("skip_duplicates_switch"),
                        )
                    }
                }
            }

            // Primary Send CTA
            val isQueue = uiState.sendMode == SendMode.ONE_BY_ONE
            val count = selectedRecipients.size
            val ctaLabel = when {
                count == 0 -> stringResource(R.string.cta_select_recipients)
                isQueue -> stringResource(R.string.cta_start_queue, count)
                else -> stringResource(R.string.cta_send_bulk, count)
            }
            Button(
                onClick = if (count == 0) onOpenContacts else onStartSendClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("primary_send_button"),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isQueue || count == 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                ),
            ) {
                Icon(
                    imageVector = when {
                        count == 0 -> Icons.Rounded.GroupAdd
                        isQueue -> Icons.AutoMirrored.Rounded.Send
                        else -> Icons.Rounded.Bolt
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (!uiState.hasTelephonyHardware) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "No SIM",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.no_telephony_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ComposeHeroBanner(
    hasSmsPermission: Boolean,
    hasTelephonyHardware: Boolean,
    selectedCount: Int,
    onRequestSmsPermission: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_sms_header)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(MaterialTheme.shapes.extraLarge),
    ) {
        AsyncImage(
            model = R.drawable.img_sms_header,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xD9053533),
                            Color(0x99074A47),
                            Color(0x550B6E69),
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.compose_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // SMS Permission status pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (hasSmsPermission) {
                        Color.White.copy(alpha = 0.2f)
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = !hasSmsPermission, onClick = onRequestSmsPermission)
                        .testTag("sms_permission_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (hasSmsPermission) Icons.Rounded.CheckCircle else Icons.Rounded.Security,
                            contentDescription = "SMS permission status",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (hasSmsPermission) {
                                stringResource(R.string.perm_sms_ready)
                            } else {
                                stringResource(R.string.perm_sms_missing)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = "$selectedCount SELECTED",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (!hasTelephonyHardware) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0x66FF9966),
                    ) {
                        Text(
                            text = "NO SIM",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSelectorCard(
    mode: SendMode,
    onSelectMode: (SendMode) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ModeSegment(
                selected = mode == SendMode.ONE_BY_ONE,
                title = stringResource(R.string.mode_one_by_one),
                subtitle = "Timed queue",
                icon = Icons.Rounded.ScheduleSend,
                selectedContainer = MaterialTheme.colorScheme.primary,
                selectedContent = MaterialTheme.colorScheme.onPrimary,
                onClick = { onSelectMode(SendMode.ONE_BY_ONE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_one_by_one_button"),
            )
            ModeSegment(
                selected = mode == SendMode.ONE_CLICK_BULK,
                title = stringResource(R.string.mode_bulk),
                subtitle = "Send all at once",
                icon = Icons.Rounded.Bolt,
                selectedContainer = MaterialTheme.colorScheme.secondary,
                selectedContent = MaterialTheme.colorScheme.onSecondary,
                onClick = { onSelectMode(SendMode.ONE_CLICK_BULK) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_bulk_button"),
            )
        }
    }
}

@Composable
private fun ModeSegment(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selectedContainer: Color,
    selectedContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) selectedContainer else Color.Transparent,
        label = "mode_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) selectedContent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "mode_fg",
    )

    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = if (selected) 0.85f else 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
