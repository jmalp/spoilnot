package com.parcha.spoilnot.feature.grocery

import com.parcha.spoilnot.feature.grocery.data.StoreLocationModule
import com.parcha.spoilnot.feature.grocery.domain.LocationAccess
import com.parcha.spoilnot.feature.grocery.domain.LocationFix
import com.parcha.spoilnot.feature.grocery.domain.StoreLocationSource
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.time.Duration
import java.time.Instant
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Tests say where the phone is; nowhere by default, so no other test meets store mode. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [StoreLocationModule::class])
object FakeStoreLocationModule {
    @Provides
    @Singleton
    fun fake(): FakeStoreLocation = FakeStoreLocation()

    @Provides
    fun source(fake: FakeStoreLocation): StoreLocationSource = fake
}

class FakeStoreLocation : StoreLocationSource {
    /** Latitude and longitude. */
    val position = MutableStateFlow<Pair<Double, Double>?>(null)

    override fun access(): Flow<LocationAccess> = flowOf(LocationAccess.Precise)

    override suspend fun lastKnown(): LocationFix? = null

    override fun fixes(every: Duration): Flow<LocationFix> =
        position.filterNotNull().map { (lat, lng) -> LocationFix(lat, lng, accuracyMeters = 10.0, at = Instant.now()) }
}
