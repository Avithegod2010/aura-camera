/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui.dialogs

import android.content.Context
import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ImageButton
import androidx.camera.core.AspectRatio
import androidx.camera.extensions.ExtensionMode
import androidx.camera.video.Quality
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.materialswitch.MaterialSwitch
import dev.anish.auracamera.R
import dev.anish.auracamera.models.CameraMode
import dev.anish.auracamera.models.FrameRate
import dev.anish.auracamera.models.GridMode
import dev.anish.auracamera.models.TimerMode
import dev.anish.auracamera.models.VideoDynamicRange
import dev.anish.auracamera.utils.Haptics
import dev.anish.auracamera.viewmodels.CameraViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Pixel-style quick settings sheet.
 *
 * The sheet deliberately mirrors the camera's most-used controls instead of
 * dumping every preference onto the viewfinder. The full preference screen is
 * still one tap away.
 */
class CameraSettingsSheet(
    context: Context,
    private val viewModel: CameraViewModel,
    private val onOpenAllSettings: () -> Unit,
) : BottomSheetDialog(context, R.style.Theme_Aura_BottomSheetDialog) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val appContext: Context = context

    private val chipAuto: Chip
    private val chipHdr: Chip
    private val chipNight: Chip
    private val chipPortrait: Chip
    private val chipFaceRetouch: Chip
    private val chipNone: Chip

    private val aspectRatioRow: LinearLayout
    private val aspectRatioValue: TextView
    private val pixelLookRow: LinearLayout
    private val pixelLookSwitch: MaterialSwitch
    private val photoSection: LinearLayout
    private val sheetModeLabel: TextView
    private val timerRow: LinearLayout
    private val timerValue: TextView
    private val gridRow: LinearLayout
    private val gridValue: TextView
    private val scanQrRow: LinearLayout
    private val videoSection: LinearLayout
    private val videoQualityRow: LinearLayout
    private val videoQualityValue: TextView
    private val videoFrameRateRow: LinearLayout
    private val videoFrameRateValue: TextView
    private val videoDynamicRangeRow: LinearLayout
    private val videoDynamicRangeValue: TextView
    private val micRow: LinearLayout
    private val micValue: TextView
    private val allSettingsButton: MaterialButton
    private val closeButton: ImageButton

    init {
        val root = LayoutInflater.from(context).inflate(R.layout.camera_settings_sheet, null)
        setContentView(root)

        chipAuto = root.findViewById(R.id.chipEffectAuto)
        chipHdr = root.findViewById(R.id.chipEffectHdr)
        chipNight = root.findViewById(R.id.chipEffectNight)
        chipPortrait = root.findViewById(R.id.chipEffectPortrait)
        chipFaceRetouch = root.findViewById(R.id.chipEffectFaceRetouch)
        chipNone = root.findViewById(R.id.chipEffectNone)

        aspectRatioRow = root.findViewById(R.id.aspectRatioRow)
        aspectRatioValue = root.findViewById(R.id.aspectRatioValue)
        pixelLookRow = root.findViewById(R.id.pixelLookRow)
        pixelLookSwitch = root.findViewById(R.id.pixelLookSwitch)
        photoSection = root.findViewById(R.id.photoSection)
        sheetModeLabel = root.findViewById(R.id.sheetModeLabel)
        timerRow = root.findViewById(R.id.timerRow)
        timerValue = root.findViewById(R.id.timerValue)
        gridRow = root.findViewById(R.id.gridRow)
        gridValue = root.findViewById(R.id.gridValue)
        scanQrRow = root.findViewById(R.id.scanQrRow)
        videoSection = root.findViewById(R.id.videoSection)
        videoQualityRow = root.findViewById(R.id.videoQualityRow)
        videoQualityValue = root.findViewById(R.id.videoQualityValue)
        videoFrameRateRow = root.findViewById(R.id.videoFrameRateRow)
        videoFrameRateValue = root.findViewById(R.id.videoFrameRateValue)
        videoDynamicRangeRow = root.findViewById(R.id.videoDynamicRangeRow)
        videoDynamicRangeValue = root.findViewById(R.id.videoDynamicRangeValue)
        micRow = root.findViewById(R.id.micRow)
        micValue = root.findViewById(R.id.micValue)
        allSettingsButton = root.findViewById(R.id.allSettingsButton)
        closeButton = root.findViewById(R.id.sheetCloseButton)

        setupChips()
        setupRows()
        observe()
    }

    override fun show() {
        super.show()

        // The sheet is a dialog window; keep its system bars dark and hide the
        // status bar so the sheet blends into the camera UI.
        (appContext as? Activity)?.window?.let { activityWindow ->
            WindowCompat.getInsetsController(activityWindow, activityWindow.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }

        window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
                hide(WindowInsetsCompat.Type.statusBars())
            }
        }

        findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.let {
            BottomSheetBehavior.from(it).apply {
                state = BottomSheetBehavior.STATE_EXPANDED
                skipCollapsed = true
            }
        }
    }

    override fun dismiss() {
        scope.cancel()
        super.dismiss()
    }

    private fun setupChips() {
        chipAuto.setOnClickListener { selectEffect(ExtensionMode.AUTO, it as Chip) }
        chipHdr.setOnClickListener { selectEffect(ExtensionMode.HDR, it as Chip) }
        chipNight.setOnClickListener { selectEffect(ExtensionMode.NIGHT, it as Chip) }
        chipPortrait.setOnClickListener { selectEffect(ExtensionMode.BOKEH, it as Chip) }
        chipFaceRetouch.setOnClickListener { selectEffect(ExtensionMode.FACE_RETOUCH, it as Chip) }
        chipNone.setOnClickListener { selectEffect(ExtensionMode.NONE, it as Chip) }
    }

    private fun selectEffect(@ExtensionMode.Mode effect: Int, chip: Chip) {
        Haptics.tick(chip)
        viewModel.setPhotoEffect(effect)
    }

    private fun setupRows() {
        aspectRatioRow.setOnClickListener {
            Haptics.tick(it)
            viewModel.cyclePhotoAspectRatio()
        }
        pixelLookRow.setOnClickListener {
            Haptics.tick(it)
            pixelLookSwitch.isChecked = !pixelLookSwitch.isChecked
        }
        pixelLookSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked != viewModel.pixelLookEnabled.value) {
                viewModel.setPixelLookEnabled(checked)
            }
        }
        timerRow.setOnClickListener {
            Haptics.tick(it)
            viewModel.toggleTimerMode()
        }
        gridRow.setOnClickListener {
            Haptics.tick(it)
            viewModel.cycleGridMode()
        }
        scanQrRow.setOnClickListener {
            Haptics.tick(it)
            dismiss()
            viewModel.setCameraMode(CameraMode.QR)
        }
        videoQualityRow.setOnClickListener {
            Haptics.tick(it)
            viewModel.cycleVideoQuality()
        }
        videoFrameRateRow.setOnClickListener {
            Haptics.tick(it)
            viewModel.cycleVideoFrameRate()
        }
        videoDynamicRangeRow.setOnClickListener {
            Haptics.tick(it)
            viewModel.cycleVideoDynamicRange()
        }
        micRow.setOnClickListener {
            Haptics.tick(it)
            viewModel.toggleVideoMicrophoneEnabled()
        }
        allSettingsButton.setOnClickListener {
            Haptics.tick(it)
            dismiss()
            onOpenAllSettings()
        }
        closeButton.setOnClickListener {
            Haptics.tick(it)
            dismiss()
        }
    }

    private fun observe() {
        scope.launch {
            viewModel.photoEffect.collectLatest { effect ->
                val chip = when (effect) {
                    ExtensionMode.AUTO -> chipAuto
                    ExtensionMode.HDR -> chipHdr
                    ExtensionMode.NIGHT -> chipNight
                    ExtensionMode.BOKEH -> chipPortrait
                    ExtensionMode.FACE_RETOUCH -> chipFaceRetouch
                    else -> chipNone
                }
                if (chip.isVisible) {
                    chip.isChecked = true
                }
            }
        }

        scope.launch {
            viewModel.cameraConfiguration.collectLatest { configuration ->
                val supported = configuration.camera.supportedExtensionModes
                chipAuto.isVisible = ExtensionMode.AUTO in supported
                chipHdr.isVisible = ExtensionMode.HDR in supported
                chipNight.isVisible = ExtensionMode.NIGHT in supported
                chipPortrait.isVisible = ExtensionMode.BOKEH in supported
                chipFaceRetouch.isVisible = ExtensionMode.FACE_RETOUCH in supported
                chipNone.isVisible = true
            }
        }

        scope.launch {
            viewModel.photoAspectRatio.collectLatest { aspectRatio ->
                aspectRatioValue.text = when (aspectRatio) {
                    AspectRatio.RATIO_4_3 -> appContext.getString(R.string.aspect_ratio_4_3)
                    AspectRatio.RATIO_16_9 -> appContext.getString(R.string.aspect_ratio_16_9)
                    else -> ""
                }
            }
        }

        scope.launch {
            viewModel.pixelLookEnabled.collectLatest { enabled ->
                if (pixelLookSwitch.isChecked != enabled) {
                    pixelLookSwitch.isChecked = enabled
                }
            }
        }

        scope.launch {
            viewModel.timerMode.collectLatest { timerMode ->
                timerValue.text = when (timerMode) {
                    TimerMode.OFF -> appContext.getString(R.string.timer_off)
                    TimerMode.ON_3S -> appContext.getString(R.string.timer_3)
                    TimerMode.ON_10S -> appContext.getString(R.string.timer_10)
                }
            }
        }

        scope.launch {
            viewModel.gridMode.collectLatest { gridMode ->
                gridValue.text = when (gridMode) {
                    GridMode.OFF -> appContext.getString(R.string.grid_off)
                    GridMode.ON_3 -> appContext.getString(R.string.grid_on_3)
                    GridMode.ON_4 -> appContext.getString(R.string.grid_on_4)
                    GridMode.ON_GOLDEN_RATIO -> appContext.getString(R.string.grid_on_goldenratio)
                }
            }
        }

        scope.launch {
            viewModel.cameraMode.collectLatest { cameraMode ->
                photoSection.isVisible = cameraMode == CameraMode.PHOTO
                videoSection.visibility = if (cameraMode == CameraMode.VIDEO) {
                    View.VISIBLE
                } else {
                    View.GONE
                }
                sheetModeLabel.setText(
                    when (cameraMode) {
                        CameraMode.PHOTO -> R.string.camera_mode_photo
                        CameraMode.VIDEO -> R.string.camera_mode_video
                        CameraMode.QR -> R.string.camera_mode_qr
                    }
                )
            }
        }

        scope.launch {
            viewModel.videoQuality.collectLatest { quality ->
                videoQualityValue.text = when (quality) {
                    Quality.SD -> appContext.getString(R.string.video_quality_sd)
                    Quality.HD -> appContext.getString(R.string.video_quality_hd)
                    Quality.FHD -> appContext.getString(R.string.video_quality_fhd)
                    Quality.QHD -> appContext.getString(R.string.video_quality_qhd)
                    Quality.UHD -> appContext.getString(R.string.video_quality_uhd)
                    else -> quality.toString()
                }
            }
        }

        scope.launch {
            viewModel.videoFrameRate.collectLatest { frameRate ->
                videoFrameRateValue.text = frameRate?.let {
                    appContext.getString(R.string.video_framerate_value, it.value)
                } ?: appContext.getString(R.string.video_framerate_auto)
            }
        }

        scope.launch {
            viewModel.videoDynamicRange.collectLatest { dynamicRange ->
                videoDynamicRangeValue.text = when (dynamicRange) {
                    VideoDynamicRange.SDR -> appContext.getString(R.string.video_dynamic_range_sdr)
                    VideoDynamicRange.HLG_10_BIT -> appContext.getString(R.string.video_dynamic_range_hlg_10_bit)
                    VideoDynamicRange.HDR10_10_BIT -> appContext.getString(R.string.video_dynamic_range_hdr10_10_bit)
                    VideoDynamicRange.HDR10_PLUS_10_BIT -> appContext.getString(R.string.video_dynamic_range_hdr10_plus_10_bit)
                    VideoDynamicRange.DOLBY_VISION_10_BIT -> appContext.getString(R.string.video_dynamic_range_dolby_vision_10_bit)
                    VideoDynamicRange.DOLBY_VISION_8_BIT -> appContext.getString(R.string.video_dynamic_range_dolby_vision_8_bit)
                }
            }
        }

        scope.launch {
            viewModel.videoMicMode.collectLatest { enabled ->
                micValue.text = if (enabled) {
                    appContext.getString(R.string.mic_on)
                } else {
                    appContext.getString(R.string.mic_off)
                }
            }
        }
    }
}
