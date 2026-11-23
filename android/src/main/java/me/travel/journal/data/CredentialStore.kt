package me.travel.journal.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.travel.journal.obj
import me.travel.journal.writeAtomic
import org.json.JSONException
import org.json.JSONObject

enum class Provider { DeepSeek, AMapWeb, AMapSdk }
enum class CredentialState { NotConfigured, Configured, RequiresConfiguration }
class CredentialUnavailable : IOException("凭据无法解密，请在服务配置中重新填写")

class CredentialStore(directory: File) {
    private val file = File(directory, "credentials.json")
    private val lock = Any()
    private val current = MutableStateFlow(readStates())
    val states = current.asStateFlow()
    private val revisionState = MutableStateFlow(Provider.entries.associateWith { 0 })
    /** Process-local successful changes; exposes no credential material. */
    val revisions = revisionState.asStateFlow()

    fun writeCredential(provider: Provider, secret: String): MutationResult = synchronized(lock) {
        if (secret.isBlank()) return@synchronized MutationResult(MutationStatus.invalid_input, "请填写凭据")
        try {
            val vault = readVault()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            vault.put(provider.name, obj("iv" to encode(cipher.iv), "ciphertext" to encode(cipher.doFinal(secret.trim().toByteArray(Charsets.UTF_8)))))
            writeAtomic(file, vault.toString())
            current.value = readStates()
            revisionState.value = revisionState.value.let { it + (provider to (it.getValue(provider) + 1)) }
            MutationResult(MutationStatus.applied)
        } catch (_: GeneralSecurityException) {
            MutationResult(MutationStatus.save_failed, "无法使用系统安全存储，原凭据未替换")
        } catch (_: IOException) {
            MutationResult(MutationStatus.save_failed, "凭据保存失败，原凭据未替换")
        } catch (_: JSONException) {
            MutationResult(MutationStatus.save_failed, "凭据文件损坏，需要重置全部服务凭据")
        }
    }

    fun clearCredential(provider: Provider): MutationResult = synchronized(lock) {
        try {
            val vault = readVault()
            vault.remove(provider.name)
            writeAtomic(file, vault.toString())
            current.value = readStates()
            revisionState.value = revisionState.value.let { it + (provider to (it.getValue(provider) + 1)) }
            MutationResult(MutationStatus.applied)
        } catch (_: IOException) {
            MutationResult(MutationStatus.save_failed, "清除失败，请重试")
        } catch (_: JSONException) {
            MutationResult(MutationStatus.save_failed, "凭据文件损坏，需要重置全部服务凭据")
        }
    }

    /** Explicit settings action: removes all three providers, including an unreadable vault. */
    fun resetAllCredentials(): MutationResult = synchronized(lock) {
        try {
            writeAtomic(file, "{}")
            current.value = Provider.entries.associateWith { CredentialState.NotConfigured }
            revisionState.value = revisionState.value.mapValues { (_, revision) -> revision + 1 }
            MutationResult(MutationStatus.applied)
        } catch (_: IOException) { MutationResult(MutationStatus.save_failed, "重置失败，原文件已保留") }
    }

    /** One request uses this snapshot; later requests must read again after replacement/clear. */
    fun <T> withCredential(provider: Provider, use: (String) -> T): T? {
        val secret = synchronized(lock) {
            try {
                val vault = readVault()
                if (!vault.has(provider.name)) return null
                val entry = vault.getJSONObject(provider.name)
                decrypt(entry)
            } catch (_: GeneralSecurityException) { throw CredentialUnavailable() }
              catch (_: JSONException) { throw CredentialUnavailable() }
              catch (_: IllegalArgumentException) { throw CredentialUnavailable() }
        }
        return use(secret)
    }

    private fun readStates(): Map<Provider, CredentialState> {
        val vault = try { readVault() }
            catch (_: IOException) { return Provider.entries.associateWith { CredentialState.RequiresConfiguration } }
            catch (_: JSONException) { return Provider.entries.associateWith { CredentialState.RequiresConfiguration } }
        return Provider.entries.associateWith { provider ->
        try {
            if (!vault.has(provider.name)) CredentialState.NotConfigured else {
                decrypt(vault.getJSONObject(provider.name)); CredentialState.Configured
            }
        } catch (_: IOException) { CredentialState.RequiresConfiguration }
          catch (_: GeneralSecurityException) { CredentialState.RequiresConfiguration }
          catch (_: JSONException) { CredentialState.RequiresConfiguration }
          catch (_: IllegalArgumentException) { CredentialState.RequiresConfiguration }
        }
    }

    private fun readVault(): JSONObject = if (file.exists() || File(file.path + ".bak").exists())
        AtomicFile(file).openRead().bufferedReader().use { JSONObject(it.readText()) } else JSONObject()

    private fun decrypt(entry: JSONObject): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(entry.getString("iv"), Base64.NO_WRAP)))
        return String(cipher.doFinal(Base64.decode(entry.getString("ciphertext"), Base64.NO_WRAP)), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val vault = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "me.travel.journal.provider-credentials"
        (vault.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
