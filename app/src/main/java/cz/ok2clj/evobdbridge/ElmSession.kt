// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge
import cz.ok2clj.evobdbridge.core.*
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ElmSession(private val transport: ObdTransport, private val profile: Profile) {
 private val mutex = Mutex()
 suspend fun command(command: String): String = mutex.withLock {
  require(ReadOnlyPolicy.allows(command, profile)) { "Command rejected by read-only policy" }
  withTimeout(4_000) {
   transport.send((command + "\r").toByteArray(Charsets.US_ASCII))
   val reply = StringBuilder()
   while (!reply.contains('>')) {
    reply.append(transport.receive().toString(Charsets.US_ASCII))
    check(reply.length <= 8192) { "Oversized ELM response" }
   }
   reply.toString()
  }
 }
 suspend fun initialize() {
  listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATCAF1", "ATCFC1", "ATST64", "ATSP${profile.protocol}").forEach { ok(it) }
 }
 suspend fun read(metric: Metric): Double? = Elm.decode(readReply(metric),metric)
 suspend fun readReply(metric: Metric): String {
  if (profile.protocol == "7") ok("ATCP${metric.header.take(2)}")
  ok("ATSH" + if (profile.protocol == "7") metric.header.drop(2) else metric.header)
  ok("ATCRA${metric.responseHeader}")
  return command(metric.request)
 }
 private suspend fun ok(c: String) { check(command(c).contains("OK", ignoreCase = true)) { "Adapter rejected $c" } }
}
