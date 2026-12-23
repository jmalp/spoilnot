package com.parcha.spoilnot.feature.grocery.data

import com.parcha.spoilnot.core.firebase.FirestoreChangeMapper
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
import com.parcha.spoilnot.feature.grocery.domain.StoreLocationSource
import com.parcha.spoilnot.feature.grocery.domain.StoreModeSettings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
interface GroceryDataModule {
    @Binds
    fun groceryRepository(impl: FirestoreGroceryRepository): GroceryRepository

    @Binds
    fun storeModeSettings(impl: AppPreferences): StoreModeSettings

    @Binds
    @IntoSet
    fun groceryChangeMapper(impl: GroceryChangeMapper): FirestoreChangeMapper
}

/** On its own, so device tests can say where the phone is. */
@Module
@InstallIn(SingletonComponent::class)
interface StoreLocationModule {
    @Binds
    fun storeLocationSource(impl: StoreGeofenceManager): StoreLocationSource
}
