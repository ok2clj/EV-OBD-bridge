// SPDX-License-Identifier: GPL-3.0-or-later
// Evidence facts adapted from CanZE GPL-3.0+ and OBDb CC BY-SA 4.0; see THIRD_PARTY.md.
package cz.ok2clj.evobdbridge.core
import com.google.gson.JsonParser
import java.io.File
import org.junit.Assert.*
import org.junit.Test
class MappingEvidenceTest {
 @Test fun everyShippedMetricMatchesPinnedSourceFormulaAndLayout() {
  val rows=JsonParser.parseString(checkNotNull(javaClass.getResource("/parameter-evidence-0.3.json")).readText()).asJsonArray
  val profiles=File("../app/src/main/assets/profiles").listFiles()!!.map{Profile.parse(it.readText())}.associateBy{it.id}
  assertEquals(profiles.values.sumOf{it.metrics.size},rows.size())
  rows.forEach { row ->
   val e=row.asJsonObject;val m=profiles.getValue(e["profile"].asString).metrics.single{it.id==e["id"].asString}
   assertEquals(e["request"].asString,m.request);assertEquals(e["responseHeader"].asString,m.responseHeader)
   assertEquals(e["header"].asString,m.header)
   assertEquals(e["offset"].asInt,m.offset);assertEquals(e["bytes"].asInt,m.bytes)
   assertEquals(e["mul"].asDouble/e["div"].asDouble,m.scale,1e-12);assertEquals(e["add"].asDouble,m.add,1e-12)
   assertEquals(e["signed"].asBoolean,m.signed)
  }
 }
}
