// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import com.google.gson.JsonParser
class ExpandedMetricsTest {
 private fun profile(id:String)=Profile.parse(File("../app/src/main/assets/profiles/$id.json").readText())
 @Test fun unsigned32CurrentOffsetAndSentinelRejection() {
  val z=profile("zoe_ze50").metrics.first{it.id=="battery_current"}
  assertEquals(-20.0,Elm.decode("62900D0000B860>",z)!!,0.001)
  val m=profile("vw_id4").metrics.first{it.id=="battery_current_alt"}
  assertEquals(-20.0,Elm.decode("621E3E00024220>",m)!!,0.001)
  assertNull(Elm.decode("621E3EFFFFFFFF>",m))
 }
 @Test fun odometerAndDefaultsStayCorrect() {
  val p=profile("zoe_ze40");val m=p.metrics.first{it.id=="odometer"}
  assertEquals(85000.0,Elm.decode("622006014C08>",m)!!,0.001)
  assertEquals(setOf("soc","soh"),Polling.metrics(p,"").map{it.id}.toSet())
  val cfg=JsonParser.parseString(Discovery.config("node",p,m,false)).asJsonObject
  assertEquals("total_increasing",cfg["state_class"].asString)
 }
 @Test fun offsetTemperatureAndEnergyDiscovery() {
  val m=profile("skoda_enyaq_gen1").metrics.first{it.id=="temperature_inlet"}
  assertEquals(-10.0,Elm.decode("62189D0580FD80>",m)!!,0.001)
  val p=profile("zoe_ze40");val e=p.metrics.first{it.id=="available_energy"}
  val cfg=JsonParser.parseString(Discovery.config("node",p,e,false)).asJsonObject
  assertEquals("energy_storage",cfg["device_class"].asString)
 }
}
