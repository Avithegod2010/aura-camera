/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isSelected
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives the Pixel-style mode carousel: Photo -> Video -> Portrait -> Night ->
 * Photo.
 *
 * Portrait and Night are CameraX extension effects. A device without an
 * extension implementation (the AOSP emulator images used in CI) reports those
 * modes as unsupported, and the carousel disables their labels on purpose. The
 * test therefore asserts a switch for every label the camera advertises and
 * asserts that an unsupported label cannot drag the carousel away from the
 * active mode. On hardware with extensions, which includes the Galaxy S26 the
 * app is developed against, both labels are enabled and have to switch.
 */
@RunWith(AndroidJUnit4::class)
class CameraModeSelectorTest {

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        android.Manifest.permission.CAMERA,
        android.Manifest.permission.RECORD_AUDIO,
    )

    @Test
    fun modeCarouselSelectsEachSupportedModeAndReturnsToPhoto() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val photo = context.getString(R.string.camera_mode_photo)
        val video = context.getString(R.string.camera_mode_video)
        val portrait = context.getString(R.string.camera_style_portrait)
        val night = context.getString(R.string.camera_style_night)

        launchCamera().use { scenario ->
            // The carousel only knows which extension effects exist once the
            // camera configuration has been bound, so wait for the preview.
            awaitPreviewReady(scenario)

            // Photo is the mode the camera opens in.
            awaitModeSelected(scenario, photo)
            assertResumed(scenario)

            val portraitSupported = isModeLabelEnabled(scenario, portrait)
            val nightSupported = isModeLabelEnabled(scenario, night)
            Log.i(
                LOG_TAG,
                "CameraX extensions on this device: Portrait=$portraitSupported " +
                    "Night=$nightSupported",
            )
            println(
                "CameraModeSelectorTest: Portrait supported=$portraitSupported " +
                    "Night supported=$nightSupported",
            )

            selectMode(scenario, video)
            selectMode(scenario, portrait)
            selectMode(scenario, night)

            // Back to Photo. On a device with extensions this is the
            // Night -> Photo transition that used to leave the carousel stuck
            // on Night with a dead extension handler.
            selectMode(scenario, photo)

            assertEquals(
                "The carousel must end on Photo only",
                listOf(photo),
                selectedModeLabels(scenario),
            )
            assertCameraScreenVisible()
            assertResumed(scenario)
        }
    }

    private fun selectMode(
        scenario: ActivityScenario<Activity>,
        label: String,
    ) {
        scenario.onActivity { activity ->
            assertNotNull(
                "The mode carousel has no \"$label\" label",
                modeLabel(activity, label),
            )
        }
        scrollModeLabelIntoView(scenario, label)

        if (isModeLabelEnabled(scenario, label)) {
            onView(modeLabelMatcher(label)).perform(click())
            awaitModeSelected(scenario, label)
            onView(modeLabelMatcher(label)).check(matches(isSelected()))
            assertResumed(scenario)
            return
        }

        // The camera cannot run this CameraX extension effect, so the label is
        // disabled. Tapping it must be inert: no session rebind, no selection
        // moved away from the mode the user is actually in.
        val selectedBefore = selectedModeLabels(scenario)
        onView(modeLabelMatcher(label)).perform(click())
        assertEquals(
            "Tapping the disabled \"$label\" label must not change the selection",
            selectedBefore,
            selectedModeLabels(scenario),
        )
        assertResumed(scenario)
    }

    private companion object {
        const val LOG_TAG = "CameraModeSelectorTest"
    }
}
