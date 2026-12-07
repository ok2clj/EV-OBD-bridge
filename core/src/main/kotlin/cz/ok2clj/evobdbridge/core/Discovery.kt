// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core
import com.google.gson.Gson
object Discovery {
 fun node(installation: String, profile: Profile, demo: Boolean): String {
  require(installation.matches(Regex("[a-f0-9]{32}")))
  return "evobd_${installation}_${profile.id}" + if (demo) "_demo" else ""
 }
 fun config(node: String, profile: Profile, metric: Metric, demo: Boolean, expirySeconds: Int = 120): String = Gson().toJson(buildMap<String, Any> {
  put("name", metric.name + if (demo) " (Demo)" else "")
  put("unique_id", "${node}_${metric.id}")
  put("state_topic", "evobd/$node/state")
  put("value_template", "{{ value_json.${metric.id} }}")
  put("availability_topic", "evobd/$node/availability")
  put("expire_after", expirySeconds)
  if(metric.unit.isNotBlank()) put("unit_of_measurement", metric.unit)
  if (metric.deviceClass.isNotBlank()) put("device_class", metric.deviceClass)
  put("state_class", if(metric.id == "odometer") "total_increasing" else "measurement")
  put("device", mapOf("identifiers" to listOf(node), "name" to (profile.name + if (demo) " Demo" else ""), "manufacturer" to "EV OBD Bridge", "model" to profile.id, "sw_version" to "0.3.0-alpha01"))
 })
}
