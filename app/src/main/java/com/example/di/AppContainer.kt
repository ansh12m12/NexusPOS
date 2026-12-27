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
        InventoryRepository(db = database)
    }

    val customerRepository: CustomerRepository by lazy {
        CustomerRepository(db = database)
    }

    val posRepository: PosRepository by lazy {
        PosRepository(db = database)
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
}
