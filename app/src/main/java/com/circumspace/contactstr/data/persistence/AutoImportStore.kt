package com.circumspace.contactstr.data.persistence

import android.content.Context
import com.circumspace.contactstr.data.DeviceContactImport.AccountKey
import com.circumspace.contactstr.security.SecureBlob
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Auto-import settings, encrypted at rest and scoped per owner like [ContactStore]: whether it is
 * on, which phone accounts it watches, and the raw contact ids it has already handled. A handled
 * id is never imported again, so a contact deleted in Hessible stays deleted.
 */
class AutoImportStore(private val context: Context) {
    data class State(
        val enabled: Boolean = false,
        val accounts: Set<AccountKey> = emptySet(),
        val handledRawIds: Set<Long> = emptySet(),
    )

    private fun file(owner: String) = File(context.filesDir, "autoimport_${owner.take(16)}.bin")

    fun delete(owner: String) {
        file(owner).delete()
    }

    fun load(owner: String): State {
        val f = file(owner)
        if (!f.exists()) return State()
        return runCatching {
            val json = JSONObject(String(SecureBlob.open(f.readBytes()), Charsets.UTF_8))
            val accounts = json.optJSONArray("accounts") ?: JSONArray()
            val handled = json.optJSONArray("handled") ?: JSONArray()
            State(
                enabled = json.optBoolean("enabled"),
                accounts = (0 until accounts.length()).mapTo(HashSet()) { i ->
                    val a = accounts.getJSONObject(i)
                    AccountKey(a.optStringOrNull("type"), a.optStringOrNull("name"))
                },
                handledRawIds = (0 until handled.length()).mapTo(HashSet()) { handled.getLong(it) },
            )
        }.getOrDefault(State())
    }

    fun save(owner: String, state: State) {
        val json = JSONObject().apply {
            put("enabled", state.enabled)
            put(
                "accounts",
                JSONArray().apply {
                    state.accounts.forEach { a ->
                        put(JSONObject().apply {
                            put("type", a.type ?: JSONObject.NULL)
                            put("name", a.name ?: JSONObject.NULL)
                        })
                    }
                },
            )
            put("handled", JSONArray().apply { state.handledRawIds.forEach { put(it) } })
        }
        file(owner).writeBytes(SecureBlob.seal(json.toString().toByteArray(Charsets.UTF_8)))
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { has(key) }
}
