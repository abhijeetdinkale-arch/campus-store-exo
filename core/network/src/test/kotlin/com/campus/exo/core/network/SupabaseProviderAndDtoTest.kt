package com.campus.exo.core.network

import com.campus.exo.core.network.dto.AppConfigRowDto
import com.campus.exo.core.network.dto.ListingDto
import com.campus.exo.core.network.dto.ProfileDto
import com.campus.exo.core.network.dto.ProfileUpsertDto
import com.campus.exo.core.network.dto.TRANSACTION_SAFE_COLUMN_LIST
import com.campus.exo.core.network.dto.TransactionDto
import com.campus.exo.core.network.dto.toAppConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SupabaseProviderAndDtoTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun supabaseProvider_withPlaceholderDefaults_doesNotCrashStartupAndFailsGracefully() {
        val provider = SupabaseProvider(
            supabaseUrl = SupabaseProvider.PLACEHOLDER_URL,
            supabaseAnonKey = SupabaseProvider.PLACEHOLDER_ANON_KEY,
        )

        assertFalse(provider.isConfigured)
        assertNull(provider.clientOrNull)
        assertTrue(provider.initializationError is SupabaseNotConfiguredException)

        val result = provider.requireClient()
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SupabaseNotConfiguredException)
    }

    @Test
    fun supabaseProvider_withValidCredentials_initializesClientSafely() {
        val mockEngine = MockEngine { respondOk("{}") }
        val provider = SupabaseProvider(
            supabaseUrl = "https://demo-project.supabase.co",
            supabaseAnonKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.demo",
            httpClientEngine = mockEngine,
        )

        assertTrue(provider.isConfigured)
        assertNotNull(provider.clientOrNull)
        assertTrue(provider.requireClient().isSuccess)
        assertEquals(
            "https://demo-project.supabase.co/storage/v1/object/public/listing-images/u1/l1/0.webp",
            provider.publicStorageUrl(SupabaseProvider.BUCKET_LISTING_IMAGES, "u1/l1/0.webp"),
        )
    }

    @Test
    fun dtos_exposeZeroPhoneFields_andTransactionProjectionExcludesHandoffCode() {
        val forbiddenTokens = listOf("phone", "mobile", "telephone", "whatsapp", "contact_number")
        val dtoClasses = listOf(
            ProfileDto::class,
            ProfileUpsertDto::class,
            ListingDto::class,
            TransactionDto::class,
        )
        dtoClasses.forEach { kClass ->
            kClass.java.declaredFields.forEach { field ->
                val name = field.name.lowercase()
                forbiddenTokens.forEach { token ->
                    assertFalse("DTO ${kClass.simpleName} must not contain phone field '$name'", name.contains(token))
                }
            }
        }

        assertFalse(
            "TRANSACTION_SAFE_COLUMN_LIST must never expose handoff_code",
            TRANSACTION_SAFE_COLUMN_LIST.contains("handoff_code"),
        )
        assertFalse(
            "TRANSACTION_SAFE_COLUMN_LIST must never use *",
            TRANSACTION_SAFE_COLUMN_LIST.any { it.trim() == "*" },
        )
        assertFalse(
            "TransactionDto must not declare handoffCode",
            TransactionDto::class.java.declaredFields.any { it.name.lowercase().contains("handoff") },
        )

        val config = listOf(
            AppConfigRowDto("standard_30d_paise", JsonPrimitive(24_900)),
            AppConfigRowDto("boost_7d_paise", JsonPrimitive(12_900)),
            AppConfigRowDto("admin_upi_vpa", JsonPrimitive("exo@okaxis")),
        ).toAppConfig()
        assertEquals(24_900L, config.standard30dPaise)
        assertEquals(12_900L, config.boost7dPaise)
        assertEquals("exo@okaxis", config.adminUpiVpa)
    }
}
