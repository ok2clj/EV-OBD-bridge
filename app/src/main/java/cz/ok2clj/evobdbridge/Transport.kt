// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface ObdTransport {
 suspend fun connect()
 suspend fun send(bytes: ByteArray)
 suspend fun receive(): ByteArray
 fun close()
}

@SuppressLint("MissingPermission")
class SppTransport(private val device: BluetoothDevice): ObdTransport {
 private val socket = device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"))
 private val input = Channel<ByteArray>(64)
 override suspend fun connect() = suspendCancellableCoroutine<Unit> { cont ->
  cont.invokeOnCancellation { close() }
  Thread {
   try {
    socket.connect()
    if (cont.isActive) cont.resume(Unit)
    val buffer = ByteArray(1024)
    while (true) {
     val n = socket.inputStream.read(buffer)
     if (n < 0) break
     if (input.trySend(buffer.copyOf(n)).isFailure) error("Receive buffer overflow")
    }
    input.close()
   } catch (e: Exception) { if (cont.isActive) cont.resumeWithException(e); input.close(e) }
  }.start()
 }
 override suspend fun send(bytes: ByteArray) = withContext(Dispatchers.IO) { socket.outputStream.write(bytes); socket.outputStream.flush() }
 override suspend fun receive() = input.receive()
 override fun close() { runCatching { socket.close() }; input.close() }
}

data class Uart(val service: UUID, val rx: UUID, val tx: UUID) {
 companion object {
  private fun short(s: String) = UUID.fromString("0000${s}-0000-1000-8000-00805f9b34fb")
  val known = listOf(
   Uart(UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2"), UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"), UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f")),
   Uart(short("fff0"), short("fff1"), short("fff2")),
   Uart(short("ffe0"), short("ffe1"), short("ffe1")),
   Uart(UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e"), UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e"), UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e"))
  )
 }
}

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
class BleTransport(private val context: Context, private val device: BluetoothDevice): ObdTransport {
 private var gatt: BluetoothGatt? = null
 private val ready = CompletableDeferred<Unit>()
 private val subscribed = CompletableDeferred<Unit>()
 private val acks = Channel<Int>(8)
 private val input = Channel<ByteArray>(64)
 private var tx: BluetoothGattCharacteristic? = null
 private val callback = object: BluetoothGattCallback() {
  override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) {
   if (status == BluetoothGatt.GATT_SUCCESS && state == BluetoothProfile.STATE_CONNECTED) {
    if (!g.discoverServices()) ready.completeExceptionally(IllegalStateException("GATT discovery failed"))
   } else if (state == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
    val e = IllegalStateException("GATT disconnected ($status)")
    ready.completeExceptionally(e); subscribed.completeExceptionally(e); input.close(e); acks.close(e)
   }
  }
  override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
   try {
    check(status == BluetoothGatt.GATT_SUCCESS)
    val uart = Uart.known.firstOrNull { u ->
     val service = g.getService(u.service)
     service?.getCharacteristic(u.rx) != null && service.getCharacteristic(u.tx) != null
    } ?: error("Unsupported BLE UART; record GATT UUIDs for adapter profile")
    val service = g.getService(uart.service)
    val rx = service.getCharacteristic(uart.rx)
    tx = service.getCharacteristic(uart.tx)
    check(rx.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0)
    check(tx!!.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)
    check(g.setCharacteristicNotification(rx, true))
    val cccd = rx.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")) ?: error("CCCD absent")
    cccd.value = if (rx.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
    check(g.writeDescriptor(cccd))
    ready.complete(Unit)
   } catch (e: Exception) { ready.completeExceptionally(e) }
  }
  override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
   if (status == BluetoothGatt.GATT_SUCCESS) subscribed.complete(Unit) else subscribed.completeExceptionally(IllegalStateException("CCCD $status"))
  }
  override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
   if (input.trySend(c.value.copyOf()).isFailure) { input.close(IllegalStateException("BLE buffer overflow")); g.disconnect() }
  }
  override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) { acks.trySend(status) }
 }
 override suspend fun connect() {
  gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
  withTimeout(15_000) { ready.await(); subscribed.await() }
 }
 override suspend fun send(bytes: ByteArray) {
  val g = checkNotNull(gatt); val c = checkNotNull(tx)
  for (chunk in bytes.toList().chunked(20)) {
   val response = c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0
   c.writeType = if (response) BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
   c.value = chunk.toByteArray()
   check(g.writeCharacteristic(c)) { "GATT write rejected" }
   // Android reports completion for both write types; await to serialize GATT operations.
   check(withTimeout(5_000) { acks.receive() } == BluetoothGatt.GATT_SUCCESS)
  }
 }
 override suspend fun receive() = input.receive()
 override fun close() { gatt?.disconnect(); gatt?.close(); gatt = null; input.close(); acks.close() }
}
