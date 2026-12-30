package com.example.data.sms

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.data.local.CampaignStatus
import com.example.data.local.SendMode
import com.example.data.local.SmsDeliveryStatus
import com.example.data.repository.SmsRepository
import com.example.model.ActiveDispatchState
import com.example.model.DispatchLogItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SmsDispatchEngine(
    private val context: Context,
    private val repository: SmsRepository,
    private val scope: CoroutineScope,
) {
    private val actionSent = "${context.packageName}.ACTION_SMS_SENT"
    private val actionDelivered = "${context.packageName}.ACTION_SMS_DELIVERED"

    private val _activeDispatch = MutableStateFlow<ActiveDispatchState?>(null)
    val activeDispatch: StateFlow<ActiveDispatchState?> = _activeDispatch.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    private var dispatchJob: Job? = null
    private var receiverRegistered = false

    private val smsStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            val campaignId = intent.getLongExtra(EXTRA_CAMPAIGN_ID, -1L)
            val logId = intent.getLongExtra(EXTRA_LOG_ID, -1L)
            if (campaignId <= 0L || logId <= 0L) return

            when (intent.action) {
                actionSent -> {
                    val (status, error) = when (resultCode) {
                        Activity.RESULT_OK -> SmsDeliveryStatus.SENT to null
                        SmsManager.RESULT_ERROR_GENERIC_FAILURE ->
                            SmsDeliveryStatus.FAILED to "Carrier rejected or no balance/SIM issue"
                        SmsManager.RESULT_ERROR_NO_SERVICE ->
                            SmsDeliveryStatus.FAILED to "No cellular service available"
                        SmsManager.RESULT_ERROR_NULL_PDU ->
                            SmsDeliveryStatus.FAILED to "Invalid SMS PDU data"
                        SmsManager.RESULT_ERROR_RADIO_OFF ->
                            SmsDeliveryStatus.FAILED to "Radio is off (check Airplane Mode)"
                        SmsManager.RESULT_ERROR_LIMIT_EXCEEDED ->
                            SmsDeliveryStatus.FAILED to "SMS sending limit exceeded"
                        SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED ->
                            SmsDeliveryStatus.FAILED to "Short code blocked by carrier"
                        else -> SmsDeliveryStatus.FAILED to "Send failed (code $resultCode)"
                    }
                    updateItemStatus(campaignId, logId, status, error)
                }

                actionDelivered -> {
                    if (resultCode == Activity.RESULT_OK) {
                        updateItemStatus(campaignId, logId, SmsDeliveryStatus.DELIVERED, null)
                    }
                }
            }
        }
    }

    fun hasTelephonyHardware(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    }

    fun ensureReceiverRegistered() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(actionSent)
            addAction(actionDelivered)
        }
        ContextCompat.registerReceiver(
            context,
            smsStatusReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        receiverRegistered = true
    }

    fun unregisterReceiver() {
        if (!receiverRegistered) return
        try {
            context.unregisterReceiver(smsStatusReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
        receiverRegistered = false
    }

    fun startDispatch(
        campaignId: Long,
        mode: SendMode,
        delaySeconds: Int,
        items: List<DispatchLogItem>,
    ) {
        dispatchJob?.cancel()
        ensureReceiverRegistered()
        _isPaused.value = false

        _activeDispatch.value = ActiveDispatchState(
            campaignId = campaignId,
            mode = mode,
            delaySeconds = delaySeconds,
            status = CampaignStatus.RUNNING,
            items = items,
            currentIndex = if (items.isNotEmpty()) 0 else -1,
            nextSendCountdownSeconds = 0,
            isVisibleFullScreen = true,
        )

        dispatchJob = scope.launch {
            try {
                val total = items.size
                for (index in items.indices) {
                    while (_isPaused.value) {
                        delay(200)
                    }

                    val item = items[index]
                    _activeDispatch.update { state ->
                        if (state?.campaignId != campaignId) return@update state
                        state.copy(
                            currentIndex = index,
                            nextSendCountdownSeconds = 0,
                            status = CampaignStatus.RUNNING,
                            items = state.items.map {
                                if (it.logId == item.logId) it.copy(status = SmsDeliveryStatus.SENDING) else it
                            },
                        )
                    }
                    repository.updateLogStatus(campaignId, item.logId, SmsDeliveryStatus.SENDING)

                    sendSingleSms(campaignId, item)

                    if (index < total - 1) {
                        if (mode == SendMode.ONE_BY_ONE && delaySeconds > 0) {
                            for (sec in delaySeconds downTo 1) {
                                _activeDispatch.update { state ->
                                    if (state?.campaignId != campaignId) return@update state
                                    state.copy(nextSendCountdownSeconds = sec)
                                }
                                var elapsedMs = 0
                                while (elapsedMs < 1000) {
                                    while (_isPaused.value) {
                                        delay(200)
                                    }
                                    delay(100)
                                    elapsedMs += 100
                                }
                            }
                            _activeDispatch.update { state ->
                                if (state?.campaignId != campaignId) return@update state
                                state.copy(nextSendCountdownSeconds = 0)
                            }
                        } else {
                            // Tiny yield in 1-click bulk mode keeps binder queue responsive
                            delay(120)
                        }
                    }
                }

                // Wait briefly for carrier broadcasts to settle for the final item
                delay(800)
                repository.markCampaignStatus(campaignId, CampaignStatus.COMPLETED)
                _activeDispatch.update { state ->
                    if (state?.campaignId != campaignId) return@update state
                    state.copy(
                        status = CampaignStatus.COMPLETED,
                        nextSendCountdownSeconds = 0,
                    )
                }
            } catch (_: CancellationException) {
                val snapshot = _activeDispatch.value
                if (snapshot?.campaignId == campaignId) {
                    val updatedItems = snapshot.items.map { item ->
                        if (item.status == SmsDeliveryStatus.QUEUED) {
                            repository.updateLogStatus(campaignId, item.logId, SmsDeliveryStatus.CANCELLED, "Stopped by user")
                            item.copy(status = SmsDeliveryStatus.CANCELLED, errorDetail = "Stopped by user")
                        } else {
                            item
                        }
                    }
                    repository.markCampaignStatus(campaignId, CampaignStatus.CANCELLED)
                    _activeDispatch.update { state ->
                        if (state?.campaignId != campaignId) return@update state
                        state.copy(
                            status = CampaignStatus.CANCELLED,
                            items = updatedItems,
                            nextSendCountdownSeconds = 0,
                        )
                    }
                }
            }
        }
    }

    private fun sendSingleSms(campaignId: Long, item: DispatchLogItem) {
        val smsManager = resolveSmsManager()
        if (smsManager == null) {
            updateItemStatus(
                campaignId,
                item.logId,
                SmsDeliveryStatus.FAILED,
                "SMS service unavailable on this device",
            )
            return
        }

        try {
            val parts = smsManager.divideMessage(item.resolvedMessage)
            if (parts.isNullOrEmpty()) {
                updateItemStatus(campaignId, item.logId, SmsDeliveryStatus.FAILED, "Message is empty")
                return
            }

            if (parts.size == 1) {
                val sentPi = createStatusPendingIntent(actionSent, campaignId, item.logId, partIndex = 0)
                val deliveredPi = createStatusPendingIntent(actionDelivered, campaignId, item.logId, partIndex = 0)
                smsManager.sendTextMessage(
                    item.phoneNumber,
                    null,
                    item.resolvedMessage,
                    sentPi,
                    deliveredPi,
                )
            } else {
                val sentIntents = ArrayList<PendingIntent>(parts.size)
                val deliveredIntents = ArrayList<PendingIntent>(parts.size)
                parts.forEachIndexed { partIdx, _ ->
                    sentIntents.add(createStatusPendingIntent(actionSent, campaignId, item.logId, partIdx))
                    deliveredIntents.add(createStatusPendingIntent(actionDelivered, campaignId, item.logId, partIdx))
                }
                smsManager.sendMultipartTextMessage(
                    item.phoneNumber,
                    null,
                    parts,
                    sentIntents,
                    deliveredIntents,
                )
            }
        } catch (se: SecurityException) {
            updateItemStatus(
                campaignId,
                item.logId,
                SmsDeliveryStatus.FAILED,
                "SEND_SMS permission not granted",
            )
        } catch (e: Exception) {
            updateItemStatus(
                campaignId,
                item.logId,
                SmsDeliveryStatus.FAILED,
                e.localizedMessage ?: "Failed to dispatch SMS",
            )
        }
    }

    private fun resolveSmsManager(): SmsManager? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun createStatusPendingIntent(
        action: String,
        campaignId: Long,
        logId: Long,
        partIndex: Int,
    ): PendingIntent {
        val intent = Intent(action).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_CAMPAIGN_ID, campaignId)
            putExtra(EXTRA_LOG_ID, logId)
            putExtra(EXTRA_PART_INDEX, partIndex)
        }
        val requestCode = ((logId * 31L) + partIndex * 7L + if (action == actionSent) 1L else 2L)
            .hashCode()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun updateItemStatus(
        campaignId: Long,
        logId: Long,
        status: SmsDeliveryStatus,
        errorDetail: String?,
    ) {
        scope.launch {
            repository.updateLogStatus(campaignId, logId, status, errorDetail)
        }
        _activeDispatch.update { state ->
            if (state?.campaignId != campaignId) return@update state
            state.copy(
                items = state.items.map { item ->
                    if (item.logId == logId) {
                        // Do not downgrade DELIVERED back to SENT if broadcasts arrive out of order
                        val nextStatus = if (item.status == SmsDeliveryStatus.DELIVERED && status == SmsDeliveryStatus.SENT) {
                            SmsDeliveryStatus.DELIVERED
                        } else {
                            status
                        }
                        item.copy(status = nextStatus, errorDetail = errorDetail ?: item.errorDetail)
                    } else {
                        item
                    }
                }
            )
        }
    }

    fun pause() {
        val current = _activeDispatch.value ?: return
        if (current.status != CampaignStatus.RUNNING) return
        _isPaused.value = true
        _activeDispatch.update { it?.copy(status = CampaignStatus.PAUSED) }
        scope.launch {
            repository.markCampaignStatus(current.campaignId, CampaignStatus.PAUSED)
        }
    }

    fun resume() {
        val current = _activeDispatch.value ?: return
        if (current.status != CampaignStatus.PAUSED) return
        _isPaused.value = false
        _activeDispatch.update { it?.copy(status = CampaignStatus.RUNNING) }
        scope.launch {
            repository.markCampaignStatus(current.campaignId, CampaignStatus.RUNNING)
        }
    }

    fun stop() {
        _isPaused.value = false
        dispatchJob?.cancel()
    }

    fun minimize() {
        _activeDispatch.update { it?.copy(isVisibleFullScreen = false) }
    }

    fun expand() {
        _activeDispatch.update { it?.copy(isVisibleFullScreen = true) }
    }

    fun dismiss() {
        if (_activeDispatch.value?.isFinished == true) {
            _activeDispatch.value = null
        } else {
            minimize()
        }
    }

    companion object {
        private const val EXTRA_CAMPAIGN_ID = "extra_campaign_id"
        private const val EXTRA_LOG_ID = "extra_log_id"
        private const val EXTRA_PART_INDEX = "extra_part_index"
    }
}
