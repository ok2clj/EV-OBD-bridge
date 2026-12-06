// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core

/** Adapter configured CAF1/H0/S0: only complete single-frame UDS replies are supported.
 * Reject ISO-TP multiline dumps rather than guessing byte offsets. */
object Elm {
 fun decode(raw: String, metric: Metric): Double? {
  val lines = raw.uppercase().replace(">", "").split(Regex("[\r\n]+"))
   .map { it.replace(" ", "").trim() }.filter { it.isNotEmpty() && it != metric.request }
  val prefix = "62" + metric.request.drop(2)
  if (lines.size != 1 || !lines.single().startsWith(prefix)) return null
  val hex = lines.single()
  if (!hex.matches(Regex("[0-9A-F]+")) || hex.length % 2 != 0) return null
  val payload = hex.drop(prefix.length)
  val begin = metric.offset * 2
  if (payload.length < begin + metric.bytes * 2) return null
  val rawValue = payload.substring(begin, begin + metric.bytes * 2).toLong(16)
  val integer = if (metric.signed && rawValue and (1L shl (metric.bytes * 8 - 1)) != 0L) rawValue - (1L shl (metric.bytes * 8)) else rawValue
  val value = integer * metric.scale + metric.add
  return value.takeIf { it.isFinite() && it in metric.min..metric.max }
 }
 fun voltage(raw: String): Double? {
  val lines = raw.uppercase().replace(">", "").split(Regex("[\\r\\n]+"))
   .map { it.replace(" ", "").trim() }.filter { it.isNotEmpty() && it != "ATRV" }
  if(lines.size != 1 || !lines.single().matches(Regex("[0-9]{1,2}\\.[0-9]{1,3}V"))) return null
  return lines.single().dropLast(1).toDoubleOrNull()?.takeIf { it in 6.0..18.0 }
 }
}

enum class StopReason { LOW_VOLTAGE, UNKNOWN_VOLTAGE, NO_RESPONSE, SESSION_LIMIT }
class SessionGuard(private val startedMs: Long, private val maxMs: Long = 15 * 60_000L) {
 private var misses = 0
 fun beforePoll(nowMs: Long, voltage: Double?): StopReason? = when {
  nowMs - startedMs >= maxMs -> StopReason.SESSION_LIMIT
  voltage == null -> StopReason.UNKNOWN_VOLTAGE
  voltage < 12.2 -> StopReason.LOW_VOLTAGE
  else -> null
 }
 fun response(valid: Boolean): StopReason? { misses = if (valid) 0 else misses + 1; return if (misses >= 3) StopReason.NO_RESPONSE else null }
}
