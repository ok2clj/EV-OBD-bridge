// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge

import android.annotation.SuppressLint
import android.app.*
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*
import androidx.core.app.NotificationCompat
import cz.ok2clj.evobdbridge.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

 data class BridgeState(val running: Boolean = false, val demo: Boolean = true, val status: String = "idle",
  val values: Map<String, Double> = emptyMap(), val updated: Long = 0, val mqtt: String = "disabled")
object BridgeRuntime { val state = MutableStateFlow(BridgeState()) }

@SuppressLint("MissingPermission")
class BridgeService: Service() {
 private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
 private var task: Job? = null
 private var transport: ObdTransport? = null
 private var wake: PowerManager.WakeLock? = null
 override fun onBind(intent: Intent?) = null
 override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
  if(intent?.action == "STOP") { task?.cancel(); transport?.close(); stopSelf(); return START_NOT_STICKY }
  if(task?.isActive == true || intent == null) return START_NOT_STICKY
  val demo = intent.getBooleanExtra("demo", true)
  val fullProfile = runCatching { Profiles.load(this).first { it.id == intent.getStringExtra("profile") } }.getOrNull()
  if(fullProfile == null) { stopSelf(); return START_NOT_STICKY }
  val settings = Settings(this)
  val profile = fullProfile.copy(metrics=Polling.metrics(fullProfile,settings.get("metrics_${fullProfile.id}")))
  val period = Polling.period(settings.get("period_${fullProfile.id}"))
  getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("bridge", getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW))
  val stop = PendingIntent.getService(this, 2, Intent(this, BridgeService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
  val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
  val notification = NotificationCompat.Builder(this,"bridge").setSmallIcon(android.R.drawable.stat_notify_sync)
   .setContentTitle(getString(if(demo) R.string.demo else R.string.app_name)).setContentText(profile.name)
   .setContentIntent(open).setOngoing(true).addAction(0,getString(R.string.stop),stop).build()
  val type = if(demo) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
  if (Build.VERSION.SDK_INT >= 29) startForeground(1,notification,type) else startForeground(1,notification)
  wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"EVOBDBridge:session").apply { acquire(16*60_000L) }
  BridgeRuntime.state.value = BridgeState(true,demo,"connecting")
  task = scope.launch {
   try { withTimeout(15*60_000L) { runSession(profile,fullProfile,period,demo,intent) } }
   catch(e: TimeoutCancellationException) { BridgeRuntime.state.update { it.copy(status="session_limit") } }
   finally { stopSelf() }
  }
  return START_NOT_STICKY
 }
 private suspend fun runSession(profile: Profile, fullProfile: Profile, period: Int, demo: Boolean, intent: Intent) = coroutineScope {
  val store = Store(this@BridgeService)
  val settings = Settings(this@BridgeService)
  val publications = Channel<Map<String,Double>>(Channel.CONFLATED)
  val mqttJob = if(settings.get("broker").isNotBlank()) launch {
   var mqtt: MqttBridge? = null
   try {
    while(isActive) {
     try {
      BridgeRuntime.state.update { it.copy(mqtt="connecting") }
      mqtt = MqttBridge(settings,profile,demo,period,fullProfile).also { it.connect() }
      BridgeRuntime.state.update { it.copy(mqtt="online") }
      for(values in publications) mqtt!!.state(values)
     } catch(e: CancellationException) { throw e }
     catch(e: Exception) {
      store.log("MQTT unavailable: ${e.javaClass.simpleName}")
      BridgeRuntime.state.update { it.copy(mqtt="offline") }
     } finally { mqtt?.close(); mqtt=null }
     delay(30_000)
    }
   } finally { mqtt?.close() }
  } else null
  try {
   store.log("Session start: ${profile.id}; demo=$demo")
   val start = SystemClock.elapsedRealtime()
   val guard = SessionGuard(start)
   val session = if(demo) null else {
    check(intent.getBooleanExtra("awakeConfirmed",false)) { "Manual awake confirmation required" }
    val adapter = getSystemService(BluetoothManager::class.java).adapter ?: error("Bluetooth unavailable")
    check(adapter.isEnabled)
    val device = adapter.getRemoteDevice(intent.getStringExtra("address") ?: "")
    transport = if(intent.getStringExtra("transport") == "SPP") SppTransport(device) else BleTransport(this@BridgeService,device)
    withTimeout(20_000) { transport!!.connect() }
    ElmSession(transport!!,profile).also { it.initialize() }
   }
   BridgeRuntime.state.update { it.copy(status=if(demo) "demo" else "reading") }
   while(isActive) {
    val batchStart = SystemClock.elapsedRealtime()
    val voltage = if(demo) 13.2 else Elm.voltage(session!!.command("ATRV"))
    val stop = guard.beforePoll(SystemClock.elapsedRealtime(),voltage)
    if(stop != null) { BridgeRuntime.state.update { it.copy(status=stop.name.lowercase()) }; break }
    val values = linkedMapOf<String,Double>()
    val replies = mutableMapOf<String,String>()
    for(metric in profile.metrics) {
     val value = if(demo) metric.demo else {
      val key="${metric.header}/${metric.responseHeader}/${metric.request}"
      val raw = replies[key] ?: session!!.readReply(metric).also { replies[key]=it }
      Elm.decode(raw,metric)
     }
     val reason = guard.response(value != null)
     if(reason != null) { BridgeRuntime.state.update { it.copy(status="no_response") }; return@coroutineScope }
     if(value != null) values[metric.id] = value
     delay(if(demo) 10 else 500)
    }
    store.sample(profile.id,demo,values)
    BridgeRuntime.state.update { it.copy(values=values.toMap(),updated=System.currentTimeMillis()) }
    if(values.isNotEmpty()) publications.trySend(values.toMap())
    delay(Polling.waitMs(period,SystemClock.elapsedRealtime()-batchStart))
   }
  } catch(e: CancellationException) { BridgeRuntime.state.update { it.copy(status="stopped") }; throw e }
  catch(e: Exception) { store.log("Session stopped: ${e.javaClass.simpleName}"); BridgeRuntime.state.update { it.copy(status="error") } }
  finally {
   transport?.close(); transport=null
   withContext(NonCancellable) {
   publications.close(); mqttJob?.cancelAndJoin()
   store.log("Session end: ${BridgeRuntime.state.value.status}"); store.close()
   BridgeRuntime.state.update { it.copy(running=false,mqtt="offline") }
   if(wake?.isHeld == true) wake?.release()
   }
  }
 }
 override fun onDestroy() { task?.cancel(); transport?.close(); scope.cancel(); if(wake?.isHeld==true) wake?.release(); super.onDestroy() }
}
