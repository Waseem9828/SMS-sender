package com.example.data.repository

import com.example.data.local.CampaignDao
import com.example.data.local.CampaignEntity
import com.example.data.local.CampaignStatus
import com.example.data.local.MessageTemplateEntity
import com.example.data.local.SendMode
import com.example.data.local.SmsDeliveryStatus
import com.example.data.local.SmsLogEntity
import com.example.data.local.TemplateDao
import kotlinx.coroutines.flow.Flow

class SmsRepository(
    private val templateDao: TemplateDao,
    private val campaignDao: CampaignDao,
) {
    val templates: Flow<List<MessageTemplateEntity>> = templateDao.observeAll()
    val campaigns: Flow<List<CampaignEntity>> = campaignDao.observeCampaigns()
    val totalSentCount: Flow<Int> = campaignDao.observeTotalSentCount()
    val totalDeliveredCount: Flow<Int> = campaignDao.observeTotalDeliveredCount()
    val totalFailedCount: Flow<Int> = campaignDao.observeTotalFailedCount()

    suspend fun seedStarterTemplatesIfEmpty() {
        if (templateDao.count() > 0) return
        val now = System.currentTimeMillis()
        templateDao.insertAll(
            listOf(
                MessageTemplateEntity(
                    title = "Warm Greeting",
                    body = "Hi {name}, hope you're having a wonderful day! Just checking in — let me know if you need anything.",
                    category = "Personal",
                    createdAt = now - 4000,
                ),
                MessageTemplateEntity(
                    title = "Appointment Reminder",
                    body = "Hello {name}, friendly reminder about our upcoming appointment tomorrow. Reply to confirm or reschedule.",
                    category = "Reminder",
                    createdAt = now - 3000,
                ),
                MessageTemplateEntity(
                    title = "Festival Wishes",
                    body = "Dear {name}, wishing you and your family joy, health, and success this festive season!",
                    category = "Greeting",
                    createdAt = now - 2000,
                ),
                MessageTemplateEntity(
                    title = "Event Invite",
                    body = "Hi {name}, you're warmly invited to our meetup this weekend! Reach out if you'd like the location details.",
                    category = "Event",
                    createdAt = now - 1000,
                ),
            )
        )
    }

    suspend fun saveTemplate(template: MessageTemplateEntity): Long {
        return if (template.id == 0L) {
            templateDao.insert(template)
        } else {
            templateDao.update(template)
            template.id
        }
    }

    suspend fun deleteTemplate(template: MessageTemplateEntity) {
        templateDao.delete(template)
    }

    fun observeLogsForCampaign(campaignId: Long): Flow<List<SmsLogEntity>> =
        campaignDao.observeLogsForCampaign(campaignId)

    suspend fun createCampaignWithLogs(
        messageTemplate: String,
        mode: SendMode,
        delaySeconds: Int,
        entries: List<Triple<String, String, String>>,
    ): Pair<Long, List<Long>> {
        val campaignId = campaignDao.insertCampaign(
            CampaignEntity(
                messageTemplate = messageTemplate,
                mode = mode.name,
                delaySeconds = delaySeconds,
                totalCount = entries.size,
                status = CampaignStatus.RUNNING.name,
            )
        )
        val logs = entries.map { (name, phone, resolved) ->
            SmsLogEntity(
                campaignId = campaignId,
                recipientName = name,
                phoneNumber = phone,
                resolvedMessage = resolved,
                status = SmsDeliveryStatus.QUEUED.name,
            )
        }
        val logIds = campaignDao.insertLogs(logs)
        return campaignId to logIds
    }

    suspend fun updateLogStatus(
        campaignId: Long,
        logId: Long,
        status: SmsDeliveryStatus,
        errorDetail: String? = null,
    ) {
        campaignDao.updateLogStatus(logId, status.name, errorDetail)
        campaignDao.refreshCampaignCounters(campaignId)
    }

    suspend fun markCampaignStatus(campaignId: Long, status: CampaignStatus) {
        val completedAt = if (status == CampaignStatus.COMPLETED || status == CampaignStatus.CANCELLED) {
            System.currentTimeMillis()
        } else {
            null
        }
        campaignDao.refreshCampaignCounters(campaignId)
        campaignDao.updateCampaignStatus(campaignId, status.name, completedAt)
    }

    suspend fun getFailedLogs(campaignId: Long): List<SmsLogEntity> =
        campaignDao.getLogsByStatus(campaignId, SmsDeliveryStatus.FAILED.name)

    suspend fun deleteCampaign(campaignId: Long) {
        campaignDao.deleteCampaign(campaignId)
    }
}
