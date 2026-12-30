package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SendMode {
    ONE_BY_ONE,
    ONE_CLICK_BULK,
}

enum class CampaignStatus {
    RUNNING,
    PAUSED,
    COMPLETED,
    CANCELLED,
}

enum class SmsDeliveryStatus {
    QUEUED,
    SENDING,
    SENT,
    DELIVERED,
    FAILED,
    CANCELLED,
}

@Entity(tableName = "message_templates")
data class MessageTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val category: String = "General",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "campaigns")
data class CampaignEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageTemplate: String,
    val mode: String,
    val delaySeconds: Int,
    val totalCount: Int,
    val sentCount: Int = 0,
    val deliveredCount: Int = 0,
    val failedCount: Int = 0,
    val status: String = CampaignStatus.RUNNING.name,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)

@Entity(
    tableName = "sms_logs",
    foreignKeys = [
        ForeignKey(
            entity = CampaignEntity::class,
            parentColumns = ["id"],
            childColumns = ["campaignId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("campaignId")],
)
data class SmsLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val campaignId: Long,
    val recipientName: String,
    val phoneNumber: String,
    val resolvedMessage: String,
    val status: String = SmsDeliveryStatus.QUEUED.name,
    val errorDetail: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
