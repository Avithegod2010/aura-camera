/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withParent
import androidx.test.espresso.matcher.ViewMatchers.withText
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertEquals
import org.junit.Assert.fail

/**
 * Shared plumbing for the camera screen instrumentation tests.
 *
 * Everything here is driven by resource ids from `res/layout` plus the mode
 * labels the carousel renders, never by screen coordinates, so the tests keep
 * working when the Pixel-style UI is restyled.
 */

/**
 * How long a UI transition may take before the test gives up. CameraX binds
 * asynchronously on an emulator, so this is deliberately generous.
 */
internal const val UI_TIMEOUT_MS = 30_000L

private const val POLL_INTERVAL_MS = 50L

/**
 * Launches the camera the same way the launcher does, so the test exercises
 * the real `CameraLauncher` alias and not a test-only entry point.
 */
internal fun launchCamera(): ActivityScenario<Activity> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?: error("No launcher intent for ${context.packageName}")

    return ActivityScenario.launch<Activity>(launchIntent)
}

/** Polls [condition] on the main thread until it holds or [timeoutMs] expires. */
internal fun awaitCondition(
    scenario: ActivityScenario<Activity>,
    description: String,
    timeoutMs: Long = UI_TIMEOUT_MS,
    diagnostics: (Activity) -> String = { "" },
    condition: (Activity) -> Boolean,
) {
    val deadline = SystemClock.uptimeMillis() + timeoutMs

    while (SystemClock.uptimeMillis() < deadline) {
        var satisfied = false
        scenario.onActivity { activity -> satisfied = condition(activity) }
        if (satisfied) {
            return
        }
        SystemClock.sleep(POLL_INTERVAL_MS)
    }

    var state = ""
    scenario.onActivity { activity -> state = diagnostics(activity) }
    fail("Timed out after ${timeoutMs}ms waiting for $description. $state")
}

internal fun assertResumed(scenario: ActivityScenario<Activity>) {
    assertEquals(
        "The camera activity is no longer RESUMED",
        Lifecycle.State.RESUMED,
        scenario.state,
    )
}

/** The camera screen (carousel + shutter) is the activity's own window. */
internal fun assertCameraScreenVisible() {
    onView(withId(R.id.cameraModeSelectorLayout)).check(matches(isDisplayed()))
    onView(withId(R.id.shutterButton)).check(matches(isDisplayed()))
}

/**
 * Waits until the first preview frame has been drawn.
 *
 * `PreviewBlurView` covers the viewfinder from layout until CameraX delivers
 * the first frame, so an empty (or unbound) preview is never mistaken for a
 * ready camera. First frame is also the point where the activity has learned
 * which CameraX extension effects the camera supports, so it is the safe moment
 * to drive the carousel or the shutter.
 */
internal fun awaitPreviewReady(scenario: ActivityScenario<Activity>) {
    awaitCondition(
        scenario,
        "the camera preview to draw its first frame",
        diagnostics = { activity ->
            val preview = activity.findViewById<TextureView>(R.id.viewFinder)
            val blur = activity.findViewById<View>(R.id.previewBlurView)
            "viewFinder.isAvailable=${preview.isAvailable} " +
                "previewBlurVisibility=${blur.visibility}"
        },
    ) { activity ->
        val preview = activity.findViewById<TextureView>(R.id.viewFinder)
        val blur = activity.findViewById<View>(R.id.previewBlurView)
        preview.isAvailable && blur.visibility == View.GONE
    }
}

/** Every mode label the carousel currently renders, in carousel order. */
internal fun modeLabels(activity: Activity): List<TextView> {
    val row = activity.findViewById<LinearLayout>(R.id.cameraModeButtonsLinearLayout)
    return (0 until row.childCount).map { index -> row.getChildAt(index) as TextView }
}

internal fun modeLabel(activity: Activity, label: String): TextView? =
    modeLabels(activity).firstOrNull { it.text.toString() == label }

internal fun selectedModeLabels(activity: Activity): List<String> =
    modeLabels(activity).filter { it.isSelected }.map { it.text.toString() }

internal fun selectedModeLabels(scenario: ActivityScenario<Activity>): List<String> {
    var labels: List<String> = emptyList()
    scenario.onActivity { activity -> labels = selectedModeLabels(activity) }
    return labels
}

/** Matches the carousel label with this text, scoped to the carousel row. */
internal fun modeLabelMatcher(label: String): Matcher<View> = allOf(
    withParent(withId(R.id.cameraModeButtonsLinearLayout)),
    withText(label),
)

internal fun awaitModeSelected(scenario: ActivityScenario<Activity>, label: String) {
    awaitCondition(
        scenario,
        "\"$label\" to become the selected mode",
        diagnostics = { activity ->
            "selected=${selectedModeLabels(activity)}"
        },
    ) { activity ->
        modeLabel(activity, label)?.isSelected == true
    }
}

internal fun isModeLabelEnabled(scenario: ActivityScenario<Activity>, label: String): Boolean {
    var enabled = false
    scenario.onActivity { activity ->
        enabled = modeLabel(activity, label)?.isEnabled == true
    }
    return enabled
}

/**
 * Centres a mode label in the carousel before it is tapped.
 *
 * The carousel scrolls horizontally on narrow screens, and Espresso refuses to
 * tap a label that is less than 90% visible. Scrolling through the view API
 * keeps the test coordinate free.
 */
internal fun scrollModeLabelIntoView(scenario: ActivityScenario<Activity>, label: String) {
    scenario.onActivity { activity ->
        val scrollView = activity.findViewById<HorizontalScrollView>(R.id.modeScrollView)
        val row = activity.findViewById<LinearLayout>(R.id.cameraModeButtonsLinearLayout)
        val button = modeLabel(activity, label) ?: return@onActivity

        val centerInContent = row.left + button.left + button.width / 2
        val contentWidth = scrollView.getChildAt(0)?.width ?: 0
        val maxScroll = (contentWidth - scrollView.width).coerceAtLeast(0)
        val target = (centerInContent - scrollView.width / 2).coerceIn(0, maxScroll)

        // scrollTo also aborts any smooth scroll left over from a previous
        // selection, so the tap below cannot race the carousel animation.
        scrollView.scrollTo(target, 0)
    }
}
