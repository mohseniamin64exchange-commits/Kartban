package com.example.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase as PlatformDatabase
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import net.zetetic.database.sqlcipher.SQLiteDatabase

internal object DatabaseProtection {
    const val LEGACY_NAME = "kartyar_database"
    const val DATABASE_NAME = "kartyar_encrypted.db"
    private const val KEY_ALIAS = "kartyar.database.wrap.v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun prepare(context: Context): ByteArray {
        System.loadLibrary("sqlcipher")
        val target = context.getDatabasePath(DATABASE_NAME)
        val legacy = context.getDatabasePath(LEGACY_NAME)
        val password = databasePassword(context, target.exists())
        if (!target.exists() && legacy.exists()) {
            val stage = context.getDatabasePath("$DATABASE_NAME.migrating")
            check(PlatformDatabase.deleteDatabase(stage) || !stage.exists())
            SQLiteDatabase.openDatabase(
                legacy.absolutePath,
                "",
                null,
                SQLiteDatabase.OPEN_READWRITE,
                null
            ).use { db ->
                val version = db.version
                check(version in 2..5)
                db.execSQL(
                    "ATTACH DATABASE ? AS encrypted KEY ?",
                    arrayOf<Any>(stage.absolutePath, password.toString(Charsets.UTF_8))
                )
                try {
                    db.rawQuery("SELECT sqlcipher_export('encrypted')", null).use {
                        check(it.moveToFirst())
                    }
                    for (table in listOf("persons", "bank_cards")) {
                        val sameCount = db.rawQuery(
                            "SELECT (SELECT count(*) FROM main.$table) = (SELECT count(*) FROM encrypted.$table)",
                            null
                        ).use { it.moveToFirst() && it.getInt(0) == 1 }
                        check(sameCount) { "Encrypted database does not match the source" }
                    }
                    db.execSQL("PRAGMA encrypted.user_version = $version")
                } finally {
                    db.execSQL("DETACH DATABASE encrypted")
                }
            }
            check(stage.renameTo(target)) { "Could not install encrypted database" }
        }
        return password
    }

    private fun databasePassword(context: Context, databaseExists: Boolean): ByteArray {
        val prefs = context.getSharedPreferences("kartyar_key", Context.MODE_PRIVATE)
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val stored = prefs.getString("wrapped", null)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        if (stored != null) {
            val key = store.getKey(KEY_ALIAS, null) as SecretKey
            val blob = Base64.decode(stored, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob.copyOfRange(0, 12)))
            return cipher.doFinal(blob, 12, blob.size - 12)
        }

        check(!databaseExists) { "Encrypted database key is unavailable" }
        val key = (store.getKey(KEY_ALIAS, null) as? SecretKey) ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply {
                init(
                    KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    ).setKeySize(256)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build()
                )
            }.generateKey()

        val entropy = ByteArray(32).also(SecureRandom()::nextBytes)
        val password = try { Base64.encode(entropy, Base64.NO_WRAP) } finally { entropy.fill(0) }
        cipher.init(Cipher.ENCRYPT_MODE, key)
        check(cipher.iv.size == 12)
        val wrapped = Base64.encodeToString(cipher.iv + cipher.doFinal(password), Base64.NO_WRAP)
        check(prefs.edit().putString("wrapped", wrapped).commit()) { "Could not save database key" }
        return password
    }
}

