package com.aqari.app.di

import android.content.Context
import androidx.room.Room
import com.aqari.app.data.db.AqariDatabase
import com.aqari.app.data.db.MIGRATION_1_2
import com.aqari.app.data.db.MIGRATION_2_3
import com.aqari.app.data.db.MIGRATION_3_4
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AqariDatabase =
        Room.databaseBuilder(context, AqariDatabase::class.java, "aqari.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()

    @Provides fun buildingDao(db: AqariDatabase) = db.buildingDao()
    @Provides fun floorDao(db: AqariDatabase) = db.floorDao()
    @Provides fun apartmentDao(db: AqariDatabase) = db.apartmentDao()
    @Provides fun rentHistoryDao(db: AqariDatabase) = db.rentHistoryDao()
    @Provides fun settingsDao(db: AqariDatabase) = db.settingsDao()
    @Provides fun statsDao(db: AqariDatabase) = db.statsDao()
    @Provides fun tenantDao(db: AqariDatabase) = db.tenantDao()
    @Provides fun contractDao(db: AqariDatabase) = db.contractDao()
    @Provides fun paymentDao(db: AqariDatabase) = db.paymentDao()
    @Provides fun expenseDao(db: AqariDatabase) = db.expenseDao()
    @Provides fun cashTransactionDao(db: AqariDatabase) = db.cashTransactionDao()
}
