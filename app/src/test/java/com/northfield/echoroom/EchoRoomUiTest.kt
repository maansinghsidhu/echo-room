package com.northfield.echoroom

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.northfield.echoroom.billing.BillingEntitlementManager
import com.northfield.echoroom.cloud.FirebaseAcousticSyncRepository
import com.northfield.echoroom.cloud.FirebaseTreatmentAiService
import com.northfield.echoroom.data.local.EchoRoomDatabase
import com.northfield.echoroom.data.local.UserPreferencesRepository
import com.northfield.echoroom.ui.EchoRoomApp
import com.northfield.echoroom.ui.EchoRoomViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EchoRoomUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun buildTestViewModel(): EchoRoomViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        return EchoRoomViewModel(
            appContext = app,
            database = EchoRoomDatabase.getInstance(app),
            prefsRepo = UserPreferencesRepository(app),
            billingController = BillingEntitlementManager(app),
            syncRepo = FirebaseAcousticSyncRepository(app),
            aiService = FirebaseTreatmentAiService(app),
        )
    }

    @Test
    fun impulseCaptureAndDualViewNavigationFlowWorksEndToEnd() {
        val vm = buildTestViewModel()
        composeRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            EchoRoomApp(
                state = state,
                selectedPhotos = emptyList(),
                activity = null,
                onRequestMicAndCaptureClap = {},
                onRequestMicAndCaptureSweep = {},
                onRunDemoImpulse = { vm.runSyntheticStudioSweep() },
                onSelectBand = vm::selectBand,
                onImportCalibration = {},
                onClearCalibration = vm::clearMicCalibration,
                onShareSweepWav = {},
                onExportCsv = {},
                onExportPdf = {},
                onShareTextSummary = {},
                onDeleteMeasurement = vm::deleteMeasurement,
                onUpdateRoom = { l, w, h, p, a -> vm.updateActiveRoom(l, w, h, p, a) },
                onGeometryChange = vm::updateGeometry,
                onPickPhotos = {},
                onGeneratePlan = { vm.generateTreatmentPlan(emptyList()) },
                onSelectRoom = vm::selectRoom,
                onCreateRoom = vm::createNewRoom,
                onSetUnprocessed = vm::setPreferUnprocessed,
                onSetMetricUnits = vm::setUseMetricUnits,
                onSetDynamicColor = vm::setUseDynamicColor,
                onSetPreviewPro = vm::setPreviewPro,
                onPurchasePro = { _, _ -> },
                onRestorePurchases = {},
                onGoogleSignIn = {},
                onSignOut = {},
                onCloudSync = {},
                onDismissBanner = vm::dismissBanner,
            )
        }

        // Trigger Studio Reference Impulse & verify RT60 analysis card
        composeRule.onNodeWithTag("btn_demo_impulse").performClick()
        composeRule.waitUntil(timeoutMillis = 6_000) {
            runCatching { composeRule.onNodeWithTag("card_rt60_analysis").assertIsDisplayed() }.isSuccess
        }
        composeRule.onNodeWithTag("txt_avg_rt60").assertIsDisplayed()

        // Switch to 2D Ray-Trace canvas
        composeRule.onNodeWithTag("nav_raytrace").performClick()
        composeRule.onNodeWithTag("canvas_room_raytrace").assertIsDisplayed()

        // Enable Test Pro Preview in Studio tab & generate AI treatment plan
        composeRule.onNodeWithTag("nav_studio").performClick()
        composeRule.onNodeWithTag("switch_test_pro_preview").performClick()

        composeRule.onNodeWithTag("nav_treatment").performClick()
        composeRule.onNodeWithTag("btn_generate_ai_plan").performClick()
        composeRule.waitUntil(timeoutMillis = 6_000) {
            runCatching {
                composeRule.onNodeWithText("Front Corner Broadband Bass Traps (L/R)", substring = true)
                    .assertIsDisplayed()
            }.isSuccess
        }
    }
}
