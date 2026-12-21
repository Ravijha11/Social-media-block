package com.ravi.kavach

import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.graphics.asImageBitmap
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// हर screen की तस्वीर बनाता है: build/shots folder में PNG
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h890dp-xxhdpi")
class ScreenshotTest {
    private val day = 24L * 60 * 60 * 1000
    private val all = Category.entries.map { it.id }.toSet()

    private val idleNotReady = UiState(categories = all, goal = "Crack SBI PO 2027")
    private val idleReady = idleNotReady.copy(owner = true, secure = true, a11y = true, battery = true)
    private val active = idleReady.copy(
        active = true, remainingMs = 142 * day + 6 * 3_600_000 + 12 * 60_000, totalMs = 200 * day,
        count = 318, todayBlocks = 7, strongDays = 57,
        todayFocusMin = 150, focusStreak = 12, totalFocusMin = 6240,
    )

    @Before fun init() { LockStore.init(RuntimeEnvironment.getApplication()); Motion.enabled = false }

    private fun shot(name: String, state: UiState, tab: Tab) =
        captureRoboImage("build/shots/$name.png") { KavachTheme { AppScaffold(state, tab, {}, {}) } }

    @Test fun homeIdle() = shot("1_home_idle", idleNotReady, Tab.HOME)
    @Test fun homeReady() = shot("2_home_ready", idleReady, Tab.HOME)
    @Test fun homeActive() = shot("3_home_active", active, Tab.HOME)
    @Test fun focus() = shot("4_focus", active, Tab.FOCUS)
    @Test fun focusRunning() = shot("5_focus_running", active.copy(focusLeftMs = 31 * 60_000L + 24_000, focusLenMin = 50), Tab.FOCUS)
    @Test fun blocklist() = shot("6_blocklist", active, Tab.BLOCKLIST)
    @Test fun setup() = shot("7_setup", idleNotReady.copy(owner = true), Tab.SETUP)

    @Test fun blocked() = captureRoboImage("build/shots/8_blocked.png") {
        KavachTheme { BlockedContent("Instagram is blocked", 142, true, "Crack SBI PO 2027", 7) {} }
    }

    @Test fun blockedApp() = captureRoboImage("build/shots/8b_blocked_app.png") {
        val bmp = android.graphics.Bitmap.createBitmap(160, 160, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bmp).drawColor(android.graphics.Color.rgb(225, 48, 108))
        KavachTheme { BlockedContent("Instagram is blocked", 142, true, "Crack SBI PO 2027", 7, icon = bmp.asImageBitmap()) {} }
    }

    @Test fun sos() = captureRoboImage("build/shots/9_sos.png") {
        KavachTheme { SosContent(42, 0.85f, true, active) {} }
    }
}
