package com.svendsrud.castradio.di

import com.svendsrud.castradio.cast.CastSessionController
import com.svendsrud.castradio.cast.GoogleCastSessionController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class CastModule {

    @Binds
    abstract fun bindCastSessionController(impl: GoogleCastSessionController): CastSessionController
}
