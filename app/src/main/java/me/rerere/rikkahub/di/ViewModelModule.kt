package me.rerere.rikkahub.di

import me.rerere.rikkahub.ui.pages.assistant.AssistantVM
import me.rerere.rikkahub.ui.pages.assistant.detail.AssistantDetailVM
import me.rerere.rikkahub.ui.pages.backup.BackupVM
import me.rerere.rikkahub.ui.pages.chat.ChatDrawerVM
import me.rerere.rikkahub.ui.pages.chat.ChatVM
import me.rerere.rikkahub.ui.pages.debug.DebugVM
import me.rerere.rikkahub.ui.pages.developer.DeveloperVM
import me.rerere.rikkahub.ui.pages.favorite.FavoriteVM
import me.rerere.rikkahub.ui.pages.search.SearchVM
import me.rerere.rikkahub.ui.pages.history.HistoryVM
import me.rerere.rikkahub.ui.pages.stats.StatsVM
import me.rerere.rikkahub.ui.pages.imggen.ImgGenVM
import me.rerere.rikkahub.ui.pages.extensions.PromptVM
import me.rerere.rikkahub.ui.pages.extensions.QuickMessagesVM
import me.rerere.rikkahub.ui.pages.extensions.skills.SkillDetailVM
import me.rerere.rikkahub.ui.pages.extensions.skills.SkillsVM
import me.rerere.rikkahub.ui.pages.extensions.workspace.WorkspaceDetailVM
import me.rerere.rikkahub.ui.pages.extensions.workspace.WorkspaceSshEditorVM
import me.rerere.rikkahub.ui.pages.extensions.workspace.WorkspaceVM
import me.rerere.rikkahub.ui.pages.favorite.FavoriteVM
import me.rerere.rikkahub.ui.pages.history.HistoryVM
import me.rerere.rikkahub.ui.pages.home.HomeVM
import me.rerere.rikkahub.ui.pages.home.ProfileVM
import me.rerere.rikkahub.ui.pages.imggen.ImgGenVM
import me.rerere.rikkahub.ui.pages.mediacreation.MediaCreationSessionsVM
import me.rerere.rikkahub.ui.pages.mediacreation.MediaCreationVM
import me.rerere.rikkahub.ui.pages.memory.MemoryFileVM
import me.rerere.rikkahub.ui.pages.quickstart.QuickStartVM
import me.rerere.rikkahub.ui.pages.search.SearchVM
import me.rerere.rikkahub.ui.pages.setting.SettingVM
import me.rerere.rikkahub.ui.pages.setting.AgentRuntimeSettingsViewModel
import me.rerere.rikkahub.ui.pages.setting.QuickCaptureSettingsViewModel
import me.rerere.rikkahub.ui.pages.setting.browser.SettingBrowserViewModel
import me.rerere.rikkahub.ui.pages.setting.termux.SettingTermuxViewModel
import me.rerere.rikkahub.ui.pages.setting.locallm.SettingLocalLlmViewModel
import me.rerere.rikkahub.ui.pages.share.handler.ShareHandlerVM
import me.rerere.rikkahub.ui.pages.stats.StatsVM
import me.rerere.rikkahub.ui.pages.translator.TranslatorVM
import me.rerere.rikkahub.ui.pages.setting.doctor.DoctorViewModel
import me.rerere.rikkahub.ui.pages.setting.scheduledjobs.ScheduledJobsViewModel
import me.rerere.rikkahub.ui.pages.memory.MemoryCenterVM
import me.rerere.rikkahub.workflow.ui.WorkflowsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelModule = module {
    viewModel<ChatVM> { params ->
        ChatVM(
            id = params[0],
            assistantId = params[1],
            context = get(),
            settingsStore = get(),
            chatService = get(),
            updateChecker = get(),
            filesManager = get(),
            favoriteRepository = get(),
            backgroundShellManager = get(),
            draftStore = get(),
            appScope = get(),
        )
    }
    viewModelOf(::ChatDrawerVM)
    viewModelOf(::HomeVM)
    viewModelOf(::ProfileVM)
    viewModelOf(::SettingVM)
    viewModelOf(::AgentRuntimeSettingsViewModel)
    viewModelOf(::QuickCaptureSettingsViewModel)
    viewModelOf(::DebugVM)
    viewModelOf(::DeveloperVM)
    viewModelOf(::HistoryVM)
    viewModelOf(::AssistantVM)
    viewModel<AssistantDetailVM> {
        AssistantDetailVM(
            id = it.get(),
            settingsStore = get(),
            memoryRepository = get(),
            memoryV2Dao = get(),
            filesManager = get(),
            skillManager = get(),
            workspaceRepository = get(),
            conversationRepository = get(),
        )
    }
    viewModel<MemoryCenterVM> { params ->
        MemoryCenterVM(
            id = params.get(),
            settingsStore = get(),
            memoryDao = get(),
            memoryV2Dao = get(),
            memoryRepository = get(),
            mutationCoordinator = get(),
            coordinator = get(),
            scheduler = get(),
            conversationRepository = get(),
            dreamObserverDiagnostics = get(),
            dreamReviewRepository = get(),
            dreamSynthesisCoordinator = get(),
        )
    }
    viewModel<MemoryFileVM> {
        MemoryFileVM(
            memoryId = it[0],
            path = it[1],
            memoryRepository = get(),
        )
    }
    viewModelOf(::TranslatorVM)
    viewModel<ShareHandlerVM> {
        ShareHandlerVM(
            text = it.get(),
            settingsStore = get(),
        )
    }
    viewModelOf(::BackupVM)
    viewModelOf(::QuickStartVM)
    viewModelOf(::ImgGenVM)
    viewModelOf(::MediaCreationSessionsVM)
    viewModel<MediaCreationVM> {
        MediaCreationVM(
            id = it.get(),
            context = get(),
            settingsStore = get(),
            repository = get(),
            service = get(),
            remoteFileStore = get(),
            appScope = get(),
        )
    }
    viewModelOf(::PromptVM)
    viewModelOf(::QuickMessagesVM)
    viewModel<SkillsVM> {
        SkillsVM(
            context = get(),
            skillManager = get(),
            urlImporter = get(),
        )
    }
    viewModelOf(::SkillDetailVM)
    viewModelOf(::WorkspaceVM)
    viewModel<WorkspaceDetailVM> {
        WorkspaceDetailVM(
            id = it.get(),
            repository = get(),
            terminalSessionManager = get(),
            backgroundShellManager = get(),
        )
    }
    viewModel<WorkspaceSshEditorVM> {
        WorkspaceSshEditorVM(
            id = it.getOrNull(),
            repository = get(),
        )
    }
    viewModelOf(::FavoriteVM)
    viewModelOf(::SearchVM)
    viewModelOf(::StatsVM)
    viewModelOf(::WorkflowsViewModel)
    viewModelOf(::ScheduledJobsViewModel)
    viewModelOf(::DoctorViewModel)
    viewModelOf(::SettingBrowserViewModel)
    viewModelOf(::SettingTermuxViewModel)

    // Phase 22A: parameterised by LocalRuntime — one VM instance per provider tile.
    viewModel<SettingLocalLlmViewModel> { params ->
        SettingLocalLlmViewModel(
            runtime = params.get(),
            context = get(),
            prefs = get(),
            httpClient = get(),
            settingsStore = get(),
        )
    }
}
