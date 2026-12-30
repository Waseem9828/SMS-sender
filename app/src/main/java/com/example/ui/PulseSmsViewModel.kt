package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.contacts.ContactsDataSource
import com.example.data.local.CampaignEntity
import com.example.data.local.MessageTemplateEntity
import com.example.data.local.PulseSmsDatabase
import com.example.data.local.SendMode
import com.example.data.local.SmsLogEntity
import com.example.data.repository.SmsRepository
import com.example.data.sms.SmsDispatchEngine
import com.example.data.sms.SmsUtils
import com.example.model.ActiveDispatchState
import com.example.model.ContactRecipient
import com.example.model.DispatchLogItem
import com.example.model.MainTab
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PulseSmsUiState(
    val currentTab: MainTab = MainTab.COMPOSE,
    val hasContactsPermission: Boolean = false,
    val hasSmsPermission: Boolean = false,
    val smsPermissionAppOpsBlocked: Boolean = false,
    val hasTelephonyHardware: Boolean = true,
    val isLoadingContacts: Boolean = false,
    val deviceContacts: List<ContactRecipient> = emptyList(),
    val manualContacts: List<ContactRecipient> = emptyList(),
    val selectedContactIds: Set<String> = emptySet(),
    val contactSearchQuery: String = "",
    val sendMode: SendMode = SendMode.ONE_BY_ONE,
    val messageBody: String = "",
    val delaySeconds: Int = 3,
    val skipDuplicates: Boolean = true,
    val showConfirmDialog: Boolean = false,
    val selectedCampaignDetail: CampaignEntity? = null,
) {
    val allContacts: List<ContactRecipient>
        get() = manualContacts + deviceContacts

    val selectedRecipients: List<ContactRecipient>
        get() {
            val raw = allContacts.filter { it.id in selectedContactIds }
            return if (skipDuplicates) raw.distinctBy { it.normalizedNumber } else raw
        }

    val duplicateCountRemoved: Int
        get() {
            if (!skipDuplicates) return 0
            val raw = allContacts.filter { it.id in selectedContactIds }
            return (raw.size - raw.distinctBy { it.normalizedNumber }.size).coerceAtLeast(0)
        }

    val estimatedTotalSeconds: Int
        get() {
            val count = selectedRecipients.size
            if (count <= 1 || sendMode == SendMode.ONE_CLICK_BULK) return 0
            return (count - 1) * delaySeconds
        }
}

class PulseSmsViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PulseSmsDatabase.getInstance(application)
    private val repository = SmsRepository(database.templateDao(), database.campaignDao())
    private val contactsDataSource = ContactsDataSource(application)
    private val dispatchEngine = SmsDispatchEngine(application, repository, viewModelScope)

    private val _uiState = MutableStateFlow(
        PulseSmsUiState(
            hasTelephonyHardware = dispatchEngine.hasTelephonyHardware(),
        )
    )
    val uiState: StateFlow<PulseSmsUiState> = _uiState.asStateFlow()

    val templates: StateFlow<List<MessageTemplateEntity>> = repository.templates.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val campaigns: StateFlow<List<CampaignEntity>> = repository.campaigns.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val totalSentCount: StateFlow<Int> = repository.totalSentCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
    )

    val totalDeliveredCount: StateFlow<Int> = repository.totalDeliveredCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
    )

    val totalFailedCount: StateFlow<Int> = repository.totalFailedCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
    )

    val activeDispatch: StateFlow<ActiveDispatchState?> = dispatchEngine.activeDispatch

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.seedStarterTemplatesIfEmpty()
        }
        refreshPermissionStatus()
    }

    fun refreshPermissionStatus() {
        val ctx = getApplication<Application>()
        val contactsGranted = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
        val runtimeSmsGranted = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED
        val smsPermissionCheck = PermissionChecker.checkSelfPermission(
            ctx,
            Manifest.permission.SEND_SMS,
        )
        val smsAppOpsBlocked = runtimeSmsGranted && smsPermissionCheck == PermissionChecker.PERMISSION_DENIED_APP_OP
        val smsGranted = runtimeSmsGranted && !smsAppOpsBlocked

        val wasContactsGranted = _uiState.value.hasContactsPermission
        _uiState.update {
            it.copy(
                hasContactsPermission = contactsGranted,
                hasSmsPermission = smsGranted,
                smsPermissionAppOpsBlocked = smsAppOpsBlocked,
                hasTelephonyHardware = dispatchEngine.hasTelephonyHardware(),
            )
        }
        if (contactsGranted && (!wasContactsGranted || _uiState.value.deviceContacts.isEmpty())) {
            loadContacts()
        }
    }

    fun onContactsPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasContactsPermission = granted) }
        if (granted) {
            loadContacts()
        } else {
            emitSnackbar("Contacts permission off — you can still add or paste numbers.")
        }
    }

    fun onSmsPermissionResult(granted: Boolean) {
        refreshPermissionStatus()
        if (!granted) {
            _uiState.update { it.copy(hasSmsPermission = false) }
        }
    }

    fun openAppSettings() {
        val ok = SmsUtils.openAppSettings(getApplication())
        if (!ok) {
            emitSnackbar("Open Settings → Apps → PulseSMS → Permissions → SMS.")
        }
    }

    fun loadContacts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingContacts = true) }
            val loaded = contactsDataSource.loadDeviceContacts()
            _uiState.update {
                it.copy(
                    isLoadingContacts = false,
                    deviceContacts = loaded,
                )
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun setSendMode(mode: SendMode) {
        _uiState.update { it.copy(sendMode = mode) }
    }

    fun updateMessageBody(body: String) {
        _uiState.update { it.copy(messageBody = body) }
    }

    fun insertVariable(token: String) {
        _uiState.update { state ->
            val current = state.messageBody
            val separator = if (current.isEmpty() || current.endsWith(" ") || current.endsWith("\n")) "" else " "
            state.copy(messageBody = "$current$separator$token ")
        }
    }

    fun setDelaySeconds(seconds: Int) {
        _uiState.update { it.copy(delaySeconds = seconds) }
    }

    fun setSkipDuplicates(skip: Boolean) {
        _uiState.update { it.copy(skipDuplicates = skip) }
    }

    fun updateContactSearchQuery(query: String) {
        _uiState.update { it.copy(contactSearchQuery = query) }
    }

    fun toggleContactSelection(contactId: String) {
        _uiState.update { state ->
            val next = if (contactId in state.selectedContactIds) {
                state.selectedContactIds - contactId
            } else {
                state.selectedContactIds + contactId
            }
            state.copy(selectedContactIds = next)
        }
    }

    fun selectAllContacts(filteredIds: List<String>? = null) {
        _uiState.update { state ->
            val idsToAdd = filteredIds ?: state.allContacts.map { it.id }
            state.copy(selectedContactIds = state.selectedContactIds + idsToAdd)
        }
    }

    fun clearSelectedContacts() {
        _uiState.update { it.copy(selectedContactIds = emptySet()) }
    }

    fun addManualRecipient(name: String, phone: String): Boolean {
        if (!SmsUtils.isValidPhoneNumber(phone)) return false
        val normalized = SmsUtils.normalizePhoneNumber(phone)
        val existing = _uiState.value.allContacts.find { it.normalizedNumber == normalized }
        if (existing != null) {
            _uiState.update { it.copy(selectedContactIds = it.selectedContactIds + existing.id) }
            emitSnackbar("${existing.name} is already in your list and selected.")
            return true
        }
        val recipient = ContactRecipient(
            id = "manual_${System.nanoTime()}",
            name = name.trim().ifBlank { phone.trim() },
            phoneNumber = phone.trim(),
            normalizedNumber = normalized,
            typeLabel = "Manual",
            isManual = true,
        )
        _uiState.update { state ->
            state.copy(
                manualContacts = listOf(recipient) + state.manualContacts,
                selectedContactIds = state.selectedContactIds + recipient.id,
            )
        }
        emitSnackbar("Added ${recipient.name}")
        return true
    }

    fun importBulkNumbers(rawInput: String): Int {
        val parsed = SmsUtils.parseBulkNumbers(rawInput)
        if (parsed.isEmpty()) return 0
        val existingByNorm = _uiState.value.allContacts.associateBy { it.normalizedNumber }
        val toAdd = mutableListOf<ContactRecipient>()
        val idsToSelect = mutableSetOf<String>()

        for (candidate in parsed) {
            val existing = existingByNorm[candidate.normalizedNumber]
            if (existing != null) {
                idsToSelect.add(existing.id)
            } else {
                toAdd.add(candidate)
                idsToSelect.add(candidate.id)
            }
        }
        _uiState.update { state ->
            state.copy(
                manualContacts = toAdd + state.manualContacts,
                selectedContactIds = state.selectedContactIds + idsToSelect,
            )
        }
        emitSnackbar("Selected ${idsToSelect.size} number(s) (${toAdd.size} new).")
        return idsToSelect.size
    }

    fun removeManualContact(contactId: String) {
        _uiState.update { state ->
            state.copy(
                manualContacts = state.manualContacts.filterNot { it.id == contactId },
                selectedContactIds = state.selectedContactIds - contactId,
            )
        }
    }

    fun useTemplateInCompose(template: MessageTemplateEntity) {
        _uiState.update {
            it.copy(
                messageBody = template.body,
                currentTab = MainTab.COMPOSE,
            )
        }
        emitSnackbar("Loaded \"${template.title}\"")
    }

    fun saveTemplate(id: Long = 0, title: String, body: String, category: String) {
        if (title.isBlank() || body.isBlank()) return
        viewModelScope.launch {
            repository.saveTemplate(
                MessageTemplateEntity(
                    id = id,
                    title = title.trim(),
                    body = body.trim(),
                    category = category.trim().ifBlank { "General" },
                )
            )
            emitSnackbar(if (id == 0L) "Template saved" else "Template updated")
        }
    }

    fun deleteTemplate(template: MessageTemplateEntity) {
        viewModelScope.launch {
            repository.deleteTemplate(template)
            emitSnackbar("Template deleted")
        }
    }

    fun requestConfirmSend() {
        val state = _uiState.value
        if (state.messageBody.isBlank()) {
            emitSnackbar("Please write a message first.")
            return
        }
        if (state.selectedRecipients.isEmpty()) {
            emitSnackbar("Select at least one recipient.")
            _uiState.update { it.copy(currentTab = MainTab.CONTACTS) }
            return
        }
        _uiState.update { it.copy(showConfirmDialog = true) }
    }

    fun dismissConfirmDialog() {
        _uiState.update { it.copy(showConfirmDialog = false) }
    }

    fun startSendingCampaign() {
        val state = _uiState.value
        val recipients = state.selectedRecipients
        val template = state.messageBody.trim()
        if (recipients.isEmpty() || template.isEmpty()) {
            _uiState.update { it.copy(showConfirmDialog = false) }
            return
        }

        _uiState.update { it.copy(showConfirmDialog = false) }
        val entries = recipients.map { recipient ->
            Triple(
                recipient.name,
                recipient.phoneNumber,
                SmsUtils.resolveTemplate(template, recipient),
            )
        }

        launchDispatch(
            messageTemplate = template,
            mode = state.sendMode,
            delaySeconds = if (state.sendMode == SendMode.ONE_BY_ONE) state.delaySeconds else 0,
            entries = entries,
        )
    }

    fun retryFailedFromCampaign(campaign: CampaignEntity) {
        if (!_uiState.value.hasSmsPermission) {
            emitSnackbar("Grant SMS permission first to retry failed messages.")
            return
        }
        viewModelScope.launch {
            val failed = repository.getFailedLogs(campaign.id)
            if (failed.isEmpty()) {
                emitSnackbar("No failed messages to retry.")
                return@launch
            }
            val mode = runCatching { SendMode.valueOf(campaign.mode) }.getOrDefault(SendMode.ONE_BY_ONE)
            val entries = failed.map { Triple(it.recipientName, it.phoneNumber, it.resolvedMessage) }
            _uiState.update { it.copy(selectedCampaignDetail = null) }
            launchDispatch(
                messageTemplate = campaign.messageTemplate,
                mode = mode,
                delaySeconds = campaign.delaySeconds,
                entries = entries,
            )
        }
    }

    private fun launchDispatch(
        messageTemplate: String,
        mode: SendMode,
        delaySeconds: Int,
        entries: List<Triple<String, String, String>>,
    ) {
        viewModelScope.launch {
            val (campaignId, logIds) = repository.createCampaignWithLogs(
                messageTemplate = messageTemplate,
                mode = mode,
                delaySeconds = delaySeconds,
                entries = entries,
            )
            val dispatchItems = entries.zip(logIds) { (name, phone, resolved), logId ->
                DispatchLogItem(
                    logId = logId,
                    recipientName = name,
                    phoneNumber = phone,
                    resolvedMessage = resolved,
                )
            }
            dispatchEngine.startDispatch(
                campaignId = campaignId,
                mode = mode,
                delaySeconds = delaySeconds,
                items = dispatchItems,
            )
        }
    }

    fun pauseDispatch() = dispatchEngine.pause()
    fun resumeDispatch() = dispatchEngine.resume()
    fun stopDispatch() = dispatchEngine.stop()
    fun minimizeDispatch() = dispatchEngine.minimize()
    fun expandDispatch() = dispatchEngine.expand()
    fun dismissDispatch(openHistory: Boolean = false) {
        dispatchEngine.dismiss()
        if (openHistory) {
            _uiState.update { it.copy(currentTab = MainTab.HISTORY) }
        }
    }

    fun openCampaignDetail(campaign: CampaignEntity) {
        _uiState.update { it.copy(selectedCampaignDetail = campaign) }
    }

    fun closeCampaignDetail() {
        _uiState.update { it.copy(selectedCampaignDetail = null) }
    }

    fun observeLogsForCampaign(campaignId: Long): Flow<List<SmsLogEntity>> =
        repository.observeLogsForCampaign(campaignId)

    fun deleteCampaign(campaign: CampaignEntity) {
        viewModelScope.launch {
            repository.deleteCampaign(campaign.id)
            _uiState.update {
                if (it.selectedCampaignDetail?.id == campaign.id) {
                    it.copy(selectedCampaignDetail = null)
                } else {
                    it
                }
            }
            emitSnackbar("Campaign log deleted")
        }
    }

    fun openSelectedInDefaultSmsApp() {
        val state = _uiState.value
        val recipients = state.selectedRecipients
        val preview = recipients.firstOrNull()?.let {
            SmsUtils.resolveTemplate(state.messageBody, it)
        } ?: state.messageBody
        val ok = SmsUtils.openInDefaultSmsApp(
            getApplication(),
            recipients.map { it.phoneNumber },
            preview,
        )
        if (!ok) {
            emitSnackbar("No default SMS app available on this device.")
        }
    }

    fun openSingleContactInSmsApp(contact: ContactRecipient) {
        val body = if (_uiState.value.messageBody.isNotBlank()) {
            SmsUtils.resolveTemplate(_uiState.value.messageBody, contact)
        } else {
            ""
        }
        val ok = SmsUtils.openInDefaultSmsApp(
            getApplication(),
            listOf(contact.phoneNumber),
            body,
        )
        if (!ok) {
            emitSnackbar("No default SMS app available on this device.")
        }
    }

    private fun emitSnackbar(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    override fun onCleared() {
        dispatchEngine.unregisterReceiver()
        super.onCleared()
    }
}
