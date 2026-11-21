/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.os.Process
import android.os.SystemClock
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Regression test for 9a8f687: every shutter press used to crash the activity
 * with `TextureView doesn't support displaying a foreground drawable`, because
 * the capture flash was drawn on the TextureView. Nothing was written to DCIM.
 *
 * The test therefore does not just check that the screen survives the tap: it
 * waits for a new still to reach MediaStore, which can only happen once the
 * capture request has started and finished. The old code crashed on
 * `onCaptureStarted`, so it fails this test.
 */
@RunWith(AndroidJUnit4::class)
class ShutterCaptureRegressionTest {

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        android.Manifest.permission.CAMERA,
        android.Manifest.permission.RECORD_AUDIO,
    )

    @Test
    fun shutterPressCapturesAPhotoWithoutKillingTheActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val photosBefore = countStoredPhotos(context.contentResolver)

        launchCamera().use { scenario ->
            // Only press the shutter once the camera is actually streaming, so a
            // pass means a real capture ran rather than a no-op in an idle session.
            awaitPreviewReady(scenario)
            assertCameraScreenVisible()

            var activityBefore: Activity? = null
            scenario.onActivity { activity -> activityBefore = activity }
            assertNotNull("The camera activity was not created", activityBefore)

            // Instrumentation runs inside the camera process, so myPid() is the
            // process that used to die on the first capture.
            val processBefore = Process.myPid()

            onView(withId(R.id.shutterButton)).perform(click())

            awaitPhotoSaved(context.contentResolver, photosBefore)

            assertEquals(
                "The camera process restarted while capturing",
                processBefore,
                Process.myPid(),
            )

            scenario.onActivity { activity ->
                assertSame("The capture recreated the camera activity", activityBefore, activity)
            }

            assertCameraScreenVisible()
            assertResumed(scenario)
        }
    }

    /**
     * Counts the stills the app can see. Without `READ_MEDIA_IMAGES` a query only
     * returns media this app owns, which is exactly the photos it just captured.
     */
    private fun countStoredPhotos(resolver: ContentResolver): Int {
        val projection = arrayOf(MediaStore.Images.Media._ID)
        return resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            null,
        )?.use { cursor -> cursor.count } ?: 0
    }

    private fun awaitPhotoSaved(
        resolver: ContentResolver,
        photosBefore: Int,
        timeoutMs: Long = UI_TIMEOUT_MS,
    ) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        var photosAfter = photosBefore

        while (SystemClock.uptimeMillis() < deadline) {
            photosAfter = countStoredPhotos(resolver)
            if (photosAfter > photosBefore) {
                return
            }
            SystemClock.sleep(200L)
        }

        fail(
            "No still reached MediaStore after the shutter press " +
                "(photos before=$photosBefore, now=$photosAfter)",
        )
    }
}
