package com.campus.exo.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.serialization.json.Json
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thrown when an operation attempts to access Supabase before valid credentials are configured.
 */
class SupabaseNotConfiguredException(
    message: String = "Supabase is not configured. Set SUPABASE_URL and SUPABASE_ANON_KEY in local.properties.",
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

/**
 * Provides safe, lazy-tolerant access to [SupabaseClient].
 *
 * When `BuildConfig.SUPABASE_URL` / `BuildConfig.SUPABASE_ANON_KEY` remain at placeholder defaults,
 * [isConfigured] evaluates to `false`, [clientOrNull] stays `null`, and [requireClient] returns
 * `Result.failure(SupabaseNotConfiguredException)` without crashing application startup.
 */
@Singleton
class SupabaseProvider internal constructor(
    val supabaseUrl: String,
    val supabaseAnonKey: String,
    private val json: Json = defaultNetworkJson(),
    private val httpClientEngine: HttpClientEngine? = null,
) {
    @Inject
    constructor(json: Json) : this(
        supabaseUrl = BuildConfig.SUPABASE_URL,
        supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
        json = json,
        httpClientEngine = null,
    )

    val isConfigured: Boolean = isValidConfig(supabaseUrl, supabaseAnonKey)

    private val clientResult: Result<SupabaseClient> = if (!isConfigured) {
        Result.failure(SupabaseNotConfiguredException())
    } else {
        runCatching {
            createSupabaseClient(
                supabaseUrl = supabaseUrl.trim().trimEnd('/'),
                supabaseKey = supabaseAnonKey.trim(),
            ) {
                httpEngine = httpClientEngine ?: OkHttp.create()
                defaultSerializer = KotlinXSerializer(json)
                install(Auth) {
                    if (httpClientEngine != null) {
                        sessionManager = MemorySessionManager()
                        codeVerifierCache = MemoryCodeVerifierCache()
                    }
                }
                install(Postgrest)
                install(Storage)
                install(Realtime)
            }
        }.recoverCatching { throwable ->
            throw SupabaseNotConfiguredException(
                message = "Failed to initialize Supabase client: ${throwable.message ?: "unknown error"}",
                cause = throwable,
            )
        }
    }

    val clientOrNull: SupabaseClient?
        get() = clientResult.getOrNull()

    val initializationError: Throwable?
        get() = clientResult.exceptionOrNull()

    fun requireClient(): Result<SupabaseClient> = clientResult

    fun publicStorageUrl(bucket: String, storagePath: String): String {
        val trimmedPath = storagePath.trim()
        if (trimmedPath.startsWith("http://", ignoreCase = true) ||
            trimmedPath.startsWith("https://", ignoreCase = true)
        ) {
            return trimmedPath
        }
        val cleanBase = supabaseUrl.trim().trimEnd('/')
        val cleanPath = trimmedPath.trimStart('/')
        return "$cleanBase/storage/v1/object/public/$bucket/$cleanPath"
    }

    companion object {
        const val PLACEHOLDER_URL = "https://placeholder.supabase.co"
        const val PLACEHOLDER_ANON_KEY = "placeholder-anon-key"
        const val BUCKET_LISTING_IMAGES = "listing-images"
        const val BUCKET_PAYMENT_PROOFS = "payment-proofs"

        fun defaultNetworkJson(): Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

        internal fun isValidConfig(url: String, anonKey: String): Boolean {
            val cleanUrl = url.trim()
            val cleanKey = anonKey.trim()
            if (cleanUrl.isBlank() || cleanKey.isBlank()) return false
            if (cleanUrl.equals(PLACEHOLDER_URL, ignoreCase = true)) return false
            if (cleanUrl.contains("placeholder", ignoreCase = true)) return false
            if (cleanKey == PLACEHOLDER_ANON_KEY) return false
            return runCatching {
                val uri = URI(cleanUrl)
                (uri.scheme == "https" || uri.scheme == "http") && !uri.host.isNullOrBlank()
            }.getOrDefault(false)
        }
    }
}
