package com.acrux.ai.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.acrux.ai.R
import com.acrux.ai.ui.components.AcruXDrawerSheet
import com.acrux.ai.ui.components.MinimalDockItem
import com.acrux.ai.ui.components.MinimalFloatingDock
import com.acrux.ai.ui.screens.AboutScreen
import com.acrux.ai.ui.screens.ChatScreen
import com.acrux.ai.ui.screens.ChatsScreen
import com.acrux.ai.ui.screens.DocumentsScreen
import com.acrux.ai.ui.screens.HomeScreen
import com.acrux.ai.ui.screens.ModelManagerScreen
import com.acrux.ai.ui.screens.OnboardingScreen
import com.acrux.ai.ui.screens.OpenSourceLicensesScreen
import com.acrux.ai.ui.screens.SettingsScreen
import com.acrux.ai.ui.screens.SplashScreen
import com.acrux.ai.ui.viewmodel.AurenViewModel
import kotlinx.coroutines.launch

object AurenRoutes {
  const val SPLASH = "splash"
  const val ONBOARDING = "onboarding"
  const val HOME = "home"
  const val CHAT = "chat"
  const val SETTINGS = "settings"
  const val CHATS = "chats"
  const val DOCUMENTS = "documents"
  const val MODEL_MANAGER = "model_manager"
  const val ABOUT = "about"
  const val LICENSES = "licenses"
}

private val PRIMARY_TABS =
  listOf(
    MinimalDockItem(
      route = AurenRoutes.HOME,
      label = "Home",
      selectedIcon = Icons.Filled.Home,
      unselectedIcon = Icons.Outlined.Home,
      testTag = "nav_home",
    ),
    MinimalDockItem(
      route = AurenRoutes.CHAT,
      label = "Chat",
      selectedRes = R.drawable.ic_chat_filled,
      unselectedRes = R.drawable.ic_chat_outlined,
      testTag = "nav_chat",
    ),
    MinimalDockItem(
      route = AurenRoutes.SETTINGS,
      label = "Settings",
      selectedIcon = Icons.Filled.Settings,
      unselectedIcon = Icons.Outlined.Settings,
      testTag = "nav_settings",
    ),
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AurenApp(viewModel: AurenViewModel) {
  val uiState by viewModel.state.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()
  val imeVisible = WindowInsets.isImeVisible

  LaunchedEffect(uiState.snackbarMessage) {
    val msg = uiState.snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val isPrimaryTab = currentRoute in PRIMARY_TABS.map { it.route }
  val isChatRoute = currentRoute == AurenRoutes.CHAT
  val showDockChrome = isPrimaryTab && (!isChatRoute || !imeVisible)
  val drawerEnabled = currentRoute != AurenRoutes.SPLASH && currentRoute != AurenRoutes.ONBOARDING

  val selectedTabIndex =
    PRIMARY_TABS.indexOfFirst { tab ->
      backStackEntry?.destination?.hierarchy?.any { it.route == tab.route } == true
    }.coerceAtLeast(0)

  fun openDrawer() {
    scope.launch { drawerState.open() }
  }

  fun closeDrawer() {
    scope.launch { drawerState.close() }
  }

  fun navigatePrimary(route: String) {
    navController.navigate(route) {
      popUpTo(AurenRoutes.HOME) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  fun resumeActiveChat() {
    navController.navigate(AurenRoutes.CHAT) {
      popUpTo(AurenRoutes.HOME) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  fun launchNewChat(docIds: List<String> = emptyList()) {
    viewModel.startNewConversation(initialAttachedDocIds = docIds) {
      navController.navigate(AurenRoutes.CHAT) {
        popUpTo(AurenRoutes.HOME) { saveState = true }
        launchSingleTop = true
      }
    }
  }

  fun openExistingChat(id: String) {
    viewModel.openConversation(id)
    navController.navigate(AurenRoutes.CHAT) {
      popUpTo(AurenRoutes.HOME) { saveState = true }
      launchSingleTop = true
    }
  }

  ModalNavigationDrawer(
    drawerState = drawerState,
    gesturesEnabled = drawerEnabled,
    scrimColor = Color.Black.copy(alpha = 0.65f),
    drawerContent = {
      AcruXDrawerSheet(
        conversations = uiState.conversations,
        activeConversationId = uiState.activeConversation?.id,
        onNewChat = { launchNewChat() },
        onOpenConversation = { id -> openExistingChat(id) },
        onTogglePin = { id -> viewModel.togglePinConversation(id) },
        onRenameConversation = { id, title -> viewModel.renameConversation(id, title) },
        onDeleteConversation = { id -> viewModel.deleteConversation(id) },
        onExportText = { id, md -> viewModel.exportConversationText(id, md) },
        onCloseDrawer = { closeDrawer() },
        onNotify = { viewModel.showMessage(it) },
      )
    },
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
      val useRail = maxWidth >= 840.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
          SnackbarHost(
            hostState = snackbarHostState,
            modifier =
              if (showDockChrome && !useRail) {
                Modifier.padding(bottom = 86.dp)
              } else {
                Modifier.imePadding().padding(bottom = 16.dp)
              },
          )
        },
      ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
          Row(modifier = Modifier.fillMaxSize()) {
            if (isPrimaryTab && useRail) {
              NavigationRail(
                containerColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.statusBarsPadding().windowInsetsPadding(WindowInsets.navigationBars),
              ) {
                PRIMARY_TABS.forEach { tab ->
                  val selected = backStackEntry?.destination?.hierarchy?.any { it.route == tab.route } == true
                  NavigationRailItem(
                    selected = selected,
                    onClick = { navigatePrimary(tab.route) },
                    icon = {
                      val res = if (selected) tab.selectedRes else tab.unselectedRes
                      val vec = if (selected) tab.selectedIcon else tab.unselectedIcon
                      if (res != null) Icon(painterResource(res), contentDescription = tab.label)
                      else if (vec != null) Icon(vec, contentDescription = tab.label)
                    },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag(tab.testTag),
                  )
                }
              }
            }

            NavHost(
              navController = navController,
              startDestination = AurenRoutes.SPLASH,
              modifier = Modifier.weight(1f).fillMaxSize(),
            ) {
              composable(AurenRoutes.SPLASH) {
                SplashScreen(
                  initialized = uiState.initialized,
                  onReady = {
                    val target =
                      if (uiState.settings.onboardingCompleted) AurenRoutes.HOME
                      else AurenRoutes.ONBOARDING
                    navController.navigate(target) {
                      popUpTo(AurenRoutes.SPLASH) { inclusive = true }
                    }
                  },
                )
              }

              composable(AurenRoutes.ONBOARDING) {
                OnboardingScreen(
                  modelState = uiState.modelState,
                  isOnline = uiState.isOnline,
                  onDownload = { viewModel.startOrResumeDownload() },
                  onPauseDownload = { viewModel.pauseDownload() },
                  onFinish = {
                    viewModel.completeOnboarding()
                    navController.navigate(AurenRoutes.HOME) {
                      popUpTo(AurenRoutes.ONBOARDING) { inclusive = true }
                    }
                  },
                  onSkip = {
                    viewModel.completeOnboarding()
                    navController.navigate(AurenRoutes.HOME) {
                      popUpTo(AurenRoutes.ONBOARDING) { inclusive = true }
                    }
                  },
                )
              }

              composable(AurenRoutes.HOME) {
                HomeScreen(
                  documentCount = uiState.documents.size,
                  performanceProfile = uiState.settings.resolvedProfile(),
                  onOpenMenu = { openDrawer() },
                  onStartChat = { launchNewChat() },
                )
              }

              composable(AurenRoutes.CHAT) {
                ChatScreen(
                  conversation = uiState.activeConversation,
                  messages = uiState.activeMessages,
                  documents = uiState.documents,
                  engineState = uiState.modelState.engineState,
                  isGenerating = uiState.isGenerating,
                  isStopping = uiState.isStopping,
                  isImportingDocument = uiState.isImportingDocument,
                  lastContextBudget = uiState.lastContextBudget,
                  bottomDockClearance = !useRail,
                  pendingAttachedDocIds = uiState.pendingDraftDocIds,
                  pendingComposerPrefill = uiState.pendingComposerPrefill,
                  onConsumePrefill = { viewModel.consumeComposerPrefill() },
                  onOpenMenu = { openDrawer() },
                  onBack = { navigatePrimary(AurenRoutes.HOME) },
                  onNewChat = { launchNewChat() },
                  onTogglePin = { uiState.activeConversation?.let { viewModel.togglePinConversation(it.id) } },
                  onSend = { viewModel.sendMessage(it) },
                  onStop = { viewModel.stopGeneration() },
                  onRegenerate = { viewModel.regenerateLastResponse() },
                  onEditResend = { id, text -> viewModel.editAndResendUserMessage(id, text) },
                  onDeleteMessage = { viewModel.deleteMessage(it) },
                  onToggleAttachment = { viewModel.toggleAttachedDocument(it) },
                  onImportAndAttach = { uri -> viewModel.importDocument(uri, attachToActiveChat = true) },
                  onOpenDocuments = { navController.navigate(AurenRoutes.DOCUMENTS) },
                  onOpenModelManager = {
                    viewModel.refreshSystemStatus()
                    navController.navigate(AurenRoutes.MODEL_MANAGER)
                  },
                  onNotify = { viewModel.showMessage(it) },
                )
              }

              composable(AurenRoutes.CHATS) {
                ChatsScreen(
                  conversations = uiState.conversations,
                  onNewChat = { launchNewChat() },
                  onOpenConversation = { id -> openExistingChat(id) },
                  onTogglePin = { id -> viewModel.togglePinConversation(id) },
                  onRenameConversation = { id, title -> viewModel.renameConversation(id, title) },
                  onDeleteConversation = { id -> viewModel.deleteConversation(id) },
                  onClearAll = { viewModel.clearAllConversations() },
                  onExportText = { id, md -> viewModel.exportConversationText(id, md) },
                  onNotify = { viewModel.showMessage(it) },
                )
              }

              composable(AurenRoutes.SETTINGS) {
                SettingsScreen(
                  settings = uiState.settings,
                  modelInstalled = uiState.modelState.isInstalled,
                  isModelLoaded = uiState.isModelLoaded,
                  onOpenMenu = { openDrawer() },
                  onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                  onOpenModelManager = {
                    viewModel.refreshSystemStatus()
                    navController.navigate(AurenRoutes.MODEL_MANAGER)
                  },
                  onOpenDocuments = { navController.navigate(AurenRoutes.DOCUMENTS) },
                  onOpenAbout = { navController.navigate(AurenRoutes.ABOUT) },
                  onClearConversations = { viewModel.clearAllConversations() },
                  onClearDocuments = { viewModel.clearAllDocuments() },
                  onDeleteModel = { viewModel.deleteModel() },
                )
              }

              composable(AurenRoutes.DOCUMENTS) {
                DocumentsScreen(
                  documents = uiState.documents,
                  selectedDocumentId = uiState.activeDocumentId,
                  selectedChunks = uiState.selectedDocumentChunks,
                  isImporting = uiState.isImportingDocument,
                  onBack = { navController.popBackStack() },
                  onImportUri = { viewModel.importDocument(it) },
                  onSelectDocument = { viewModel.openDocumentDetail(it) },
                  onDeleteDocument = { viewModel.deleteDocument(it) },
                  onAskAboutDocument = { docId -> launchNewChat(listOf(docId)) },
                )
              }

              composable(AurenRoutes.MODEL_MANAGER) {
                ModelManagerScreen(
                  modelState = uiState.modelState,
                  isModelLoaded = uiState.isModelLoaded,
                  availableRamBytes = uiState.availableRamBytes,
                  isOnline = uiState.isOnline,
                  settings = uiState.settings,
                  onBack = { navController.popBackStack() },
                  onDownloadOrResume = { viewModel.startOrResumeDownload() },
                  onPauseDownload = { viewModel.pauseDownload() },
                  onCancelDownload = { viewModel.cancelDownload() },
                  onLoadModel = { viewModel.loadModelIntoMemory() },
                  onUnloadModel = { viewModel.unloadModelFromMemory() },
                  onDeleteModel = { viewModel.deleteModel() },
                )
              }

              composable(AurenRoutes.ABOUT) {
                AboutScreen(
                  onBack = { navController.popBackStack() },
                  onOpenLicenses = { navController.navigate(AurenRoutes.LICENSES) },
                )
              }

              composable(AurenRoutes.LICENSES) {
                OpenSourceLicensesScreen(
                  onBack = { navController.popBackStack() },
                  onNotify = { viewModel.showMessage(it) },
                )
              }
            }
          }

          AnimatedVisibility(
            visible = showDockChrome && !useRail,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
          ) {
            MinimalFloatingDock(
              items = PRIMARY_TABS,
              selectedIndex = selectedTabIndex,
              onSelect = { tab -> navigatePrimary(tab.route) },
            )
          }
        }
      }
    }
  }
}
