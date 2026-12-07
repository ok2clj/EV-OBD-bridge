// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core

import com.google.gson.Gson

data class Source(val url: String, val revision: String, val license: String)
data class Metric(val id: String, val name: String, val request: String, val header: String,
 val responseHeader: String, val offset: Int, val bytes: Int, val scale: Double,
 val add: Double, val min: Double, val max: Double, val unit: String, val deviceClass: String,
 val demo: Double, val signed: Boolean = false, val nameCs: String? = null)
data class Profile(val schemaVersion: Int, val id: String, val name: String, val protocol: String,
 val status: String, val sources: List<Source>, val metrics: List<Metric>, val defaultMetricIds: List<String>? = null) {
 fun validate(): Profile {
  require(schemaVersion == 1 && id.matches(Regex("[a-z0-9_]{1,48}")))
  require(name.isNotBlank() && status == "experimental")
  require(protocol in setOf("6", "7"))
  require(sources.isNotEmpty() && sources.all { it.url.startsWith("https://") && it.revision.isNotBlank() && it.license in setOf("GPL-3.0-or-later", "CC-BY-SA-4.0") })
  require(metrics.isNotEmpty() && metrics.size <= 32 && metrics.map { it.id }.distinct().size == metrics.size)
  defaultMetricIds?.let { require(it.isNotEmpty() && it.distinct().size == it.size && it.all { id -> metrics.any { m -> m.id == id } }) }
  metrics.forEach {
   require(it.id.matches(Regex("[a-z0-9_]{1,48}")) && it.name.isNotBlank())
   require(it.request.matches(Regex("22[0-9A-F]{4}"))) // Only UDS ReadDataByIdentifier. No arbitrary ELM/CAN input.
   require(it.header.matches(Regex(if (protocol == "6") "[0-7][0-9A-F]{2}" else "1[0-9A-F]{7}")))
   require(it.responseHeader.matches(Regex(if (protocol == "6") "[0-7][0-9A-F]{2}" else "1[0-9A-F]{7}")))
   require(it.offset in 0..60 && it.bytes in 1..4 && it.offset + it.bytes <= 64)
   require(it.scale.isFinite() && it.add.isFinite() && it.min.isFinite() && it.max.isFinite() && it.min < it.max)
   require(it.demo.isFinite() && it.demo in it.min..it.max)
  }
  return this
 }
 companion object { fun parse(json: String): Profile { require(json.length <= 131072); return Gson().fromJson(json, Profile::class.java).validate() } }
}

object ReadOnlyPolicy {
 private val adapter = setOf("ATE0", "ATL0", "ATS0", "ATH0", "ATCAF1", "ATCFC1", "ATST64", "ATRV", "ATLP", "ATSP6", "ATSP7")
 fun allows(command: String, profile: Profile): Boolean = command in adapter || profile.metrics.any {
  command == it.request || command == "ATSH${if (profile.protocol == "7") it.header.drop(2) else it.header}" || (profile.protocol == "7" && command == "ATCP${it.header.take(2)}") || command == "ATCRA${it.responseHeader}"
 }
}
