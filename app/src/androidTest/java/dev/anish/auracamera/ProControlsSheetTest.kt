/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera

import android.app.Activity
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Pro controls sheet is a `BottomSheetDialog`, so it lives in its own window
 * (`isDialog()` root) and is dismissed with an animation.
 */
@RunWith(AndroidJUnit4::class)
class ProControlsSheetTest {

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        android.Manifest.permission.CAMERA,
        android.Manifest.permission.RECORD_AUDIO,
    )

    @Test
    fun proControlOpensTheSheetAndDismissingItReturnsToTheCamera() {
        launchCamera().use { scenario ->
            assertResumed(scenario)
            assertCameraScreenVisible()

            onView(withId(R.id.proButton)).perform(click())

            // The close button and the live histogram are both at the top of the
            // sheet, so they are on screen without scrolling the NestedScrollView.
            onView(withId(R.id.proCloseButton)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withId(R.id.proHistogramView)).inRoot(isDialog()).check(matches(isDisplayed()))
            assertResumed(scenario)

            // The sheet is a dialog window, so it holds input focus while it is up.
            // Waiting for that makes the dismissal check below mean "the sheet
            // window is gone" rather than "something else happened".
            awaitWindowFocus(scenario, focused = false, description = "the Pro sheet to take focus")

            onView(withId(R.id.proCloseButton)).inRoot(isDialog()).perform(click())

            // Deliberately not an Espresso assertion: the sheet's live histogram
            // keeps posting delayed main-thread work, so Espresso never reaches
            // idle while the sheet is animating away and any bounded idling
            // timeout throws AppNotIdleException. Window focus moves back to the
            // activity exactly when the dialog window is removed.
            awaitWindowFocus(scenario, focused = true, description = "the Pro sheet window to close")

            assertCameraScreenVisible()
            assertResumed(scenario)
        }
    }

    private fun awaitWindowFocus(
        scenario: ActivityScenario<Activity>,
        focused: Boolean,
        description: String,
    ) {
        awaitCondition(scenario, description) { activity ->
            activity.window.decorView.hasWindowFocus() == focused
        }
    }
}
