// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge

import cz.ok2clj.evobdbridge.core.Polling
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import java.text.DateFormat
import java.util.Date
import cz.ok2clj.evobdbridge.core.MqttEndpoint
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role

class MainActivity: ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  val settings = Settings(this)
  val language = settings.get("language")
  if(language.isNotBlank()) {
   val config = android.content.res.Configuration(resources.configuration)
   config.setLocale(java.util.Locale.forLanguageTag(language))
   @Suppress("DEPRECATION") resources.updateConfiguration(config, resources.displayMetrics)
  }
  super.onCreate(savedInstanceState)
  setContent { MaterialTheme(colorScheme = darkColorScheme(primary=Color(0xFF75E0BD),background=Color(0xFF101A20),surface=Color(0xFF1A2931))) { Surface { BridgeScreen(this) } } }
 }
}
@SuppressLint("MissingPermission")
@Composable
private fun BridgeScreen(activity: MainActivity) {
 val context = LocalContext.current
 val language = LocalConfiguration.current.locales[0].language
 val scope = rememberCoroutineScope()
 val settings = remember { Settings(context) }
 var profiles by remember { mutableStateOf(Profiles.load(context)) }
 var selected by remember { mutableStateOf(profiles.firstOrNull { it.id == settings.get("profile") } ?: profiles.first { it.id == "zoe_ze50" }) }
 val state by BridgeRuntime.state.collectAsStateWithLifecycle()
 var demo by remember { mutableStateOf(if (state.running) state.demo else true) }
 var awake by remember { mutableStateOf(false) }
 var transport by remember { mutableStateOf(settings.get("transport","BLE")) }
 var address by remember { mutableStateOf(settings.get("address")) }
 var mqttTls by remember { mutableStateOf(settings.get("mqtt_tls", "true") != "false") }
 var broker by remember { mutableStateOf(settings.get("broker")) }
 var username by remember { mutableStateOf(settings.get("username")) }
 var password by remember { mutableStateOf("") }
 var passwordEdited by remember { mutableStateOf(false) }
 var message by remember { mutableIntStateOf(0) }
 var scanning by remember { mutableStateOf(false) }
 val devices = remember { mutableStateMapOf<String,String>() }
 var expanded by remember { mutableStateOf(false) }
 var showReadSettings by remember { mutableStateOf(false) }
 var chosen by remember(selected.id) { mutableStateOf(Polling.metrics(selected,settings.get("metrics_${selected.id}")).map { it.id }.toSet()) }
 var period by remember(selected.id) { mutableIntStateOf(Polling.period(settings.get("period_${selected.id}"))) }
 fun metricName(metric: cz.ok2clj.evobdbridge.core.Metric): String = if(language == "cs") metric.nameCs ?: metric.name else metric.name
 val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
  if(result.values.any { !it }) message = R.string.permission
 }
 fun bluetoothReady(): Boolean {
  val required = if(Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
  if(required.any { ContextCompat.checkSelfPermission(context,it) != PackageManager.PERMISSION_GRANTED }) { permissions.launch(required); message=R.string.permission; return false }
  if(context.getSystemService(BluetoothManager::class.java).adapter?.isEnabled != true) { message=R.string.permission; return false }
  return true
 }
 val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  if(uri != null) scope.launch {
   val ok = withContext(Dispatchers.IO) { runCatching {
    val text = context.contentResolver.openInputStream(uri)!!.use { stream ->
     val buffer = java.io.ByteArrayOutputStream(); val chunk = ByteArray(4096); var n = stream.read(chunk); while(n != -1) { buffer.write(chunk,0,n); require(buffer.size() <= 131072); n=stream.read(chunk) }; val bytes=buffer.toByteArray(); require(bytes.size <= 131072); bytes.toString(Charsets.UTF_8)
    }
    Profiles.import(context,text)
   }.isSuccess }
   if(ok) { profiles=Profiles.load(context); message=R.string.imported } else message=R.string.invalid
  }
 }
 val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
  if(uri != null) scope.launch {
   val ok=withContext(Dispatchers.IO) { runCatching {
    Store(context).use { store -> context.contentResolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(store.export()) } }
   }.isSuccess }
   message=if(ok) R.string.exported else R.string.invalid
  }
 }
 fun status(code: String): Int = when(code) {
  "idle" -> R.string.idle; "connecting" -> R.string.connecting; "reading" -> R.string.reading; "demo" -> R.string.demo
  "stopped" -> R.string.stopped; "low_voltage" -> R.string.low_voltage; "unknown_voltage" -> R.string.unknown_voltage
  "no_response" -> R.string.no_response; "session_limit" -> R.string.session_limit; "online" -> R.string.online
  "offline" -> R.string.offline; "disabled" -> R.string.disabled; else -> R.string.error
 }
 Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
  Text("EV OBD Bridge", style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold)
  Text(stringResource(R.string.subtitle),color=MaterialTheme.colorScheme.primary)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   TextButton(onClick={ settings.set("language","cs"); activity.recreate() }) { Text("Čeština") }
   TextButton(onClick={ settings.set("language","en"); activity.recreate() }) { Text("English") }
   Text("0.3.0 α",Modifier.padding(top=12.dp),style=MaterialTheme.typography.labelMedium)
  }
  Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
   Text(stringResource(status(state.status)),style=MaterialTheme.typography.titleLarge)
   Text("${stringResource(R.string.mqtt_status)}: ${stringResource(status(state.mqtt))}")
   if(state.values.isEmpty()) Text(stringResource(R.string.none))
   selected.metrics.forEach { metric ->
    state.values[metric.id]?.let { value ->
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
      Text(metricName(metric),Modifier.weight(1f))
      Text((if(metric.unit.isBlank() || metric.unit == "rpm" || metric.id == "odometer") "%.0f %s" else if(metric.id.startsWith("cell_voltage")) "%.3f %s" else "%.1f %s").format(value,metric.unit),color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
     }
    }
   }
   if(state.updated>0) Text("${stringResource(R.string.updated)}: ${DateFormat.getTimeInstance().format(Date(state.updated))}",style=MaterialTheme.typography.labelSmall)
  } }
  Text(stringResource(R.string.profile),style=MaterialTheme.typography.titleMedium)
  Box {
   OutlinedButton(onClick={expanded=true},enabled=!state.running) { Text(selected.name) }
   DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) { profiles.forEach { profile ->
    DropdownMenuItem(text={Text(profile.name)},onClick={selected=profile;settings.set("profile",profile.id);expanded=false;BridgeRuntime.state.value=BridgeState()})
   } }
  }
  Text(stringResource(R.string.experimental),style=MaterialTheme.typography.labelSmall)
  if(selected.id == "skoda_enyaq_gen1") Text(stringResource(R.string.enyaq_warning),color=MaterialTheme.colorScheme.primary)
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
   FilterChip(selected=demo,onClick={demo=true},enabled=!state.running,label={Text(stringResource(R.string.demo_short))})
   FilterChip(selected=!demo,onClick={demo=false},enabled=!state.running,label={Text(stringResource(R.string.live_short))})
  }
  OutlinedButton(enabled=!state.running,onClick={showReadSettings=true}) { Text(stringResource(R.string.read_settings)) }
  Text("${chosen.size}/${selected.metrics.size} · ${period} s",style=MaterialTheme.typography.labelSmall)
  if(showReadSettings) AlertDialog(onDismissRequest={showReadSettings=false},title={Text(stringResource(R.string.read_settings))},text={
   Column(Modifier.verticalScroll(rememberScrollState())) {
    Text(stringResource(R.string.choose_values))
    selected.metrics.forEach { metric -> Row {
     Checkbox(checked=metric.id in chosen,onCheckedChange={ checked ->
      if(checked || chosen.size>1) {
       chosen=if(checked) chosen+metric.id else chosen-metric.id
       settings.set("metrics_${selected.id}",chosen.sorted().joinToString(","))
      }
     })
     Text(metricName(metric),Modifier.padding(top=10.dp))
    } }
    Text(stringResource(R.string.period))
    Polling.periods.forEach { seconds -> Row {
     RadioButton(selected=period==seconds,onClick={period=seconds;settings.set("period_${selected.id}",seconds.toString())})
     Text("$seconds s",Modifier.padding(top=10.dp))
    } }
    Text(stringResource(R.string.period_hint),style=MaterialTheme.typography.bodySmall)
   }
  },confirmButton={TextButton(onClick={showReadSettings=false}) { Text(stringResource(R.string.done)) }})
  if(!demo) {
   Text(stringResource(R.string.transport),style=MaterialTheme.typography.titleMedium)
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("BLE","SPP").forEach { mode -> FilterChip(selected=transport==mode,onClick={transport=mode;devices.clear()},enabled=!state.running,label={Text(mode)}) } }
   Text(stringResource(R.string.scan_hint),style=MaterialTheme.typography.bodySmall)
   OutlinedTextField(value=address,onValueChange={address=it.uppercase()},label={Text(stringResource(R.string.address))},enabled=!state.running,modifier=Modifier.fillMaxWidth(),singleLine=true)
   OutlinedButton(enabled=!state.running && !scanning,onClick={
    if(bluetoothReady()) {
     val adapter=context.getSystemService(BluetoothManager::class.java).adapter
     devices.clear()
     if(transport=="SPP") adapter.bondedDevices.forEach { devices[it.address]=it.name ?: "SPP" }
     else scope.launch {
      scanning=true
      val scanner=adapter.bluetoothLeScanner
      val callback=object: ScanCallback() {
       override fun onScanResult(type: Int,result: ScanResult) { devices[result.device.address]=result.scanRecord?.deviceName ?: result.device.name ?: "BLE" }
       override fun onScanFailed(code: Int) { message=R.string.scan_failed }
      }
      try { scanner.startScan(callback); delay(10_000) } catch(e: Exception) { message=R.string.scan_failed }
      finally { runCatching { scanner.stopScan(callback) }; scanning=false }
     }
    }
   }) { Text(stringResource(if(scanning) R.string.scanning else if(transport=="BLE") R.string.scan else R.string.paired)) }
   devices.forEach { (mac,name) -> TextButton(enabled=!state.running,onClick={address=mac}) { Text("$name · $mac") } }
   Text(stringResource(R.string.sleep_warning),color=MaterialTheme.colorScheme.primary)
   Row { Checkbox(checked=awake,onCheckedChange={awake=it},enabled=!state.running); Text(stringResource(R.string.awake),Modifier.padding(top=8.dp)) }
  }
  Button(modifier=Modifier.fillMaxWidth(),enabled=state.running || demo || (awake && android.bluetooth.BluetoothAdapter.checkBluetoothAddress(address)),onClick={
   if(state.running) context.startService(Intent(context,BridgeService::class.java).setAction("STOP"))
   else if(demo || bluetoothReady()) {
    if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permissions.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
    settings.set("address",address);settings.set("transport",transport)
    val intent=Intent(context,BridgeService::class.java).putExtra("demo",demo).putExtra("profile",selected.id).putExtra("transport",transport).putExtra("address",address).putExtra("awakeConfirmed",awake)
    runCatching { ContextCompat.startForegroundService(context,intent) }.onFailure { message=R.string.permission }
   }
  }) { Text(stringResource(if(state.running) R.string.stop else R.string.start)) }
  HorizontalDivider()
  Text(stringResource(R.string.settings),style=MaterialTheme.typography.titleLarge)
  Text(stringResource(R.string.mqtt_hint),style=MaterialTheme.typography.bodySmall)
  Row(Modifier.fillMaxWidth().toggleable(value=mqttTls,enabled=!state.running,role=Role.Switch,onValueChange={ enabled ->
   mqttTls=enabled;broker=MqttEndpoint.switchTransport(broker,enabled)
  })) {
   Text(stringResource(R.string.mqtt_tls),Modifier.weight(1f).padding(top=12.dp))
   Switch(checked=mqttTls,onCheckedChange=null,enabled=!state.running)
  }
  if(!mqttTls) Text(stringResource(R.string.mqtt_plain_warning),color=MaterialTheme.colorScheme.primary)
  OutlinedTextField(value=broker,onValueChange={broker=it},label={Text(stringResource(if(mqttTls) R.string.broker else R.string.broker_plain))},singleLine=true,enabled=!state.running,modifier=Modifier.fillMaxWidth())
  OutlinedTextField(value=username,onValueChange={username=it},label={Text(stringResource(R.string.username))},singleLine=true,enabled=!state.running,modifier=Modifier.fillMaxWidth())
  OutlinedTextField(value=password,onValueChange={password=it;passwordEdited=true},label={Text(stringResource(R.string.password))},visualTransformation=PasswordVisualTransformation(),singleLine=true,enabled=!state.running,modifier=Modifier.fillMaxWidth())
  OutlinedButton(enabled=!state.running,onClick={
   runCatching {
    if(broker.isNotBlank()) MqttEndpoint.validate(broker,mqttTls)
    settings.set("broker",broker.trim());settings.set("username",username);settings.set("mqtt_tls",mqttTls.toString())
    if(passwordEdited) settings.password(password)
    password="";passwordEdited=false
   }.onSuccess { message=R.string.saved }.onFailure { message=R.string.invalid }
  }) { Text(stringResource(R.string.save)) }
  if(message!=0) Text(stringResource(message),color=MaterialTheme.colorScheme.primary)
  Text(stringResource(R.string.history),style=MaterialTheme.typography.titleMedium)
  OutlinedButton(onClick={export.launch("EV-OBD-Bridge.csv")}) { Text(stringResource(R.string.export)) }
  OutlinedButton(enabled=!state.running,onClick={importLauncher.launch(arrayOf("application/json","text/plain","application/octet-stream"))}) { Text(stringResource(R.string.import_profile)) }
  Text(stringResource(R.string.import_hint),style=MaterialTheme.typography.bodySmall)
  Text(stringResource(R.string.licenses),style=MaterialTheme.typography.labelSmall)
 }
}
