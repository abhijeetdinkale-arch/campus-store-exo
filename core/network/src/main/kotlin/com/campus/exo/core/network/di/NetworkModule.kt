package com.campus.exo.core.network.di

import com.campus.exo.core.network.SupabaseProvider
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.ChatRemoteDataSource
import com.campus.exo.core.network.datasource.ListingRemoteDataSource
import com.campus.exo.core.network.datasource.PaymentAndAdminRemoteDataSource
import com.campus.exo.core.network.datasource.SupabaseAuthRemoteDataSource
import com.campus.exo.core.network.datasource.SupabaseChatRemoteDataSource
import com.campus.exo.core.network.datasource.SupabaseListingRemoteDataSource
import com.campus.exo.core.network.datasource.SupabasePaymentAndAdminRemoteDataSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NetworkModule {

    @Binds
    @Singleton
    abstract fun bindAuthRemoteDataSource(impl: SupabaseAuthRemoteDataSource): AuthRemoteDataSource

    @Binds
    @Singleton
    abstract fun bindListingRemoteDataSource(impl: SupabaseListingRemoteDataSource): ListingRemoteDataSource

    @Binds
    @Singleton
    abstract fun bindChatRemoteDataSource(impl: SupabaseChatRemoteDataSource): ChatRemoteDataSource

    @Binds
    @Singleton
    abstract fun bindPaymentAndAdminRemoteDataSource(
        impl: SupabasePaymentAndAdminRemoteDataSource,
    ): PaymentAndAdminRemoteDataSource

    companion object {
        @Provides
        @Singleton
        fun provideNetworkJson(): Json = SupabaseProvider.defaultNetworkJson()
    }
}
