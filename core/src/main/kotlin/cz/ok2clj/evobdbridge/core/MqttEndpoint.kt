// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core
import java.net.URI

object MqttEndpoint {
 fun validate(value: String, tls: Boolean): URI {
  val uri = URI(value.trim())
  require(uri.scheme == (if(tls) "ssl" else "tcp"))
  require(!uri.host.isNullOrBlank() && uri.userInfo == null && uri.port in 1..65535)
  require(uri.path.isNullOrEmpty() && uri.query == null && uri.fragment == null)
  return uri
 }
 fun switchTransport(value: String, tls: Boolean): String {
  if(value.isBlank()) return value
  return runCatching {
   val old = URI(value.trim())
   require(old.scheme in setOf("ssl", "tcp") && !old.host.isNullOrBlank() && old.userInfo == null && old.path.isNullOrEmpty() && old.query == null && old.fragment == null)
   val port = if(old.port == -1 || old.port == (if(tls) 1883 else 8883)) { if(tls) 8883 else 1883 } else old.port
   URI(if(tls) "ssl" else "tcp",null,old.host,port,null,null,null).toString()
  }.getOrDefault(value)
 }
}
