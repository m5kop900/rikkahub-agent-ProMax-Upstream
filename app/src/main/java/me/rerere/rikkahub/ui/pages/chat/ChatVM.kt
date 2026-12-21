package me.rerere.rikkahub.ui.pages.chat

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.rerere.rikkahub.data.ai.SteeringState
import me.rerere.rikkahub.service.chat.CommandOrigin
import me.rerere.rikkahub.service.chat.QueueStatus
import me.rerere.rikkahub.service.chat.QueuedMessageUiEntry
import me.rerere.rikkahub.service.chat.RawUserContent
import me.rerere.rikkahub.service.chat.RuntimeState
import me.rerere.rikkahub.service.chat.SteeringHistoryMode
import me.rerere.rikkahub.service.chat.SteeringScope
import me.rerere.rikkahub.service.chat.SteeringUiEntry
import me.rerere.rikkahub.service.chat.SubmitResult
import me.rerere.ai.provider.Model
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.isEmptyInputMessage
import me.rerere.rikkahub.AppScope
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.getAssistantById
import me.rerere.rikkahub.data.datastore.getChatModelForAssistant
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.data.files.FilesManager
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.model.Avatar
import me.rerere.rikkahub.data.model.ChatDraft
import me.rerere.rikkahub.data.model.Conversation
import me.rerere.rikkahub.data.model.MessageNode
import me.rerere.rikkahub.data.model.NodeFavoriteTarget
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.data.repository.ConversationDeletionResult
import me.rerere.rikkahub.data.repository.FavoriteRepository
import me.rerere.rikkahub.service.BackgroundShellManager
import me.rerere.rikkahub.service.BackgroundShellTask
import me.rerere.rikkahub.service.ChatError
import me.rerere.rikkahub.service.ChatService
import me.rerere.rikkahub.service.SessionActivity
import me.rerere.rikkahub.IM_MODE_PREFERENCE
import me.rerere.rikkahub.ui.hooks.ChatInputState
import me.rerere.rikkahub.ui.hooks.readBooleanPreference
import me.rerere.rikkahub.ui.hooks.readStringPreference
import me.rerere.rikkahub.ui.hooks.writeStringPreference
import me.rerere.rikkahub.utils.UiState
import me.rerere.rikkahub.utils.UpdateChecker
import me.rerere.rikkahub.web.ApiException
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.uuid.Uuid

private const val TAG = "ChatVM"
private const val DRAFT_SAVE_DEBOUNCE_MS = 300L

class ChatVM(
    id: String,
    // 会话还不存在时用这个助手新建，为空则用当前助手
    private val assistantId: String?,
    private val context: Application,
    private val settingsStore: SettingsStore,
    private val chatService: ChatService,
    val updateChecker: UpdateChecker,
    private val filesManager: FilesManager,
    private val favoriteRepository: FavoriteRepository,
    private val backgroundShellManager: BackgroundShellManager,
    private val draftStore: ChatDraftStore,
    private val appScope: AppScope,
) : ViewModel() {
    private val assistantSelectionMutex = Mutex()
    private val assistantSelectionSequence = AtomicLong(0)
    private val _conversationId: Uuid = Uuid.parse(id)
    val conversation: StateFlow<Conversation> = chatService.getConversationFlow(_conversationId)
    var chatListInitialized by mutableStateOf(false) // 聊天列表是否已经滚动到底部

    // 聊天输入状态 - 保存在 ViewModel 中避免 TransactionTooLargeException
    val inputState = ChatInputState()

    // 草稿恢复完成前不保存，否则空输入框会覆盖掉磁盘上的草稿；值为是否恢复出了草稿
    private val draftRestored = CompletableDeferred<Boolean>()
    private var savedDraft = ChatDraft()
    private var incomingContentHandled = false

    val voiceSession = VoiceSessionController(viewModelScope, context::getString) {
        chatService.enqueueVoiceMessage(_conversationId, it)
    }

    // 异步任务 (从ChatService获取，响应式)
    val conversationJob: StateFlow<Job?> =
        chatService
            .getGenerationJobStateFlow(_conversationId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val sessionActivity: StateFlow<SessionActivity?> =
        chatService
            .getActivityFlow(_conversationId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val processingStatus: StateFlow<String?> =
        chatService
            .getProcessingStatusFlow(_conversationId)

    val runtimeState: StateFlow<RuntimeState> =
        chatService.getRuntimeStateFlow(_conversationId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, RuntimeState.Hydrating)

    val queueStatus: StateFlow<QueueStatus> =
        chatService.getQueueStatusFlow(_conversationId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, QueueStatus(false, 0, null))

    val queuedMessages: StateFlow<List<QueuedMessageUiEntry>> =
        chatService.getQueuedMessagesFlow(_conversationId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val steeringStatus: StateFlow<Map<Uuid, SteeringState>> =
        chatService.getSteeringStatusFlow(_conversationId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val steeringEntries: StateFlow<Map<Uuid, SteeringUiEntry>> =
        chatService.getSteeringEntriesFlow(_conversationId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val conversationJobs = chatService
        .getConversationJobs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    @OptIn(FlowPreview::class)
    private fun launchDraftSync() = viewModelScope.launch {
        chatService.initializeConversation(_conversationId, assistantId?.let { Uuid.parse(it) })
        draftRestored.complete(restoreDraft())
        launch {
            chatService.conversationDeletedFlow.collect { id ->
                if (id != _conversationId) return@collect
                // 草稿文件和附件已经随会话删掉了，这里只清内存
                savedDraft = ChatDraft()
                inputState.clearInput()
            }
        }
        snapshotFlow { inputState.toDraft() }
            .debounce(DRAFT_SAVE_DEBOUNCE_MS)
            .collect { saveDraft(it) }
    }

    init {
        chatService.onConversationVisible(_conversationId)
        // 添加对话引用
        chatService.addConversationReference(_conversationId)

        // 初始化对话，之后恢复并持续保存输入草稿
        launchDraftSync()

        // 记住对话ID, 方便下次启动恢复
        context.writeStringPreference("lastConversationId", _conversationId.toString())
    }

    override fun onCleared() {
        voiceSession.stop()
        flushDraft()
        super.onCleared()
        // 移除对话引用
        chatService.removeConversationReference(_conversationId)
    }

    /** 返回是否恢复出了草稿 */
    private suspend fun restoreDraft(): Boolean {
        val draft = draftStore.load(_conversationId) ?: return false
        if (!inputState.isEmpty() || inputState.isEditing()) return false
        val editingId = draft.editingMessageId
        // 被编辑的消息不在了或者内容已经变了（比如在网页端改过），按原内容合并会覆盖掉新内容
        val editingStale = editingId != null && conversation.value.getMessageNodeByMessageId(editingId)
            ?.messages?.firstOrNull { it.id == editingId }?.parts != draft.editingParts
        inputState.restoreDraft(if (editingStale) draft.withoutEditing() else draft)
        savedDraft = draft
        return true
    }

    /**
     * 分享/快捷方式带进来的文字和文件。每个 VM 只处理一次，避免旋转屏幕时重复填入；
     * 已经恢复出草稿时以草稿为准：进程被杀后重建页面，路由参数还在，但用户在草稿里可能已经改过了。
     */
    fun applyIncomingContent(files: List<Uri>, text: String?) {
        if (incomingContentHandled) return
        incomingContentHandled = true
        if (files.isEmpty() && text.isNullOrEmpty()) return
        viewModelScope.launch {
            if (draftRestored.await()) return@launch
            if (files.isNotEmpty()) {
                inputState.messageContent = withContext(Dispatchers.IO) { createIncomingParts(files) }
            }
            if (!text.isNullOrEmpty()) inputState.setMessageText(text)
        }
    }

    private fun createIncomingParts(files: List<Uri>): List<UIMessagePart> {
        val localFiles = filesManager.createChatFilesByContents(files)
        val contentTypes = files.mapNotNull { file -> filesManager.getFileMimeType(file) }
        return buildList {
            localFiles.forEachIndexed { index, file ->
                val type = contentTypes.getOrNull(index)
                when {
                    type?.startsWith("image/") == true -> add(UIMessagePart.Image(url = file.toString()))
                    type?.startsWith("video/") == true -> add(UIMessagePart.Video(url = file.toString()))
                    type?.startsWith("audio/") == true -> add(UIMessagePart.Audio(url = file.toString()))
                }
            }
        }
    }

    private suspend fun saveDraft(draft: ChatDraft) {
        if (draft == savedDraft) return
        draftStore.save(_conversationId, draft)
        savedDraft = draft
    }

    // viewModelScope 已经取消，防抖中还没写盘的改动放到 appScope 里写
    private fun flushDraft() {
        if (!draftRestored.isCompleted) return
        val draft = inputState.toDraft()
        // 没落库的新会话只有“启动时打开上次的会话”才回得去；IM 模式启动进首页，列表里也没有它
        val reachable = chatService.isConversationPersisted(_conversationId) ||
            (
                !context.readBooleanPreference(IM_MODE_PREFERENCE, false) &&
                    !context.readBooleanPreference("create_new_conversation_on_start", true) &&
                    context.readStringPreference("lastConversationId") == _conversationId.toString()
                )
        appScope.launch {
            if (reachable) {
                saveDraft(draft)
            } else {
                // 没落库的新会话离开后就找不回来了，草稿和它的附件一起清掉
                draftStore.discard(_conversationId, draft)
            }
        }
    }

    // 用户设置
    val settings: StateFlow<Settings> =
        settingsStore.settingsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings.dummy())

    // 网络搜索
    val enableWebSearch = combine(settings, conversation) { settings, conversation ->
        val assistant = settings.getAssistantById(conversation.assistantId)
            ?: settings.getCurrentAssistant()
        assistant.enableWebSearch
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // 当前模型
    val currentChatModel = combine(settings, conversation) { settings, conversation ->
        settings.getChatModelForAssistant(conversation.assistantId)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    // 错误状态
    val errors: StateFlow<List<ChatError>> = chatService.errors

    fun dismissError(id: Uuid) = chatService.dismissError(id)

    fun clearAllErrors() = chatService.clearAllErrors()

    val messageQueue = chatService.getInboxFlow(_conversationId)

    fun removeQueuedMessage(id: Uuid) = chatService.removeInboxItem(_conversationId, id)

    fun beginEditQueuedMessage(id: Uuid) = chatService.beginEditQueuedMessage(_conversationId, id)

    fun finishEditQueuedMessage(id: Uuid, parts: List<UIMessagePart>?) =
        chatService.finishEditQueuedMessage(_conversationId, id, parts)

    fun resumeMessageQueue() = chatService.resumeInbox(_conversationId)

    // 这个会话启动的后台命令，按启动时间排序
    val backgroundTasks: StateFlow<List<BackgroundShellTask>> = backgroundShellManager.tasks
        .map { tasks -> tasks.values.filter { it.conversationId == _conversationId }.sortedBy { it.startedAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    suspend fun stopBackgroundTask(id: String) = backgroundShellManager.stop(id)

    // 生成完成
    val generationDoneFlow: SharedFlow<Uuid> = chatService.generationDoneFlow

    // MCP管理器
    val mcpManager = chatService.mcpManager

    // 更新设置
    fun updateSettings(fn: (Settings) -> Settings): Job {
        return viewModelScope.launch {
            var oldSettings: Settings? = null
            var newSettings: Settings? = null
            settingsStore.update { old ->
                fn(old).also { new ->
                    oldSettings = old
                    newSettings = new
                }
            }
            // 检查用户头像是否有变化，如果有则删除旧头像
            checkUserAvatarDelete(oldSettings ?: return@launch, newSettings ?: return@launch)
        }
    }

    /**
     * Persist an explicit assistant selection before resolving its destination conversation.
     * A newer picker action supersedes an older in-flight action and is the only one allowed to
     * navigate, so rapid taps cannot open a conversation belonging to the previous assistant.
     */
    suspend fun selectAssistantAndResolveConversation(
        newSettings: Settings,
        createNewConversation: Boolean,
    ): Uuid? {
        val sequence = assistantSelectionSequence.incrementAndGet()
        return assistantSelectionMutex.withLock {
            if (sequence != assistantSelectionSequence.get()) return@withLock null
            checkUserAvatarDelete(settings.value, newSettings)
            settingsStore.update(newSettings)
            if (sequence != assistantSelectionSequence.get()) return@withLock null
            val protectedConversationId = newSettings.secondUserAuthority
                .normalized()
                .takeIf { it.assistantId == newSettings.assistantId }
                ?.conversationId
            if (protectedConversationId != null) {
                return@withLock protectedConversationId
            }
            if (createNewConversation) {
                Uuid.random()
            } else {
                conversationRepo.getConversationsOfAssistant(newSettings.assistantId)
                    .first()
                    .firstOrNull()
                    ?.id
                    ?: Uuid.random()
            }
        }
    }

    fun updateWebSearch(enabled: Boolean) {
        val conversationAssistantId = conversation.value.assistantId
        val assistantId = settings.value.getAssistantById(conversationAssistantId)?.id
            ?: settings.value.getCurrentAssistant().id
        viewModelScope.launch {
            settingsStore.updateAssistantWebSearch(assistantId, enabled)
        }
    }

    suspend fun captureMemorySelection(selectedNodeIds: Set<Uuid>) =
        chatService.captureMemorySelection(_conversationId, selectedNodeIds)

    // 检查用户头像删除
    private fun checkUserAvatarDelete(oldSettings: Settings, newSettings: Settings) {
        val oldAvatar = oldSettings.displaySetting.userAvatar
        val newAvatar = newSettings.displaySetting.userAvatar

        if (oldAvatar is Avatar.Image && oldAvatar != newAvatar) {
            filesManager.deleteChatFiles(listOf(oldAvatar.url.toUri()))
        }
    }

    // 聊天页对助手的修改：新会话直接改助手，会话开始后只改当前会话
    fun updateAssistant(assistant: Assistant) {
        viewModelScope.launch {
            chatService.updateChatAssistant(_conversationId) { assistant }
        }
    }

    // 新会话开始前归入抽屉里选中的文件夹
    suspend fun updateDraftFolder(folderId: Uuid?) {
        chatService.updateDraftConversationFolder(_conversationId, folderId)
    }

    // 设置聊天模型
    fun setChatModel(model: Model) {
        viewModelScope.launch {
            chatService.updateChatAssistant(_conversationId) { it.copy(chatModelId = model.id) }
        }
    }

    // 切换搜索方式
    fun updateSearch(enableWebSearch: Boolean, builtInSearch: Boolean) {
        viewModelScope.launch {
            chatService.updateChatSearch(_conversationId, enableWebSearch, builtInSearch)
        }
    }

    // Update checker
    val updateState = updateChecker.visibleUpdateState(settingsStore.settingsFlow)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            UiState.Loading,
        )

    /**
     * 处理消息发送
     *
     * @param content 消息内容
     * @param answer 是否触发消息生成，如果为false，则仅添加消息到消息列表中
     */
    fun handleMessageSend(content: List<UIMessagePart>, answer: Boolean = true) {
        if (content.isEmptyInputMessage()) return
        val agentTimingSubmission = chatService.beginAgentTimingSubmission(_conversationId)

        viewModelScope.launch {
            reportSubmitResult(
                chatService.submitUserMessage(
                    conversationId = _conversationId,
                    content = content,
                    answer = answer,
                    origin = CommandOrigin.APP_UI,
                    agentTimingSubmission = agentTimingSubmission,
                )
            )
        }
    }

    fun handleSteer(
        text: String,
        scope: SteeringScope = SteeringScope.REMAINDER_OF_RUN,
        historyMode: SteeringHistoryMode = SteeringHistoryMode.TRANSIENT,
    ) {
        viewModelScope.launch {
            reportSubmitResult(
                chatService.submitSteer(
                    conversationId = _conversationId,
                    text = text,
                    scope = scope,
                    origin = CommandOrigin.APP_UI,
                    historyMode = historyMode,
                )
            )
        }
    }

    fun toggleSteeringHistoryMode(commandId: Uuid) {
        val entry = steeringEntries.value[commandId] ?: return
        if (!entry.editable) return
        val next = when (entry.historyMode) {
            SteeringHistoryMode.TRANSIENT -> SteeringHistoryMode.PERSISTENT
            SteeringHistoryMode.PERSISTENT -> SteeringHistoryMode.TRANSIENT
        }
        chatService.updateSteeringHistoryMode(_conversationId, commandId, next)
    }

    fun cancelSteering(commandId: Uuid) {
        viewModelScope.launch {
            reportSubmitResult(chatService.cancelSteering(_conversationId, commandId))
        }
    }

    fun handleInterrupt(content: List<UIMessagePart>, answer: Boolean = true) {
        if (content.isEmptyInputMessage()) return
        val agentTimingSubmission = chatService.beginAgentTimingSubmission(_conversationId)
        reportSubmitResult(
            chatService.submitInterrupt(
                _conversationId,
                content,
                answer,
                CommandOrigin.APP_UI,
                agentTimingSubmission,
            )
        )
    }

    fun resumeQueue() {
        viewModelScope.launch {
            reportSubmitResult(chatService.resumeQueue(_conversationId, CommandOrigin.APP_UI))
        }
    }

    fun clearQueue() {
        viewModelScope.launch {
            reportSubmitResult(chatService.clearPendingQueue(_conversationId))
        }
    }

    fun beginEditQueuedMessage(entry: QueuedMessageUiEntry) {
        inputState.editingMessage = null
        inputState.editingQueuedCommand = entry.commandId
        inputState.setContents(entry.content.parts)
    }

    fun updateQueuedMessage(commandId: Uuid, parts: List<UIMessagePart>) {
        if (parts.isEmptyInputMessage()) return
        viewModelScope.launch {
            reportSubmitResult(
                chatService.updateQueuedMessage(
                    conversationId = _conversationId,
                    commandId = commandId,
                    content = RawUserContent(
                        parts = parts,
                        answer = queuedMessages.value
                            .firstOrNull { it.commandId == commandId }
                            ?.content
                            ?.answer
                            ?: true,
                    ),
                )
            )
        }
    }

    fun promoteQueuedMessage(commandId: Uuid) {
        viewModelScope.launch {
            reportSubmitResult(
                chatService.promoteQueuedMessageToSteering(_conversationId, commandId)
            )
        }
    }

    fun cancelQueuedMessage(commandId: Uuid) {
        viewModelScope.launch {
            reportSubmitResult(chatService.cancelQueuedCommand(_conversationId, commandId))
        }
    }

    private fun reportSubmitResult(result: SubmitResult) {
        when (result) {
            is SubmitResult.Accepted -> Unit
            is SubmitResult.QueueFull -> chatService.addError(
                IllegalStateException("The pending message queue is full (up to ${result.limit} messages). Please send again later."),
                conversationId = _conversationId,
            )
            is SubmitResult.RuntimeUnavailable -> chatService.addError(
                IllegalStateException("This conversation isn't ready yet: ${result.reason}"),
                conversationId = _conversationId,
            )
            is SubmitResult.Rejected -> chatService.addError(
                IllegalStateException("This message couldn't be received for now: ${result.reason}"),
                conversationId = _conversationId,
            )
        }
    }

    fun handleMessageEdit(parts: List<UIMessagePart>, messageId: Uuid) {
        if (parts.isEmptyInputMessage()) return

        viewModelScope.launch {
            chatService.editMessage(_conversationId, messageId, parts)
        }
    }

    fun handleCompressContext(additionalPrompt: String, keepRecentMessages: Int) {
        viewModelScope.launch {
            chatService.compressConversation(_conversationId, additionalPrompt, keepRecentMessages).onFailure {
                chatService.addError(
                    it,
                    _conversationId,
                    title = context.getString(R.string.error_title_compress_conversation)
                )
            }
        }
    }

    suspend fun forkMessage(message: UIMessage): Conversation {
        return chatService.forkConversationAtMessage(_conversationId, message.id)
    }

    fun deleteMessage(message: UIMessage) {
        viewModelScope.launch {
            chatService.deleteMessage(_conversationId, message)
        }
    }

    fun showDeleteBlockedWhileGeneratingError() {
        chatService.addError(
            error = IllegalStateException(context.getString(R.string.chat_stop_generation_before_delete)),
            conversationId = _conversationId,
            title = context.getString(R.string.error_title_operation)
        )
    }

    fun regenerateAtMessage(
        message: UIMessage,
        regenerateAssistantMsg: Boolean = true
    ) {
        val agentTimingSubmission = chatService.beginAgentTimingSubmission(_conversationId)
        chatService.regenerateAtMessage(
            _conversationId,
            message,
            regenerateAssistantMsg,
            agentTimingSubmission,
        )
    }

    fun handleToolApproval(
        toolCallId: String,
        approved: Boolean,
        reason: String = "",
        scope: me.rerere.rikkahub.service.ChatService.ApprovalScope =
            me.rerere.rikkahub.service.ChatService.ApprovalScope.Once,
        toolName: String? = null,
    ) {
        chatService.handleToolApproval(
            conversationId = _conversationId,
            toolCallId = toolCallId,
            approved = approved,
            reason = reason,
            scope = scope,
            toolName = toolName,
        )
    }

    fun handleToolAnswer(
        toolCallId: String,
        answer: String,
    ) {
        chatService.handleToolApproval(_conversationId, toolCallId, approved = true, answer = answer)
    }

    fun stopGeneration() {
        viewModelScope.launch {
            chatService.stopGeneration(_conversationId)
        }
    }

    fun mutateMetadata(mutation: me.rerere.rikkahub.data.repository.ConversationMetadataMutation) {
        viewModelScope.launch { chatService.mutateConversationMetadata(_conversationId, mutation) }
    }

    fun updateTitle(title: String) =
        mutateMetadata(me.rerere.rikkahub.data.repository.ConversationMetadataMutation.Title(title))

    fun selectMessageVersion(nodeId: Uuid, messageId: Uuid) {
        viewModelScope.launch { reportSubmitResult(chatService.selectMessageVersion(_conversationId, nodeId, messageId)) }
    }

    suspend fun deleteConversation(conversation: Conversation): ConversationDeletionResult =
        conversationRepo.deleteConversation(conversation)

    fun updatePinnedStatus(conversation: Conversation) {
        viewModelScope.launch {
            chatService.toggleConversationPinned(conversation.id)
        }
    }

    fun moveConversationToAssistant(conversation: Conversation, targetAssistantId: Uuid) {
        viewModelScope.launch {
            val conversationFull = conversationRepo.getConversationById(conversation.id) ?: return@launch
            val updatedConversation = conversationFull.copy(assistantId = targetAssistantId)
            val updateResult = conversationRepo.updateConversation(updatedConversation)
            if (updateResult !is me.rerere.rikkahub.data.repository.ConversationUpdateResult.Updated) {
                return@launch
            }
            // Drop any "Allow for this chat" grants the user gave the previous assistant.
            // The grants apply to a tool surface the new assistant may use very differently
            // (different prompt, different tool list), and the user authorised them under
            // the old persona's behaviour, not this one's. Persistent "Always Allow" grants
            // stay (they were granted globally) but ChatScope is reset.
            me.rerere.rikkahub.data.ai.tools.ToolApprovalAllowList.clearChat(conversation.id)
            if (conversation.id == _conversationId) {
                chatService.updateConversationState(_conversationId) { updatedConversation }
                settingsStore.updateAssistant(targetAssistantId)
            }
        }
    }

    fun translateMessage(message: UIMessage, targetLanguage: Locale) {
        chatService.translateMessage(_conversationId, message, targetLanguage)
    }

    fun generateTitle(conversation: Conversation, force: Boolean = false) {
        viewModelScope.launch {
            chatService.generateTitle(conversation.id, force)
        }
    }

    fun clearTranslationField(messageId: Uuid) {
        viewModelScope.launch {
            chatService.clearTranslationField(_conversationId, messageId)
        }
    }

    fun toggleMessageFavorite(node: MessageNode) {
        viewModelScope.launch {
            val currentlyFavorited = favoriteRepository.isNodeFavorited(_conversationId, node.id)
            if (currentlyFavorited) {
                favoriteRepository.removeNodeFavorite(_conversationId, node.id)
            } else {
                favoriteRepository.addNodeFavorite(
                    NodeFavoriteTarget(
                        conversationId = _conversationId,
                        conversationTitle = conversation.value.title,
                        nodeId = node.id,
                        node = node
                    )
                )
            }

            chatService.setNodeFavorite(_conversationId, node.id, favorite = !currentlyFavorited)
        }
    }

}
