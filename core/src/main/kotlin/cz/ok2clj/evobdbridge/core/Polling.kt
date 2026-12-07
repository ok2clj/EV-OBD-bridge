// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core

object Polling {
 val periods = listOf(5, 10, 30, 60, 300)
 fun period(saved: String): Int = saved.toIntOrNull()?.takeIf { it in periods } ?: 30
 fun metrics(profile: Profile, saved: String): List<Metric> {
  val ids = if(saved.isBlank()) profile.defaultMetricIds?.toSet() ?: setOf("soc", "pack_voltage", "soh") else saved.split(',').toSet()
  return profile.metrics.filter { it.id in ids }.ifEmpty { listOf(profile.metrics.first()) }
 }
 fun waitMs(periodSeconds: Int, elapsedMs: Long): Long {
  require(periodSeconds in periods)
  return (periodSeconds * 1000L - elapsedMs).coerceAtLeast(500L)
 }
 fun expiry(periodSeconds: Int) = maxOf(120, periodSeconds * 3)
}
