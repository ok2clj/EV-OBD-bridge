// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.net.ServerSocket
import java.net.InetAddress
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** A local MQTT 3.1.1 fixture: checks actual CONNECT and QoS-1 publishing over TCP. */
class PlainMqttTest {
 @Test fun explicitPlaintextConnectsAndPublishesWithoutTls() {
  val context=InstrumentationRegistry.getInstrumentation().targetContext
  val settings=Settings(context)
  val saved=listOf("broker","mqtt_tls","username").associateWith{settings.get(it)}
  val savedPassword=settings.password()
  val server=ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))
  val connected=AtomicBoolean(false);val failure=AtomicReference<Throwable?>()
  val received=Collections.synchronizedList(mutableListOf<String>())
  val worker=Thread {
   try {
    server.accept().use { socket ->
     socket.soTimeout=10_000
     val input=socket.getInputStream();val output=socket.getOutputStream()
     while(true) {
      val header=input.read();if(header<0) break
      var length=0;var multiplier=1;var digit:Int
      do { digit=input.read();check(digit>=0);length+=(digit and 127)*multiplier;multiplier*=128;check(multiplier<=268435456) } while(digit and 128 != 0)
      check(length<=131072)
      val body=ByteArray(length);var read=0
      while(read<length) { val n=input.read(body,read,length-read);check(n>0);read+=n }
      when(header ushr 4) {
       1 -> {
        val text=body.toString(Charsets.UTF_8)
        check(text.contains("fixture-user") && text.contains("fixture-password"))
        connected.set(true);output.write(byteArrayOf(0x20,2,0,0));output.flush()
       }
       3 -> {
        val topicLength=((body[0].toInt() and 255) shl 8) or (body[1].toInt() and 255)
        val pos=2+topicLength
        check((header shr 1) and 3 == 1)
        received.add(body.copyOfRange(pos+2,body.size).toString(Charsets.UTF_8))
        output.write(byteArrayOf(0x40,2,body[pos],body[pos+1]));output.flush()
       }
       12 -> {output.write(byteArrayOf(0xD0.toByte(),0));output.flush()}
       14 -> break
       else -> error("Unexpected MQTT packet")
      }
     }
    }
   } catch(t:Throwable) { failure.set(t) }
  }.apply { isDaemon=true;start() }
  var bridge:MqttBridge?=null
  try {
   settings.set("broker","tcp://127.0.0.1:${server.localPort}");settings.set("mqtt_tls","false")
   settings.set("username","fixture-user");settings.password("fixture-password")
   val full=Profiles.load(context).first{it.id=="zoe_ze50"}
   val profile=full.copy(metrics=listOf(full.metrics.first()))
   bridge=MqttBridge(settings,profile,true);bridge.connect();bridge.state(mapOf("soc" to 67.5));bridge.close();bridge=null
   worker.join(12_000)
   assertFalse("MQTT fixture should finish",worker.isAlive)
   failure.get()?.let { throw AssertionError("MQTT fixture failed",it) }
   assertTrue(connected.get());assertTrue(received.any{it.contains("\"soc\":67.5")})
  } finally {
   bridge?.close();server.close();worker.join(1000)
   saved.forEach{(key,value)->settings.set(key,value)};settings.password(savedPassword)
  }
 }
}
