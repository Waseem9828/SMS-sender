package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MessageTemplateEntity
import com.example.data.local.SendMode
import com.example.data.sms.SmsUtils

@Composable
fun ConfirmSendDialog(
    mode: SendMode,
    recipientCount: Int,
    duplicateRemovedCount: Int,
    delaySeconds: Int,
    estimatedSeconds: Int,
    messagePreview: String,
    segmentCount: Int,
    hasTelephony: Boolean,
    hasSmsPermission: Boolean,
    onConfirm: () -> Unit,
    onOpenDefaultSmsApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (mode == SendMode.ONE_BY_ONE) Icons.Rounded.ScheduleSend else Icons.Rounded.Bolt,
                contentDescription = null,
                tint = if (mode == SendMode.ONE_BY_ONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = if (mode == SendMode.ONE_BY_ONE) {
                    stringResource(R.string.confirm_send_title_queue)
                } else {
                    stringResource(R.string.confirm_send_title_bulk)
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SummaryLine("Recipients", "$recipientCount contact(s)")
                        if (duplicateRemovedCount > 0) {
                            SummaryLine("Duplicates skipped", "$duplicateRemovedCount")
                        }
                        SummaryLine(
                            "Mode",
                            if (mode == SendMode.ONE_BY_ONE) "One-by-One (${delaySeconds}s gap)" else "Bulk (1-Click)",
                        )
                        if (mode == SendMode.ONE_BY_ONE && estimatedSeconds > 0) {
                            SummaryLine("Est. duration", SmsUtils.formatDuration(estimatedSeconds))
                        }
                        SummaryLine("SMS parts", "$segmentCount per recipient (${segmentCount * recipientCount} total)")
                    }
                }

                if (messagePreview.isNotBlank()) {
                    Text(
                        text = "Preview: \"$messagePreview\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!hasTelephony || !hasSmsPermission) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Warning",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (!hasSmsPermission) {
                                    "You'll be prompted for SMS permission before sending."
                                } else {
                                    stringResource(R.string.no_telephony_warning)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == SendMode.ONE_BY_ONE) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                ),
                modifier = Modifier.testTag("confirm_send_button"),
            ) {
                Text(stringResource(R.string.confirm_send_button, recipientCount))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenDefaultSmsApp()
                    },
                    modifier = Modifier.testTag("open_default_sms_fallback_button"),
                ) {
                    Text("SMS App")
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    )
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun AddManualRecipientDialog(
    onAdd: (name: String, phone: String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.manual_add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.manual_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_name_input"),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.manual_phone_label)) },
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(stringResource(R.string.manual_phone_error)) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_phone_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ok = onAdd(name, phone)
                    if (ok) onDismiss() else showError = true
                },
                modifier = Modifier.testTag("manual_add_confirm_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun PasteBulkNumbersDialog(
    onImport: (String) -> Int,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.paste_list_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.paste_list_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorMsg = null
                    },
                    minLines = 4,
                    maxLines = 7,
                    placeholder = { Text("Aarav, +919876543210\n+919812345678") },
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_numbers_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val added = onImport(input)
                    if (added > 0) onDismiss() else errorMsg = "No valid phone numbers found."
                },
                modifier = Modifier.testTag("paste_numbers_confirm_button"),
            ) {
                Text(stringResource(R.string.paste_import_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun TemplateEditorDialog(
    existing: MessageTemplateEntity?,
    onSave: (id: Long, title: String, body: String, category: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "General") }
    var body by remember(existing) { mutableStateOf(existing?.body.orEmpty()) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) stringResource(R.string.template_new_title)
                else stringResource(R.string.template_edit_title)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.template_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("template_title_input"),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(stringResource(R.string.template_category_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = {
                        body = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.template_body_label)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("template_body_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val sep = if (body.isEmpty() || body.endsWith(" ")) "" else " "
                        body = "$body$sep{name} "
                    }) {
                        Text("+ {name}", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = {
                        val sep = if (body.isEmpty() || body.endsWith(" ")) "" else " "
                        body = "$body$sep{phone} "
                    }) {
                        Text("+ {phone}", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (showError) {
                    Text(
                        text = "Enter both a title and message body.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank() || body.isBlank()) {
                        showError = true
                    } else {
                        onSave(existing?.id ?: 0L, title, body, category)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("template_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun SmsPermissionHelpDialog(
    isAppOpsBlocked: Boolean,
    onOpenAppSettings: () -> Unit,
    onTryPromptAgain: () -> Unit,
    onOpenDefaultSmsApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = stringResource(R.string.perm_sms_help_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAppOpsBlocked) {
                        stringResource(R.string.perm_sms_appops_body)
                    } else {
                        stringResource(R.string.perm_sms_help_intro)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.perm_sms_help_step_1),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.perm_sms_help_step_2),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.perm_sms_help_step_3),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.perm_sms_help_step_4),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onTryPromptAgain()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sms_help_try_again_button"),
                ) {
                    Text(stringResource(R.string.action_try_prompt_again))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onOpenAppSettings()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                ),
                modifier = Modifier.testTag("sms_help_open_settings_button"),
            ) {
                Text(stringResource(R.string.action_open_app_settings))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenDefaultSmsApp()
                    },
                    modifier = Modifier.testTag("sms_help_use_sms_app_button"),
                ) {
                    Text("SMS App")
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        },
    )
}
