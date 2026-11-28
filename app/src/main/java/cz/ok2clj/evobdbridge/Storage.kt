// SPDX-License-Identifier: GPL-3.0-or-later
package cz.ok2clj.evobdbridge
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import cz.ok2clj.evobdbridge.core.Profile
import java.util.UUID

class Store(context: Context): SQLiteOpenHelper(context, "telemetry.db", null, 1) {
 override fun onCreate(db: SQLiteDatabase) {
  db.execSQL("CREATE TABLE sample(time INTEGER, profile TEXT, demo INTEGER, metric TEXT, value REAL)")
  db.execSQL("CREATE TABLE log(time INTEGER, message TEXT)")
 }
 override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit
 fun sample(profile: String, demo: Boolean, values: Map<String, Double>) {
  val db = writableDatabase
  db.beginTransaction()
  try {
   values.forEach { (id, value) -> db.execSQL("INSERT INTO sample VALUES(?,?,?,?,?)", arrayOf<Any>(System.currentTimeMillis(), profile, if(demo) 1 else 0, id, value)) }
   db.execSQL("DELETE FROM sample WHERE rowid NOT IN (SELECT rowid FROM sample ORDER BY rowid DESC LIMIT 50000)")
   db.setTransactionSuccessful()
  } finally { db.endTransaction() }
 }
 fun log(message: String) {
  writableDatabase.execSQL("INSERT INTO log VALUES(?,?)", arrayOf<Any>(System.currentTimeMillis(), message.take(300)))
  writableDatabase.execSQL("DELETE FROM log WHERE rowid NOT IN (SELECT rowid FROM log ORDER BY rowid DESC LIMIT 1000)")
 }
 fun export(): String = buildString {
  append("time,profile,demo,metric,value\n")
  readableDatabase.rawQuery("SELECT * FROM sample ORDER BY time", null).use { c ->
   while(c.moveToNext()) append((0..4).joinToString(",") { c.getString(it) } + "\n")
  }
  append("\nLOG\ntime,message\n")
  readableDatabase.rawQuery("SELECT * FROM log ORDER BY time", null).use { c ->
   while(c.moveToNext()) append("${c.getLong(0)},\"${c.getString(1).replace("\"", "\"\"")}\"\n")
  }
 }
}
class Settings(context: Context) {
 private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
 val installation: String get() = prefs.getString("installation", null) ?: UUID.randomUUID().toString().replace("-", "").also { prefs.edit().putString("installation", it).commit() }
 fun get(key: String, default: String = "") = prefs.getString(key, default) ?: default
 fun set(key: String, value: String) { prefs.edit().putString(key, value).apply() }
 private fun secretKey(): SecretKey {
  val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
  (store.getKey("mqtt", null) as? SecretKey)?.let { return it }
  return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
   init(KeyGenParameterSpec.Builder("mqtt", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
  }.generateKey()
 }
 fun password(value: String) {
  val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
  set("secret", Base64.encodeToString(c.iv + c.doFinal(value.toByteArray()), Base64.NO_WRAP))
 }
 fun password(): String {
  val value = get("secret"); if(value.isBlank()) return ""
  val bytes = Base64.decode(value, Base64.NO_WRAP)
  val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes.copyOfRange(0,12))) }
  return c.doFinal(bytes.copyOfRange(12, bytes.size)).toString(Charsets.UTF_8)
 }
}
object Profiles {
 fun load(context: Context): List<Profile> {
  val bundled = context.assets.list("profiles")!!.sorted().map { name -> context.assets.open("profiles/$name").bufferedReader().use { Profile.parse(it.readText()) } }
  val custom = java.io.File(context.filesDir, "profiles").listFiles()?.filter { it.extension == "json" }?.mapNotNull { runCatching { Profile.parse(it.readText()) }.getOrNull() }.orEmpty()
  return (bundled + custom).associateBy { it.id }.values.toList()
 }
 fun import(context: Context, json: String) {
  val profile = Profile.parse(json)
  val dir = java.io.File(context.filesDir, "profiles").apply { mkdirs() }
  java.io.File(dir, profile.id + ".json").writeText(json)
 }
}
