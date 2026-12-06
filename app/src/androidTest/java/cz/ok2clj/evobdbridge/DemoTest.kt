// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.*
import org.junit.Rule
import org.junit.Test
import org.junit.Before
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry

class DemoTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @Before fun allowTestNotifications() {
  if(Build.VERSION.SDK_INT >= 33) {
   InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
    "pm grant ${compose.activity.packageName} android.permission.POST_NOTIFICATIONS"
   ).use { it.readTextForTest() }
  }
 }
 private fun android.os.ParcelFileDescriptor.readTextForTest() {
  java.io.FileInputStream(fileDescriptor).use { it.readBytes() }
 }
 @Test fun demoStartsAndStopsWithoutBluetooth() {
  compose.onNodeWithText(compose.activity.getString(R.string.start)).performScrollTo().performClick()
  compose.waitUntil(10_000) { BridgeRuntime.state.value.values.isNotEmpty() }
  compose.onNodeWithText(compose.activity.getString(R.string.stop)).performScrollTo().performClick()
  compose.waitUntil(10_000) { !BridgeRuntime.state.value.running }
 }
 @Test fun readingMenuOffersValuesAndPeriod() {
  compose.onNodeWithText(compose.activity.getString(R.string.read_settings)).performScrollTo().performClick()
  compose.onNodeWithText(compose.activity.getString(R.string.period)).assertExists()
  compose.onNodeWithText("300 s").performScrollTo().assertExists()
  compose.onNodeWithText(compose.activity.getString(R.string.done)).performClick()
 }
}
