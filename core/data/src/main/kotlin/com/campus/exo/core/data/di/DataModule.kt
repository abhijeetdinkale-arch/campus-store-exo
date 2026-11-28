package com.campus.exo.core.data.di

import com.campus.exo.core.data.repository.AdminRepositoryImpl
import com.campus.exo.core.data.repository.AuthRepositoryImpl
import com.campus.exo.core.data.repository.ChatRepositoryImpl
import com.campus.exo.core.data.repository.InAppEscrowPaymentGateway
import com.campus.exo.core.data.repository.ListingRepositoryImpl
import com.campus.exo.core.data.repository.OfflineMeetupPaymentGateway
import com.campus.exo.core.data.repository.PaymentGateway
import com.campus.exo.core.data.repository.PaymentRepositoryImpl
import com.campus.exo.core.data.worker.ListingUploadScheduler
import com.campus.exo.core.data.worker.WorkManagerListingUploadScheduler
import com.campus.exo.core.domain.repository.AdminRepository
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ChatRepository
import com.campus.exo.core.domain.repository.ListingRepository
import com.campus.exo.core.domain.repository.PaymentRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindListingRepository(impl: ListingRepositoryImpl): ListingRepository

    @Binds
    @Singleton
    abstract fun bindChatRepository(impl: ChatRepositoryImpl): ChatRepository

    @Binds
    @Singleton
    abstract fun bindPaymentRepository(impl: PaymentRepositoryImpl): PaymentRepository

    @Binds
    @Singleton
    abstract fun bindAdminRepository(impl: AdminRepositoryImpl): AdminRepository

    @Binds
    @Singleton
    abstract fun bindListingUploadScheduler(impl: WorkManagerListingUploadScheduler): ListingUploadScheduler

    @Binds
    @IntoSet
    @Singleton
    abstract fun bindOfflineMeetupGateway(impl: OfflineMeetupPaymentGateway): PaymentGateway

    @Binds
    @IntoSet
    @Singleton
    abstract fun bindInAppEscrowGateway(impl: InAppEscrowPaymentGateway): PaymentGateway
}
