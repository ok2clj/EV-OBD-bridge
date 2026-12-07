// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge.core
import org.junit.Assert.*
import org.junit.Test
class MqttEndpointTest {
 @Test fun tlsAndPlaintextAreExplicit() {
  assertEquals("ssl",MqttEndpoint.validate("ssl://mqtt.example:8883",true).scheme)
  assertEquals("tcp",MqttEndpoint.validate("tcp://192.168.1.10:1883",false).scheme)
  assertThrows(IllegalArgumentException::class.java){MqttEndpoint.validate("tcp://mqtt.example:1883",true)}
  assertThrows(IllegalArgumentException::class.java){MqttEndpoint.validate("ssl://mqtt.example:8883",false)}
 }
 @Test fun switchChangesOnlyDefaultPortAndProtocol() {
  assertEquals("tcp://mqtt.example:1883",MqttEndpoint.switchTransport("ssl://mqtt.example:8883",false))
  assertEquals("ssl://mqtt.example:8883",MqttEndpoint.switchTransport("tcp://mqtt.example:1883",true))
  assertEquals("tcp://mqtt.example:1884",MqttEndpoint.switchTransport("ssl://mqtt.example:1884",false))
  assertEquals("",MqttEndpoint.switchTransport("",false))
 }
 @Test fun credentialsPathsAndInvalidProtocolsAreRejected() {
  listOf("http://mqtt.example:1883","tcp://user:password@mqtt.example:1883","tcp://mqtt.example:1883/path","tcp://mqtt.example:1883?x=1","tcp://mqtt.example:1883#x","tcp://mqtt.example:0","tcp://mqtt.example:70000").forEach {
   assertThrows(IllegalArgumentException::class.java){MqttEndpoint.validate(it,false)}
  }
 }
}
