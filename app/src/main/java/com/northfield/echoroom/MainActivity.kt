package com.northfield.echoroom

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.echoroom.audio.AcousticPdfReportWriter
import com.northfield.echoroom.audio.AcousticReportInput
import com.northfield.echoroom.audio.StudioAudioHardware
import com.northfield.echoroom.domain.MicCalibrationParser
import com.northfield.echoroom.ui.EchoRoomApp
import com.northfield.echoroom.ui.EchoRoomTab
import com.northfield.echoroom.ui.EchoRoomViewModel
import java.io.ByteArrayOutputStream
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: EchoRoomViewModel by viewModels { EchoRoomViewModel.Factory(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialTab = resolveInitialTab(intent)
        setContent { EchoRoomRootHost(initialTab) }
    }

    @Composable
    private fun EchoRoomRootHost(initialTab: EchoRoomTab) {
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        var selectedPhotos by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
        var pendingCaptureType by remember { mutableStateOf<String?>(null) }

        val micLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) {
                    when (pendingCaptureType) {
                        "clap" -> viewModel.captureClapImpulse()
                        "sweep" -> viewModel.captureLogSineSweep()
                    }
                } else {
                    viewModel.showBanner(
                        "Microphone permission denied. Use Studio Reference Impulse or grant mic in Settings.",
                    )
                }
                pendingCaptureType = null
            }

        val calImportLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) handleCalibrationUri(uri)
            }

        val photoPickerLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(3)) { uris ->
                if (uris.isNotEmpty()) selectedPhotos = uris.mapNotNull { decodeScaledBitmap(it) }
            }

        EchoRoomApp(
            state = state,
            selectedPhotos = selectedPhotos,
            activity = this,
            initialTab = initialTab,
            onRequestMicAndCaptureClap = {
                requestMicAndCapture("clap", { pendingCaptureType = it }, { micLauncher.launch(it) })
            },
            onRequestMicAndCaptureSweep = {
                requestMicAndCapture("sweep", { pendingCaptureType = it }, { micLauncher.launch(it) })
            },
            onRunDemoImpulse = { viewModel.runSyntheticStudioSweep() },
            onSelectBand = viewModel::selectBand,
            onImportCalibration = { calImportLauncher.launch(arrayOf("text/*", "*/*")) },
            onClearCalibration = viewModel::clearMicCalibration,
            onShareSweepWav = { shareSweepWav() },
            onExportCsv = { shareCsvExport() },
            onExportPdf = { sharePdfReport() },
            onShareTextSummary = { shareTextSummary() },
            onDeleteMeasurement = viewModel::deleteMeasurement,
            onUpdateRoom = { l, w, h, p, a -> viewModel.updateActiveRoom(l, w, h, p, a) },
            onGeometryChange = viewModel::updateGeometry,
            onPickPhotos = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onGeneratePlan = { viewModel.generateTreatmentPlan(selectedPhotos) },
            onSelectRoom = viewModel::selectRoom,
            onCreateRoom = viewModel::createNewRoom,
            onSetUnprocessed = viewModel::setPreferUnprocessed,
            onSetMetricUnits = viewModel::setUseMetricUnits,
            onSetDynamicColor = viewModel::setUseDynamicColor,
            onSetPreviewPro = viewModel::setPreviewPro,
            onPurchasePro = viewModel::purchasePro,
            onRestorePurchases = viewModel::restorePurchases,
            onGoogleSignIn = viewModel::signInWithGoogle,
            onSignOut = viewModel::signOut,
            onCloudSync = viewModel::syncCloud,
            onDismissBanner = viewModel::dismissBanner,
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResumeLifecycle()
    }

    private fun resolveInitialTab(launchIntent: Intent?): EchoRoomTab =
        when (launchIntent?.getStringExtra("echoroom_tab")) {
            "raytrace" -> EchoRoomTab.RAYTRACE
            "treatment" -> EchoRoomTab.TREATMENT
            "studio" -> EchoRoomTab.STUDIO
            else -> EchoRoomTab.DECAY
        }

    private fun requestMicAndCapture(
        type: String,
        setPending: (String?) -> Unit,
        launchPerm: (String) -> Unit,
    ) {
        val granted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (type == "clap") viewModel.captureClapImpulse() else viewModel.captureLogSineSweep()
        } else {
            setPending(type)
            launchPerm(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun handleCalibrationUri(uri: Uri) {
        var exceeded = false
        val text =
            runCatching {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val maxBytes = MicCalibrationParser.MAX_FILE_BYTES
                    val buffer = ByteArray(8192)
                    val out = ByteArrayOutputStream()
                    var total = 0
                    var read = stream.read(buffer)
                    while (read != -1 && !exceeded) {
                        total += read
                        if (total > maxBytes) {
                            exceeded = true
                        } else {
                            out.write(buffer, 0, read)
                            read = stream.read(buffer)
                        }
                    }
                    if (exceeded) null else out.toByteArray().toString(Charsets.UTF_8)
                }
            }.getOrNull()
        when {
            exceeded -> viewModel.showBanner("Calibration file exceeds 2 MB limit.")
            text != null -> {
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "ExternalMic.cal"
                viewModel.importMicCalibration(name, text)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun decodeScaledBitmap(uri: Uri): Bitmap? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    val maxSide = maxOf(info.size.width, info.size.height)
                    if (maxSide > 1024) {
                        val scale = 1024f / maxSide.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                MediaStore.Images.Media.getBitmap(contentResolver, uri)
            }
        }.getOrNull()

    private fun shareSweepWav() {
        val wavFile = StudioAudioHardware.writeSweepWavToCache(this)
        shareFile(wavFile, "audio/wav", "Share Log-Sine Sweep WAV")
    }

    private fun shareCsvExport() {
        val csv = viewModel.buildActiveCsv() ?: return
        val outDir = File(cacheDir, "echoroom_exports").apply { mkdirs() }
        val file = File(outDir, "echoroom_rt60_bands.csv")
        file.writeText(csv)
        shareFile(file, "text/csv", "Share Octave RT60 CSV")
    }

    private fun sharePdfReport() {
        val state = viewModel.uiState.value
        val activePlan = state.treatmentPlans.firstOrNull { it.roomId == state.activeRoom.id }
        val pdfFile =
            AcousticPdfReportWriter.generateReportPdf(
                context = this,
                input = AcousticReportInput(
                    room = state.activeRoom,
                    measurement = state.activeMeasurement,
                    modes = state.roomModes,
                    strikes = state.reflectionStrikes,
                    plan = activePlan,
                ),
            )
        shareFile(pdfFile, "application/pdf", "Share Branded Acoustic Report PDF")
    }

    private fun shareTextSummary() {
        val summary = viewModel.buildActiveTextSummary()
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "EchoRoom Acoustic Brief")
                putExtra(Intent.EXTRA_TEXT, summary)
            }
        startActivity(Intent.createChooser(intent, "Share Acoustic Summary"))
    }

    private fun shareFile(
        file: File,
        mimeType: String,
        chooserTitle: String,
    ) {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
