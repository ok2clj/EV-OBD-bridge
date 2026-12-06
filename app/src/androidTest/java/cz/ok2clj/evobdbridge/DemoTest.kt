// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.*
import org.junit.Rule
import org.junit.Test

class DemoTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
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
