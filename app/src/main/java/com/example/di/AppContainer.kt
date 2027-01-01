package com.example.di

import android.content.Context
import com.example.core.cloud.CloudSyncBackend
import com.example.core.cloud.FirebaseCloudSyncBackend
import com.example.core.data.ConnectivityMonitor
import com.example.core.data.CustomerRepository
import com.example.core.data.FinanceRepository
import com.example.core.data.InventoryRepository
import com.example.core.data.LoyaltyRepository
import com.example.core.data.OperationsRepository
import com.example.core.data.PosRepository
import com.example.core.data.RestaurantRepository
import com.example.core.data.RetailCoreRepository
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.AppPreferences

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: RetailCoreDatabase by lazy {
        RetailCoreDatabase.build(appContext)
    }

    val preferences: AppPreferences by lazy {
        AppPreferences(appContext)
    }

    val connectivityMonitor: ConnectivityMonitor by lazy {
        ConnectivityMonitor(appContext)
    }

    val cloudSyncBackend: CloudSyncBackend by lazy {
        FirebaseCloudSyncBackend(appContext)
    }

    val repository: RetailCoreRepository by lazy {
        RetailCoreRepository(
            db = database,
            cloud = cloudSyncBackend,
            prefs = preferences
        )
    }

    val inventoryRepository: InventoryRepository by lazy {
        InventoryRepository(db = database, eventBus = domainEventBus)
    }

    val customerRepository: CustomerRepository by lazy {
        CustomerRepository(db = database, eventBus = domainEventBus)
    }

    val posRepository: PosRepository by lazy {
        PosRepository(db = database, eventBus = domainEventBus)
    }

    val loyaltyRepository: LoyaltyRepository by lazy {
        LoyaltyRepository(db = database)
    }

    val financeRepository: FinanceRepository by lazy {
        FinanceRepository(db = database)
    }

    val operationsRepository: OperationsRepository by lazy {
        OperationsRepository(db = database, prefs = preferences)
    }

    val restaurantRepository: RestaurantRepository by lazy {
        RestaurantRepository(db = database)
    }

    val pricingRulesRepository: com.example.core.data.PricingRulesRepository by lazy {
        com.example.core.data.PricingRulesRepository(db = database)
    }

    val domainEventBus: com.example.core.domain.DomainEventBus by lazy {
        com.example.core.domain.DomainEventBus()
    }

    val timelineSubscriber: com.example.core.data.DomainEventTimelineSubscriber by lazy {
        com.example.core.data.DomainEventTimelineSubscriber(db = database, eventBus = domainEventBus).also {
            it.start()
        }
    }

    val activityRepository: com.example.core.data.ActivityRepository by lazy {
        // Ensure auto-timeline subscriber starts whenever activity timeline features are accessed.
        timelineSubscriber
        com.example.core.data.ActivityRepository(db = database, eventBus = domainEventBus)
    }

    val multiDeviceSyncEngine: com.example.core.cloud.MultiDeviceSyncEngine by lazy {
        com.example.core.cloud.MultiDeviceSyncEngine(
            db = database,
            cloud = cloudSyncBackend,
            prefs = preferences,
            eventBus = domainEventBus,
            connectivity = connectivityMonitor,
            onBackgroundSyncNeeded = { orgId ->
                com.example.core.cloud.SyncWorkScheduler.enqueueImmediateSync(appContext, orgId)
            },
            onSyncEnabledChanged = { orgId, enabled ->
                if (enabled) {
                    com.example.core.cloud.SyncWorkScheduler.schedulePeriodicSync(appContext, orgId)
                } else {
                    com.example.core.cloud.SyncWorkScheduler.cancelSync(appContext, orgId)
                }
            }
        )
    }
}
