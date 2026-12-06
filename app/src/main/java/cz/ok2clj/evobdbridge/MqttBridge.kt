// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge
import cz.ok2clj.evobdbridge.core.*
import com.google.gson.Gson
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.net.URI

class MqttBridge(settings: Settings, private val profile: Profile, private val demo: Boolean, private val period: Int = 30, private val fullProfile: Profile = profile) {
 private val node = Discovery.node(settings.installation, profile, demo)
 private val uri = settings.get("broker")
 private val username = settings.get("username")
 private val password = settings.password()
 private var client: MqttClient? = null
 fun connect() {
  val parsed = URI(uri)
  require(parsed.scheme == "ssl" && !parsed.host.isNullOrBlank() && parsed.userInfo == null && parsed.port in 1..65535 && parsed.path.isNullOrEmpty() && parsed.query == null && parsed.fragment == null) { "Use ssl://hostname:8883" }
  val c = MqttClient(uri, node, MemoryPersistence()).apply { timeToWait = 10_000 }; client = c
  val options = MqttConnectOptions().apply {
   isCleanSession = true; isAutomaticReconnect = false; connectionTimeout = 10; keepAliveInterval = 30
   isHttpsHostnameVerificationEnabled = true
   if(username.isNotBlank()) userName = username
   if(this@MqttBridge.password.isNotEmpty()) setPassword(this@MqttBridge.password.toCharArray())
   setWill("evobd/$node/availability", "offline".toByteArray(), 1, true)
  }
  c.connect(options)
  fullProfile.metrics.filter { old -> profile.metrics.none { it.id == old.id } }.forEach { publish("homeassistant/sensor/$node/${it.id}/config", "", true) }
  profile.metrics.forEach { metric -> publish("homeassistant/sensor/$node/${metric.id}/config", Discovery.config(node, profile, metric, demo, Polling.expiry(period)), true) }
  publish("evobd/$node/availability", "online", true)
 }
 fun state(values: Map<String, Double>) { publish("evobd/$node/state", Gson().toJson(values), false) }
 private fun publish(topic: String, value: String, retained: Boolean) { client?.publish(topic, value.toByteArray(), 1, retained) }
 fun close() {
  client?.let { c ->
   runCatching { if(c.isConnected) { publish("evobd/$node/availability", "offline", true); c.disconnect(1000) } }
   runCatching { c.close(true) }
  }
  client = null
 }
}
