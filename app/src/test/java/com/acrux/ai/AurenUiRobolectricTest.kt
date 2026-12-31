package com.acrux.ai

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.acrux.ai.data.model.AppSettings
import com.acrux.ai.data.model.ChatMessageRecord
import com.acrux.ai.data.model.ConversationSummary
import com.acrux.ai.data.model.EngineState
import com.acrux.ai.data.model.MessageRole
import com.acrux.ai.data.model.MessageStatus
import com.acrux.ai.data.model.ModelSlot
import com.acrux.ai.data.model.PerformanceProfile
import com.acrux.ai.data.model.SlotModelUiState
import com.acrux.ai.ui.components.AcruXDrawerSheet
import com.acrux.ai.ui.components.MinimalDockItem
import com.acrux.ai.ui.components.MinimalFloatingDock
import com.acrux.ai.ui.screens.AboutScreen
import com.acrux.ai.ui.screens.ChatScreen
import com.acrux.ai.ui.screens.HomeScreen
import com.acrux.ai.ui.screens.ModelManagerScreen
import com.acrux.ai.ui.screens.OnboardingScreen
import com.acrux.ai.ui.screens.OpenSourceLicensesScreen
import com.acrux.ai.ui.screens.SettingsScreen
import com.acrux.ai.ui.theme.AurenTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AurenUiRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun homeScreen_showsAcruXInfoSectionsAndAccuracyNoticeWithoutStarterQuestions() {
    var started = false
    composeTestRule.setContent {
      AurenTheme {
        HomeScreen(
          documentCount = 2,
          performanceProfile = PerformanceProfile.BALANCED,
          onOpenMenu = {},
          onStartChat = { started = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_menu_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("AcruX").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_status_pill").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_resume_chat_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("starter_python_factorial").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_start_chat_button").assertIsDisplayed().performClick()
    assertTrue(started)
    composeTestRule.onNodeWithTag("home_section_model").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_section_privacy").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("2 files ready · TXT / PDF").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_section_capabilities").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_section_notice").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("AcruX can make mistakes").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun onboardingScreen_advancesToSingleModelSetup() {
    composeTestRule.setContent {
      AurenTheme {
        OnboardingScreen(
          modelState = SlotModelUiState(ModelSlot.PRIMARY),
          isOnline = true,
          onDownload = {},
          onPauseDownload = {},
          onFinish = {},
          onSkip = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Private intelligence that lives on your phone.").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(1_000L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Nothing leaves your device.").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(1_000L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Qwen2.5-Coder-3B-Instruct").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun chatEmptyState_showsLogoAcruXAndSubheading() {
    composeTestRule.setContent {
      AurenTheme {
        ChatScreen(
          conversation = null,
          messages = emptyList(),
          documents = emptyList(),
          engineState = EngineState.Ready(loaded = false),
          isGenerating = false,
          isImportingDocument = false,
          lastContextBudget = null,
          bottomDockClearance = false,
          onOpenMenu = {},
          onBack = {},
          onNewChat = {},
          onTogglePin = {},
          onSend = {},
          onStop = {},
          onRegenerate = {},
          onEditResend = { _, _ -> },
          onDeleteMessage = {},
          onToggleAttachment = {},
          onImportAndAttach = {},
          onOpenDocuments = {},
          onOpenModelManager = {},
          onNotify = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("AcruX").assertIsDisplayed()
    composeTestRule.onNodeWithText("Ask anything or paste code").assertIsDisplayed()
    composeTestRule.onNodeWithText("AcruX General").assertDoesNotExist()
    composeTestRule.onNodeWithText("AcruX Code").assertDoesNotExist()
  }

  @Test
  fun modelManager_showsUnifiedQwen2_5Coder3B() {
    composeTestRule.setContent {
      AurenTheme {
        ModelManagerScreen(
          modelState = SlotModelUiState(ModelSlot.PRIMARY),
          isModelLoaded = false,
          availableRamBytes = 6_000_000_000L,
          isOnline = true,
          settings = AppSettings(),
          onBack = {},
          onDownloadOrResume = {},
          onPauseDownload = {},
          onCancelDownload = {},
          onLoadModel = {},
          onUnloadModel = {},
          onDeleteModel = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Qwen2.5-Coder-3B-Instruct").assertIsDisplayed()
    composeTestRule.onNodeWithTag("model_download_primary").assertIsDisplayed()
    composeTestRule.onNodeWithText("Qwen3-1.7B", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Qwen2.5-Coder-1.5B", substring = true).assertDoesNotExist()
  }

  @Test
  fun settingsScreen_showsGroupedTonalSectionsAndProfilePicker() {
    composeTestRule.setContent {
      AurenTheme {
        SettingsScreen(
          settings = AppSettings(),
          modelInstalled = false,
          isModelLoaded = false,
          onOpenMenu = {},
          onUpdateSettings = {},
          onOpenModelManager = {},
          onOpenDocuments = {},
          onOpenAbout = {},
          onClearConversations = {},
          onClearDocuments = {},
          onDeleteModel = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_chip_dark").assertIsDisplayed()
    val verticalScroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    composeTestRule.onNode(verticalScroll).performScrollToNode(hasTestTag("profile_chip_cool"))
    composeTestRule.onNodeWithTag("profile_chip_cool").assertExists()
    composeTestRule.onNodeWithTag("profile_chip_balanced").assertExists()
    composeTestRule.onNodeWithTag("profile_chip_fast").assertExists()
    composeTestRule.onNode(verticalScroll).performScrollToNode(hasTestTag("coding_lang_chip_auto"))
    composeTestRule.onNodeWithTag("coding_lang_chip_auto").assertExists()
    composeTestRule.onNode(verticalScroll).performScrollToNode(hasTestTag("settings_autoload_switch"))
    composeTestRule.onNodeWithTag("settings_autoload_switch").assertExists()
    composeTestRule.onNodeWithTag("settings_tinyasr_row").assertDoesNotExist()
    composeTestRule.onNodeWithText("Haptic feedback").assertDoesNotExist()
    composeTestRule.onNodeWithText("Animations").assertDoesNotExist()
    composeTestRule.onNodeWithText("Temperature").assertDoesNotExist()
    composeTestRule.onNode(verticalScroll).performScrollToNode(hasTestTag("settings_advanced_toggle"))
    composeTestRule.onNodeWithTag("settings_advanced_toggle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNode(verticalScroll).performScrollToNode(hasText("Temperature"))
    composeTestRule.onNodeWithText("Temperature").assertIsDisplayed()
  }

  @Test
  fun aboutScreen_showsVersionAuthorLicenseAndOpensLicensesRow() {
    var licensesOpened = false
    composeTestRule.setContent {
      AurenTheme {
        AboutScreen(onBack = {}, onOpenLicenses = { licensesOpened = true })
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Created by Ankit Khatri KC · @ankitkhatrik6").assertIsDisplayed()
    val verticalScroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    composeTestRule.onNode(verticalScroll).performScrollToNode(hasText("Qwen2.5-Coder-3B-Instruct (Q4_K_M)"))
    composeTestRule.onNodeWithText("Qwen2.5-Coder-3B-Instruct (Q4_K_M)").assertIsDisplayed()
    composeTestRule.onNode(verticalScroll).performScrollToNode(hasText("Qwen Research License"))
    composeTestRule.onNodeWithText("Qwen Research License").assertIsDisplayed()
    composeTestRule.onNode(verticalScroll).performScrollToNode(hasTestTag("about_licenses_row"))
    composeTestRule.onNodeWithTag("about_licenses_row").performClick()
    assertTrue(licensesOpened)
  }

  @Test
  fun openSourceLicensesScreen_filtersAndDisplaysFullLicenseText() {
    composeTestRule.setContent {
      AurenTheme {
        OpenSourceLicensesScreen(onBack = {})
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("license_row_acrux").assertIsDisplayed()
    composeTestRule.onNodeWithTag("licenses_search_input").performTextInput("llama.cpp")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("license_row_llama_cpp").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("license_detail_view").assertIsDisplayed()
    composeTestRule.onNodeWithText("MIT License", substring = true).assertExists()
  }

  @Test
  fun chatScreen_thinkingTimerPillNeverRevealsRawTrace() {
    val msgWithThink =
      ChatMessageRecord(
        id = "a1",
        role = MessageRole.ASSISTANT.name,
        content = "Final clean answer.",
        timestampMs = 1L,
        status = MessageStatus.COMPLETE.name,
        thinkingContent = "SECRET_INTERNAL_TRACE",
        thinkingDurationMs = 1400L,
        isThinkingActive = false,
      )
    composeTestRule.setContent {
      AurenTheme {
        ChatScreen(
          conversation = null,
          messages = listOf(msgWithThink),
          documents = emptyList(),
          engineState = EngineState.Ready(loaded = false),
          isGenerating = false,
          isImportingDocument = false,
          lastContextBudget = null,
          bottomDockClearance = false,
          onOpenMenu = {},
          onBack = {},
          onNewChat = {},
          onTogglePin = {},
          onSend = {},
          onStop = {},
          onRegenerate = {},
          onEditResend = { _, _ -> },
          onDeleteMessage = {},
          onToggleAttachment = {},
          onImportAndAttach = {},
          onOpenDocuments = {},
          onOpenModelManager = {},
          onNotify = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("thinking_timer_pill").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithText("Thought for 1.4s").assertIsDisplayed()
    composeTestRule.onNodeWithText("SECRET_INTERNAL_TRACE", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Final clean answer.").assertIsDisplayed()
  }

  @Test
  fun minimalFloatingDock_rendersThreeTabsAndHandlesClick() {
    var tappedRoute: String? = null
    val tabs =
      listOf(
        MinimalDockItem("home", "Home", selectedIcon = Icons.Filled.Home, unselectedIcon = Icons.Outlined.Home, testTag = "nav_home"),
        MinimalDockItem("chat", "Chat", selectedIcon = Icons.Filled.Home, unselectedIcon = Icons.Outlined.Home, testTag = "nav_chat"),
        MinimalDockItem("settings", "Settings", selectedIcon = Icons.Filled.Settings, unselectedIcon = Icons.Outlined.Settings, testTag = "nav_settings"),
      )
    composeTestRule.setContent {
      AurenTheme {
        MinimalFloatingDock(
          items = tabs,
          selectedIndex = 0,
          onSelect = { tappedRoute = it.route },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_home").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_chat").performClick()
    assertEquals("chat", tappedRoute)
  }

  @Test
  fun drawerSheet_hasNewChatAndInstantLocalSearch() {
    var newChatClicked = false
    val pinned = ConversationSummary(id = "p1", title = "Pinned Idea", createdAtMs = 1L, updatedAtMs = 2L, isPinned = true)
    val recent = ConversationSummary(id = "r1", title = "Refactor Parser", createdAtMs = 1L, updatedAtMs = 1L, isPinned = false)
    composeTestRule.setContent {
      AurenTheme {
        AcruXDrawerSheet(
          conversations = listOf(pinned, recent),
          activeConversationId = null,
          onNewChat = { newChatClicked = true },
          onOpenConversation = {},
          onTogglePin = {},
          onRenameConversation = { _, _ -> },
          onDeleteConversation = {},
          onExportText = { _, _ -> "" },
          onCloseDrawer = {},
          onNotify = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("drawer_new_chat_button").assertIsDisplayed().performClick()
    assertTrue(newChatClicked)

    composeTestRule.onNodeWithText("PINNED").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pinned Idea").assertIsDisplayed()
    composeTestRule.onNodeWithText("CHAT HISTORY").assertIsDisplayed()
    composeTestRule.onNodeWithText("Refactor Parser").assertIsDisplayed()

    composeTestRule.onNodeWithTag("drawer_search_input").performTextInput("Parser")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Refactor Parser").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pinned Idea").assertDoesNotExist()
  }
}
