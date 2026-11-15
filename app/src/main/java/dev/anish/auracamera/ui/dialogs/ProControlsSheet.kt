/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui.dialogs

import android.app.Activity
import android.content.Context
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.materialswitch.MaterialSwitch
import dev.anish.auracamera.R
import dev.anish.auracamera.ext.mapToRange
import dev.anish.auracamera.models.ManualControlMath
import dev.anish.auracamera.models.ManualControlRanges
import dev.anish.auracamera.models.ManualControlState
import dev.anish.auracamera.models.WhiteBalancePreset
import dev.anish.auracamera.ui.views.HistogramView
import dev.anish.auracamera.ui.views.HorizontalSlider
import dev.anish.auracamera.utils.Haptics
import dev.anish.auracamera.utils.HistogramCalculator
import dev.anish.auracamera.viewmodels.CameraViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pro controls that can be applied without leaving the camera session.
 *
 * Exposure compensation and white balance use CameraX/Camera2 controls.
 * Manual ISO, shutter speed and focus are overlaid through Camera2 interop,
 * and a small luma histogram is sampled from the live preview.
 */
class ProControlsSheet(
    context: Context,
    private val viewModel: CameraViewModel,
    private val previewView: TextureView,
) : BottomSheetDialog(context, R.style.Theme_Aura_BottomSheetDialog) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val appContext: Context = context

    private val exposureSlider: HorizontalSlider
    private val histogramView: HistogramView
    private val manualExposureSectionLabel: TextView
    private val manualExposureCard: View
    private val manualExposureNote: View
    private val manualExposureSwitch: MaterialSwitch
    private val isoSlider: HorizontalSlider
    private val isoValue: TextView
    private val shutterSlider: HorizontalSlider
    private val shutterValue: TextView
    private val manualFocusSectionLabel: TextView
    private val manualFocusCard: View
    private val manualFocusNote: View
    private val manualFocusSwitch: MaterialSwitch
    private val focusSlider: HorizontalSlider
    private val focusValue: TextView
    private val whiteBalanceChips: Map<WhiteBalancePreset, Chip>
    private val resetButton: MaterialButton
    private val closeButton: ImageButton

    private var manualRanges = ManualControlRanges()
    private var updatingManualUi = false

    init {
        val root = LayoutInflater.from(context).inflate(R.layout.pro_controls_sheet, null)
        setContentView(root)

        exposureSlider = root.findViewById(R.id.proExposureSlider)
        histogramView = root.findViewById(R.id.proHistogramView)
        manualExposureSectionLabel = root.findViewById(R.id.proManualExposureSectionLabel)
        manualExposureCard = root.findViewById(R.id.proManualExposureCard)
        manualExposureNote = root.findViewById(R.id.proManualExposureNote)
        manualExposureSwitch = root.findViewById(R.id.proManualExposureSwitch)
        isoSlider = root.findViewById(R.id.proIsoSlider)
        isoValue = root.findViewById(R.id.proIsoValue)
        shutterSlider = root.findViewById(R.id.proShutterSlider)
        shutterValue = root.findViewById(R.id.proShutterValue)
        manualFocusSectionLabel = root.findViewById(R.id.proManualFocusSectionLabel)
        manualFocusCard = root.findViewById(R.id.proManualFocusCard)
        manualFocusNote = root.findViewById(R.id.proManualFocusNote)
        manualFocusSwitch = root.findViewById(R.id.proManualFocusSwitch)
        focusSlider = root.findViewById(R.id.proFocusSlider)
        focusValue = root.findViewById(R.id.proFocusValue)
        resetButton = root.findViewById(R.id.proResetButton)
        closeButton = root.findViewById(R.id.proCloseButton)

        whiteBalanceChips = mapOf(
            WhiteBalancePreset.AUTO to root.findViewById(R.id.chipWhiteBalanceAuto),
            WhiteBalancePreset.DAYLIGHT to root.findViewById(R.id.chipWhiteBalanceDaylight),
            WhiteBalancePreset.CLOUDY to root.findViewById(R.id.chipWhiteBalanceCloudy),
            WhiteBalancePreset.INCANDESCENT to root.findViewById(R.id.chipWhiteBalanceIncandescent),
            WhiteBalancePreset.FLUORESCENT to root.findViewById(R.id.chipWhiteBalanceFluorescent),
        )

        setupControls()
        observe()
        startHistogram()
    }

    override fun show() {
        super.show()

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

    private fun setupControls() {
        whiteBalanceChips.forEach { (preset, chip) ->
            chip.setOnClickListener {
                Haptics.tick(chip)
                viewModel.setWhiteBalancePreset(preset)
            }
        }

        manualExposureSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingManualUi) {
                return@setOnCheckedChangeListener
            }
            Haptics.tick(manualExposureSwitch)
            viewModel.setManualExposureEnabled(checked)
        }

        manualFocusSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingManualUi) {
                return@setOnCheckedChangeListener
            }
            Haptics.tick(manualFocusSwitch)
            viewModel.setManualFocusEnabled(checked)
        }

        isoSlider.onProgressChangedByUser = { progress ->
            manualRanges.iso?.let { range ->
                viewModel.setManualIso(ManualControlMath.isoForProgress(progress, range))
            }
        }

        shutterSlider.onProgressChangedByUser = { progress ->
            manualRanges.exposureTimeNanos?.let { range ->
                viewModel.setManualExposureTime(
                    ManualControlMath.exposureTimeForProgress(progress, range)
                )
            }
        }

        focusSlider.onProgressChangedByUser = { progress ->
            manualRanges.minimumFocusDistance?.let { minimumFocusDistance ->
                viewModel.setManualFocusDistance(
                    ManualControlMath.focusDistanceForProgress(progress, minimumFocusDistance)
                )
            }
        }

        resetButton.setOnClickListener {
            Haptics.tick(it)
            viewModel.setExposureCompensationLevel(0.5f)
            viewModel.setWhiteBalancePreset(WhiteBalancePreset.AUTO)
            viewModel.resetManualControls()
        }

        closeButton.setOnClickListener {
            Haptics.tick(it)
            dismiss()
        }
    }

    private fun observe() {
        scope.launch {
            viewModel.exposureCompensationRangeToLevel.collect { (range, level) ->
                exposureSlider.steps = (range.endInclusive - range.start).coerceAtLeast(0)
                exposureSlider.progress = level
                exposureSlider.textFormatter = { value ->
                    val ev = Int.mapToRange(range, value)
                    when (ev) {
                        0 -> "0"
                        else -> if (ev > 0) "+$ev" else ev.toString()
                    }
                }
                exposureSlider.onProgressChangedByUser = { value ->
                    viewModel.setExposureCompensationLevel(value)
                }
            }
        }

        scope.launch {
            viewModel.whiteBalancePreset.collect { preset ->
                whiteBalanceChips[preset]?.isChecked = true
            }
        }

        scope.launch {
            combine(
                viewModel.manualControlRanges,
                viewModel.manualControl,
            ) { ranges, manual ->
                ranges to manual
            }.collect { (ranges, manual) ->
                manualRanges = ranges
                renderManualState(ranges, manual)
            }
        }
    }

    private fun renderManualState(
        ranges: ManualControlRanges,
        manual: ManualControlState,
    ) {
        updatingManualUi = true
        try {
            manualExposureCard.visibility = if (ranges.supportsExposure) {
                View.VISIBLE
            } else {
                View.GONE
            }
            manualExposureSectionLabel.visibility = manualExposureCard.visibility
            manualExposureNote.visibility = manualExposureCard.visibility
            manualFocusCard.visibility = if (ranges.supportsFocus) {
                View.VISIBLE
            } else {
                View.GONE
            }
            manualFocusSectionLabel.visibility = manualFocusCard.visibility
            manualFocusNote.visibility = manualFocusCard.visibility

            manualExposureSwitch.isChecked = manual.exposureEnabled
            manualExposureSwitch.isEnabled = ranges.supportsExposure
            manualFocusSwitch.isChecked = manual.focusEnabled
            manualFocusSwitch.isEnabled = ranges.supportsFocus

            isoSlider.isEnabled = manual.exposureEnabled && ranges.iso != null
            shutterSlider.isEnabled = manual.exposureEnabled && ranges.exposureTimeNanos != null
            focusSlider.isEnabled = manual.focusEnabled && ranges.minimumFocusDistance != null
            exposureSlider.isEnabled = !manual.exposureEnabled

            ranges.iso?.let { range ->
                isoSlider.progress = ManualControlMath.progressForIso(manual.iso, range)
                isoSlider.textFormatter = { progress ->
                    ManualControlMath.formatIso(
                        ManualControlMath.isoForProgress(progress, range)
                    )
                }
                isoValue.text = if (manual.exposureEnabled) {
                    ManualControlMath.formatIso(manual.iso)
                } else {
                    context.getString(R.string.pro_manual_auto)
                }
            }

            ranges.exposureTimeNanos?.let { range ->
                shutterSlider.progress = ManualControlMath.progressForExposureTime(
                    manual.exposureTimeNanos,
                    range,
                )
                shutterSlider.textFormatter = { progress ->
                    ManualControlMath.formatExposureTime(
                        ManualControlMath.exposureTimeForProgress(progress, range)
                    )
                }
                shutterValue.text = if (manual.exposureEnabled) {
                    ManualControlMath.formatExposureTime(manual.exposureTimeNanos)
                } else {
                    context.getString(R.string.pro_manual_auto)
                }
            }

            ranges.minimumFocusDistance?.let { minimumFocusDistance ->
                focusSlider.progress = ManualControlMath.progressForFocusDistance(
                    manual.focusDistanceDiopters,
                    minimumFocusDistance,
                )
                focusSlider.textFormatter = { progress ->
                    ManualControlMath.formatFocusDistance(
                        ManualControlMath.focusDistanceForProgress(
                            progress,
                            minimumFocusDistance,
                        )
                    )
                }
                focusValue.text = if (manual.focusEnabled) {
                    ManualControlMath.formatFocusDistance(manual.focusDistanceDiopters)
                } else {
                    context.getString(R.string.pro_manual_auto)
                }
            }
        } finally {
            updatingManualUi = false
        }
    }

    private fun startHistogram() {
        scope.launch {
            while (isActive) {
                if (!isShowing || !previewView.isShown) {
                    delay(HISTOGRAM_INTERVAL_MS)
                    continue
                }

                val bitmap = runCatching {
                    if (previewView.isAvailable) {
                        previewView.getBitmap(HISTOGRAM_SIZE, HISTOGRAM_SIZE)
                    } else {
                        null
                    }
                }.getOrNull()

                if (bitmap != null) {
                    val pixels = IntArray(bitmap.width * bitmap.height)
                    bitmap.getPixels(
                        pixels,
                        0,
                        bitmap.width,
                        0,
                        0,
                        bitmap.width,
                        bitmap.height,
                    )
                    bitmap.recycle()

                    val histogram = withContext(Dispatchers.Default) {
                        HistogramCalculator.calculate(pixels)
                    }
                    histogramView.setHistogram(histogram)
                }

                delay(HISTOGRAM_INTERVAL_MS)
            }
        }
    }

    companion object {
        private const val HISTOGRAM_SIZE = 96
        private const val HISTOGRAM_INTERVAL_MS = 300L
    }
}
