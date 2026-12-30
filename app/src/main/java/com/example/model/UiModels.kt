package com.example.model

import com.example.data.local.CampaignStatus
import com.example.data.local.SendMode
import com.example.data.local.SmsDeliveryStatus

enum class MainTab {
    COMPOSE,
    CONTACTS,
    TEMPLATES,
    HISTORY,
}

data class ContactRecipient(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val typeLabel: String = "Mobile",
    val isManual: Boolean = false,
)

data class DispatchLogItem(
    val logId: Long,
    val recipientName: String,
    val phoneNumber: String,
    val resolvedMessage: String,
    val status: SmsDeliveryStatus = SmsDeliveryStatus.QUEUED,
    val errorDetail: String? = null,
)

data class ActiveDispatchState(
    val campaignId: Long,
    val mode: SendMode,
    val delaySeconds: Int,
    val status: CampaignStatus,
    val items: List<DispatchLogItem>,
    val currentIndex: Int = -1,
    val nextSendCountdownSeconds: Int = 0,
    val isVisibleFullScreen: Boolean = true,
) {
    val totalCount: Int get() = items.size
    val sentCount: Int get() = items.count { it.status == SmsDeliveryStatus.SENT || it.status == SmsDeliveryStatus.DELIVERED }
    val deliveredCount: Int get() = items.count { it.status == SmsDeliveryStatus.DELIVERED }
    val failedCount: Int get() = items.count { it.status == SmsDeliveryStatus.FAILED }
    val cancelledCount: Int get() = items.count { it.status == SmsDeliveryStatus.CANCELLED }
    val processedCount: Int
        get() = items.count {
            it.status == SmsDeliveryStatus.SENT ||
                it.status == SmsDeliveryStatus.DELIVERED ||
                it.status == SmsDeliveryStatus.FAILED ||
                it.status == SmsDeliveryStatus.CANCELLED
        }
    val progressFraction: Float
        get() = if (totalCount == 0) 0f else processedCount.toFloat() / totalCount.toFloat()
    val currentItem: DispatchLogItem?
        get() = items.getOrNull(currentIndex)
    val isFinished: Boolean
        get() = status == CampaignStatus.COMPLETED || status == CampaignStatus.CANCELLED
}
