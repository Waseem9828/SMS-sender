package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TemplateDao {
    @Query("SELECT * FROM message_templates ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MessageTemplateEntity>>

    @Query("SELECT COUNT(*) FROM message_templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: MessageTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<MessageTemplateEntity>)

    @Update
    suspend fun update(template: MessageTemplateEntity)

    @Delete
    suspend fun delete(template: MessageTemplateEntity)
}

@Dao
interface CampaignDao {
    @Query("SELECT * FROM campaigns ORDER BY createdAt DESC")
    fun observeCampaigns(): Flow<List<CampaignEntity>>

    @Query("SELECT * FROM campaigns WHERE id = :campaignId LIMIT 1")
    fun observeCampaign(campaignId: Long): Flow<CampaignEntity?>

    @Query("SELECT * FROM sms_logs WHERE campaignId = :campaignId ORDER BY id ASC")
    fun observeLogsForCampaign(campaignId: Long): Flow<List<SmsLogEntity>>

    @Query("SELECT * FROM sms_logs WHERE campaignId = :campaignId AND status = :status ORDER BY id ASC")
    suspend fun getLogsByStatus(campaignId: Long, status: String): List<SmsLogEntity>

    @Query("SELECT COUNT(*) FROM sms_logs WHERE status IN ('SENT', 'DELIVERED')")
    fun observeTotalSentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sms_logs WHERE status = 'DELIVERED'")
    fun observeTotalDeliveredCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sms_logs WHERE status = 'FAILED'")
    fun observeTotalFailedCount(): Flow<Int>

    @Insert
    suspend fun insertCampaign(campaign: CampaignEntity): Long

    @Insert
    suspend fun insertLogs(logs: List<SmsLogEntity>): List<Long>

    @Query("UPDATE campaigns SET status = :status, completedAt = :completedAt WHERE id = :campaignId")
    suspend fun updateCampaignStatus(campaignId: Long, status: String, completedAt: Long?)

    @Query(
        """
        UPDATE campaigns
        SET sentCount = (SELECT COUNT(*) FROM sms_logs WHERE campaignId = :campaignId AND status IN ('SENT', 'DELIVERED')),
            deliveredCount = (SELECT COUNT(*) FROM sms_logs WHERE campaignId = :campaignId AND status = 'DELIVERED'),
            failedCount = (SELECT COUNT(*) FROM sms_logs WHERE campaignId = :campaignId AND status = 'FAILED')
        WHERE id = :campaignId
        """
    )
    suspend fun refreshCampaignCounters(campaignId: Long)

    @Query(
        """
        UPDATE sms_logs
        SET status = :status, errorDetail = :errorDetail, updatedAt = :updatedAt
        WHERE id = :logId
        """
    )
    suspend fun updateLogStatus(
        logId: Long,
        status: String,
        errorDetail: String?,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM campaigns WHERE id = :campaignId")
    suspend fun deleteCampaign(campaignId: Long)
}
