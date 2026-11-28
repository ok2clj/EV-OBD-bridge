// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import com.google.gson.JsonParser

class CoreTest {
 private fun profile(id: String="zoe_ze50") = Profile.parse(File("../app/src/main/assets/profiles/$id.json").readText())
 @Test fun allBundledProfilesValidate() {
  val profiles=File("../app/src/main/assets/profiles").listFiles()!!.map { Profile.parse(it.readText()) }
  assertEquals(4,profiles.size)
  assertEquals(setOf("zoe_ze50","zoe_ze40","vw_id4","skoda_enyaq_gen1"),profiles.map{it.id}.toSet())
 }
 @Test fun readOnlyPolicyBlocksWritesResetsAndTesterPresent() {
  val p=profile()
  listOf("2E90020000","1101","3E00","1003","ATZ","ATD","ATBI","ATMA","229002\r2E90020000","ATSH7DF").forEach { assertFalse(it,ReadOnlyPolicy.allows(it,p)) }
  listOf("229002","ATSHDADBF1","ATCP18","ATCRA18DAF1DB","ATRV").forEach { assertTrue(it,ReadOnlyPolicy.allows(it,p)) }
 }
 @Test fun profileRejectsInjectedCommandsAndNonFiniteScale() {
  val json=File("../app/src/main/assets/profiles/zoe_ze50.json").readText()
  listOf(json.replace("229002","2E9002"),json.replace("18DADBF1","18DADBF1\\rATZ"),json.replace("0.01","1e999")).forEach { assertThrows(IllegalArgumentException::class.java) { Profile.parse(it) } }
 }
 @Test fun zoe50ScalingAndEchoHandling() {
  val m=profile().metrics.first()
  assertEquals(67.5,Elm.decode("229002\r62 90 02 1A 5E\r>",m)!!,0.0001)
 }
 @Test fun zoe40Scaling() { assertEquals(80.0,Elm.decode("6220020FA0>",profile("zoe_ze40").metrics.first())!!,0.0001) }
 @Test fun obdbId4PublishedFixtureAfterCafHeaderRemoval() {
  // OBDb 2021 fixture 17FE007B0462028CAE (CC BY-SA 4.0), see THIRD_PARTY.md.
  assertEquals(70.76522,Elm.decode("62028CAE>",profile("vw_id4").metrics.first())!!,0.00001)
 }
 @Test fun malformedNegativeTruncatedOutOfRangeAndAmbiguousRepliesAreMissing() {
  val m=profile().metrics.first()
  listOf("NO DATA>","7F2231>","6290021A>","629002FFFF>","629002GGGG>","NO DATA\r6290021A5E>","6290021A5E\r6290021A5E>","0:6290021A5E>","18DAF1DB056290021A5E>").forEach { assertNull(it,Elm.decode(it,m)) }
 }
 @Test fun voltageAndFailClosedProtection() {
  assertEquals(12.6,Elm.voltage("ATRV\r12.6V\r>")!!,0.01)
  assertNull(Elm.voltage("NO DATA>"))
  assertNull(Elm.voltage("112.6V>"))
  assertNull(Elm.voltage("12.6V\r13.1V>"))
  val g=SessionGuard(1000)
  assertEquals(StopReason.UNKNOWN_VOLTAGE,g.beforePoll(1001,null))
  assertEquals(StopReason.LOW_VOLTAGE,g.beforePoll(1001,12.1))
  assertNull(g.beforePoll(1001,12.2))
  assertEquals(StopReason.SESSION_LIMIT,g.beforePoll(901000,14.0))
 }
 @Test fun noResponseStopsAndSuccessResetsCounter() {
  val g=SessionGuard(0)
  assertNull(g.response(false));assertNull(g.response(false));assertNull(g.response(true))
  assertNull(g.response(false));assertNull(g.response(false));assertEquals(StopReason.NO_RESPONSE,g.response(false))
 }
 @Test fun discoverySeparatesDemoVehiclesAndInstallations() {
  val p=profile();val a=Discovery.node("a".repeat(32),p,false);val b=Discovery.node("a".repeat(32),p,true)
  assertNotEquals(a,b);assertNotEquals(a,Discovery.node("b".repeat(32),p,false))
  val config=JsonParser.parseString(Discovery.config(b,p,p.metrics.first(),true)).asJsonObject
  assertEquals("evobd/$b/availability",config["availability_topic"].asString)
  assertTrue(config["name"].asString.endsWith("(Demo)"))
  assertEquals(120,config["expire_after"].asInt)
 }
}
