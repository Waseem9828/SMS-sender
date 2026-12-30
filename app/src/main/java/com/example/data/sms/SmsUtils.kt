package com.example.data.sms

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.model.ContactRecipient

data class SmsSegmentInfo(
    val charCount: Int,
    val segmentCount: Int,
    val remainingInSegment: Int,
    val isUnicode: Boolean,
)

object SmsUtils {
    private val GSM_BASIC = (
        "@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?" +
            "¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"
        ).toSet()
    private val GSM_EXTENDED = setOf('^', '{', '}', '\\', '[', '~', ']', '|', '€')

    fun normalizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        val hasLeadingPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        return if (hasLeadingPlus && digits.isNotEmpty()) "+$digits" else digits
    }

    fun isValidPhoneNumber(raw: String): Boolean {
        val digits = raw.count { it.isDigit() }
        return digits in 5..18
    }

    fun resolveTemplate(template: String, recipient: ContactRecipient): String {
        val firstName = recipient.name.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        return template
            .replace("{name}", recipient.name, ignoreCase = true)
            .replace("{first_name}", firstName.ifBlank { recipient.name }, ignoreCase = true)
            .replace("{phone}", recipient.phoneNumber, ignoreCase = true)
    }

    fun calculateSmsSegments(text: String): SmsSegmentInfo {
        if (text.isEmpty()) {
            return SmsSegmentInfo(charCount = 0, segmentCount = 0, remainingInSegment = 160, isUnicode = false)
        }
        var isUnicode = false
        var gsmLength = 0
        for (ch in text) {
            if (ch in GSM_BASIC) {
                gsmLength += 1
            } else if (ch in GSM_EXTENDED) {
                gsmLength += 2
            } else {
                isUnicode = true
                break
            }
        }
        return if (isUnicode) {
            val len = text.length
            val segments = if (len <= 70) 1 else ((len - 1) / 67) + 1
            val capacity = if (segments == 1) 70 else segments * 67
            SmsSegmentInfo(len, segments, capacity - len, true)
        } else {
            val segments = if (gsmLength <= 160) 1 else ((gsmLength - 1) / 153) + 1
            val capacity = if (segments == 1) 160 else segments * 153
            SmsSegmentInfo(gsmLength, segments, capacity - gsmLength, false)
        }
    }

    fun parseBulkNumbers(input: String): List<ContactRecipient> {
        val lines = input.split(Regex("[\r\n;]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val parsed = mutableListOf<ContactRecipient>()
        var idx = 0
        for (line in lines) {
            if (line.contains(",")) {
                val parts = line.split(",").map { it.trim() }.filter { it.isNotBlank() }
                if (parts.size == 2 && !isValidPhoneNumber(parts[0]) && isValidPhoneNumber(parts[1])) {
                    val norm = normalizePhoneNumber(parts[1])
                    parsed.add(
                        ContactRecipient(
                            id = "manual_${System.nanoTime()}_${idx++}",
                            name = parts[0],
                            phoneNumber = parts[1],
                            normalizedNumber = norm,
                            typeLabel = "Manual",
                            isManual = true,
                        )
                    )
                } else {
                    for (part in parts) {
                        if (isValidPhoneNumber(part)) {
                            val norm = normalizePhoneNumber(part)
                            parsed.add(
                                ContactRecipient(
                                    id = "manual_${System.nanoTime()}_${idx++}",
                                    name = part,
                                    phoneNumber = part,
                                    normalizedNumber = norm,
                                    typeLabel = "Manual",
                                    isManual = true,
                                )
                            )
                        }
                    }
                }
            } else {
                val tokens = line.split(Regex("\\s{2,}")).map { it.trim() }.filter { it.isNotBlank() }
                if (tokens.size >= 2 && isValidPhoneNumber(tokens.last())) {
                    val number = tokens.last()
                    val name = tokens.dropLast(1).joinToString(" ")
                    val norm = normalizePhoneNumber(number)
                    parsed.add(
                        ContactRecipient(
                            id = "manual_${System.nanoTime()}_${idx++}",
                            name = name,
                            phoneNumber = number,
                            normalizedNumber = norm,
                            typeLabel = "Manual",
                            isManual = true,
                        )
                    )
                } else if (isValidPhoneNumber(line)) {
                    val norm = normalizePhoneNumber(line)
                    parsed.add(
                        ContactRecipient(
                            id = "manual_${System.nanoTime()}_${idx++}",
                            name = line,
                            phoneNumber = line,
                            normalizedNumber = norm,
                            typeLabel = "Manual",
                            isManual = true,
                        )
                    )
                }
            }
        }
        return parsed.distinctBy { it.normalizedNumber }
    }

    fun formatDuration(totalSeconds: Int): String {
        if (totalSeconds < 60) return "${totalSeconds}s"
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return if (seconds == 0) "${minutes}m" else "${minutes}m ${seconds}s"
    }

    fun openInDefaultSmsApp(context: Context, phoneNumbers: List<String>, messageBody: String): Boolean {
        if (phoneNumbers.isEmpty()) return false
        val recipients = phoneNumbers.joinToString(";")
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${Uri.encode(recipients)}")
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppSettings(context: Context): Boolean {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            val fallback = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(fallback)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
