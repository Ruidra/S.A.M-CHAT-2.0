package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.contacts.DeviceContactEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "SupabaseDiscovery"
private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

data class DiscoveredProfile(
    val userId: String,
    val phoneE164: String,
    val displayName: String,
    val username: String?,
    val avatarUrl: String?,
    val aboutText: String?,
    val isOnline: Boolean,
    val lastSeen: String?,
)

sealed interface DiscoveryLookupResult {
    data class Found(val profile: DiscoveredProfile) : DiscoveryLookupResult
    data class NotRegistered(val phoneE164: String) : DiscoveryLookupResult
    data class NotConfigured(val message: String) : DiscoveryLookupResult
    data class RateLimited(val message: String) : DiscoveryLookupResult
    data class Error(val message: String) : DiscoveryLookupResult
}

sealed interface ContactSyncResult {
    data class Success(val matched: List<MatchedContact>) : ContactSyncResult
    data class NotConfigured(val message: String) : ContactSyncResult
    data class Error(val message: String) : ContactSyncResult
}

data class MatchedContact(
    val userId: String,
    val phoneE164: String,
    val phoneHash: String,
    val displayName: String,
    val username: String?,
    val avatarUrl: String?,
    val aboutText: String?,
)

class SupabaseDiscoveryClient(
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/'),
    private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY.trim(),
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    fun isConfigured(): Boolean {
        return supabaseUrl.startsWith("https://") &&
            supabaseAnonKey.isNotBlank() &&
            !supabaseAnonKey.contains("YOUR_", ignoreCase = true)
    }

    suspend fun findUserByPhone(
        phoneE164: String,
        accessToken: String? = null,
    ): DiscoveryLookupResult = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext DiscoveryLookupResult.NotConfigured(
                "Supabase backend is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets."
            )
        }

        val payload = JSONObject().apply {
            put("p_phone_e164", phoneE164)
        }.toString()

        val authHeader = "Bearer ${accessToken?.takeIf { it.isNotBlank() } ?: supabaseAnonKey}"
        val request = Request.Builder()
            .url("$supabaseUrl/rest/v1/rpc/find_user_by_phone")
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", authHeader)
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 429 || body.contains("Rate limit", ignoreCase = true)) {
                        return@withContext DiscoveryLookupResult.RateLimited(
                            "Too many phone searches. Please wait a few minutes and try again."
                        )
                    }
                    if (response.code == 401 || response.code == 403) {
                        return@withContext DiscoveryLookupResult.Error(
                            "Supabase authentication required. Sign in with an authenticated Supabase session to query directory."
                        )
                    }
                    Log.e(TAG, "find_user_by_phone failed (${response.code}): $body")
                    return@withContext DiscoveryLookupResult.Error(
                        "Discovery failed (HTTP ${response.code}). Verify Supabase migration 001 is applied."
                    )
                }

                val array = JSONArray(body.ifBlank { "[]" })
                if (array.length() == 0) {
                    return@withContext DiscoveryLookupResult.NotRegistered(phoneE164)
                }
                val obj = array.getJSONObject(0)
                DiscoveryLookupResult.Found(
                    DiscoveredProfile(
                        userId = obj.getString("user_id"),
                        phoneE164 = phoneE164,
                        displayName = obj.optString("display_name").ifBlank { phoneE164 },
                        username = obj.optString("username").takeIf { it.isNotBlank() && it != "null" },
                        avatarUrl = obj.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                        aboutText = obj.optString("about_text").takeIf { it.isNotBlank() && it != "null" },
                        isOnline = obj.optBoolean("is_online", false),
                        lastSeen = obj.optString("last_seen").takeIf { it.isNotBlank() && it != "null" },
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Network error during phone lookup", e)
            DiscoveryLookupResult.Error(e.localizedMessage ?: "Network error during search.")
        }
    }

    suspend fun matchContacts(
        entries: List<DeviceContactEntry>,
        accessToken: String? = null,
    ): ContactSyncResult = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext ContactSyncResult.NotConfigured(
                "Supabase backend is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets."
            )
        }
        if (entries.isEmpty()) {
            return@withContext ContactSyncResult.Success(emptyList())
        }

        val byHash = entries.associateBy { it.phoneHash }
        val matchedAll = mutableListOf<MatchedContact>()
        val authHeader = "Bearer ${accessToken?.takeIf { it.isNotBlank() } ?: supabaseAnonKey}"

        try {
            entries.chunked(250).forEach { batch ->
                val hashesJson = JSONArray().apply {
                    batch.forEach { put(it.phoneHash) }
                }
                val payload = JSONObject().apply {
                    put("p_hashes", hashesJson)
                }.toString()

                val request = Request.Builder()
                    .url("$supabaseUrl/rest/v1/rpc/match_contact_hashes")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", authHeader)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        Log.e(TAG, "match_contact_hashes failed (${response.code}): $body")
                        return@withContext ContactSyncResult.Error(
                            "Contact sync failed (HTTP ${response.code})."
                        )
                    }
                    val arr = JSONArray(body.ifBlank { "[]" })
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val hash = obj.getString("phone_hash")
                        val local = byHash[hash] ?: continue
                        matchedAll.add(
                            MatchedContact(
                                userId = obj.getString("user_id"),
                                phoneE164 = local.phoneE164,
                                phoneHash = hash,
                                displayName = obj.optString("display_name").ifBlank { local.displayName },
                                username = obj.optString("username").takeIf { it.isNotBlank() && it != "null" },
                                avatarUrl = obj.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                                aboutText = obj.optString("about_text").takeIf { it.isNotBlank() && it != "null" },
                            )
                        )
                    }
                }
            }
            ContactSyncResult.Success(matchedAll)
        } catch (e: Exception) {
            Log.e(TAG, "Network error during contact sync", e)
            ContactSyncResult.Error(e.localizedMessage ?: "Network error during contact sync.")
        }
    }
}
