// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core
import org.junit.Assert.*
import org.junit.Test
import java.io.File
class PollingTest {
 private fun profile(id: String) = Profile.parse(File("../app/src/main/assets/profiles/$id.json").readText())
 @Test fun selectionKeepsOnlyKnownRequestedMetrics() {
  val p=profile("zoe_ze50")
  assertEquals(listOf("temperature_min","temperature_max"),Polling.metrics(p,"temperature_min,temperature_max,injected").map{it.id})
  assertFalse(Polling.metrics(p,"unknown").isEmpty())
  assertEquals(setOf("soc","pack_voltage","soh"),Polling.metrics(p,"").map{it.id}.toSet())
 }
 @Test fun periodValidationAndNoCatchUpBurst() {
  assertEquals(30,Polling.period("0"));assertEquals(30,Polling.period("garbage"))
  assertEquals(300,Polling.period("300"))
  assertEquals(28000L,Polling.waitMs(30,2000));assertEquals(500L,Polling.waitMs(5,8000))
  assertEquals(900,Polling.expiry(300))
 }
 @Test fun signedMebTemperatureAndSourceOffset() {
  val m=profile("vw_id4").metrics.first{it.id=="temperature_min"}
  assertEquals(-10.0,Elm.decode("621E0FFD80>",m)!!,0.001)
  assertNull(Elm.decode("621E0F7FFF>",m))
  val z=profile("zoe_ze50").metrics.first{it.id=="temperature_avg"}
  assertEquals(20.0,Elm.decode("62901203C0>",z)!!,0.001)
 }
}
