/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui.dialogs

import android.app.Activity
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import dev.anish.auracamera.R
import dev.anish.auracamera.ext.mapToRange
import dev.anish.auracamera.models.WhiteBalancePreset
import dev.anish.auracamera.ui.views.HorizontalSlider
import dev.anish.auracamera.utils.Haptics
import dev.anish.auracamera.viewmodels.CameraViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Pro controls that can be applied without leaving the camera session.
 *
 * Exposure uses CameraX's exposure compensation; white balance is locked with
 * Camera2's CONTROL_AWB_MODE. The rest of the Pro surface (manual ISO/shutter,
 * focus peaking and a histogram) needs a deeper camera2 pipeline and is kept
 * for a later milestone rather than faked here.
 */
class ProControlsSheet(
    context: Context,
    private val viewModel: CameraViewModel,
) : BottomSheetDialog(context, R.style.Theme_Aura_BottomSheetDialog) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val appContext: Context = context

    private val exposureSlider: HorizontalSlider
    private val whiteBalanceChips: Map<WhiteBalancePreset, Chip>
    private val resetButton: MaterialButton
    private val closeButton: ImageButton

    init {
        val root = LayoutInflater.from(context).inflate(R.layout.pro_controls_sheet, null)
        setContentView(root)

        exposureSlider = root.findViewById(R.id.proExposureSlider)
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

        resetButton.setOnClickListener {
            Haptics.tick(it)
            viewModel.setExposureCompensationLevel(0.5f)
            viewModel.setWhiteBalancePreset(WhiteBalancePreset.AUTO)
        }

        closeButton.setOnClickListener {
            Haptics.tick(it)
            dismiss()
        }
    }

    private fun observe() {
        scope.launch {
            viewModel.exposureCompensationRangeToLevel.collectLatest { (range, level) ->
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
            viewModel.whiteBalancePreset.collectLatest { preset ->
                whiteBalanceChips[preset]?.isChecked = true
            }
        }
    }
}
