/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera

import android.annotation.SuppressLint
import android.app.Application
import androidx.camera.camera2.internal.CameraCompatibilityFilter
import androidx.preference.PreferenceManager
import kotlinx.coroutines.MainScope
import dev.anish.auracamera.repositories.CameraRepository
import dev.anish.auracamera.repositories.MediaRepository
import dev.anish.auracamera.repositories.OverlaysRepository
import dev.anish.auracamera.repositories.PreferencesRepository
import dev.anish.auracamera.utils.Haptics

class ApertureApplication : Application() {
    private val coroutineScope = MainScope()

    val cameraRepository by lazy { CameraRepository(this, coroutineScope, overlaysRepository) }
    val mediaRepository by lazy { MediaRepository(this) }
    val overlaysRepository by lazy { OverlaysRepository(this) }
    val preferencesRepository by lazy { PreferencesRepository(this, coroutineScope) }

    @SuppressLint("RestrictedApi")
    override fun onCreate() {
        super.onCreate()

        // Set backward compatible camera ids
        CameraCompatibilityFilter.setBackwardCompatibleCameraIds(
            overlaysRepository.backwardCompatibleCameraIds.asList()
        )

        // Haptics are frequent in the camera; keep the preference in memory so
        // every control can honour it without a SharedPreferences lookup.
        Haptics.enabled = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean("haptics", true)
    }
}
