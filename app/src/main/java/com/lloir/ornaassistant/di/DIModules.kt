package com.lloir.ornaassistant.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.lloir.ornaassistant.data.database.OrnaDatabase
import com.lloir.ornaassistant.data.database.dao.*
import com.lloir.ornaassistant.data.preferences.SettingsDataStore
import com.lloir.ornaassistant.data.repository.*
import com.lloir.ornaassistant.domain.repository.*
import com.lloir.ornaassistant.domain.repository.OrnaItemRepository as DomainOrnaItemRepository
import com.lloir.ornaassistant.domain.repository.ItemDatabase
import com.lloir.ornaassistant.domain.repository.ItemParser
import com.lloir.ornaassistant.domain.language.LanguageManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideOrnaDatabase(@ApplicationContext context: Context): OrnaDatabase {
        return Room.databaseBuilder(
            context.applicationContext,
            OrnaDatabase::class.java,
            OrnaDatabase.DATABASE_NAME
        )
            .addMigrations(
                OrnaDatabase.MIGRATION_LEGACY_TO_1,
                OrnaDatabase.MIGRATION_1_2,
                OrnaDatabase.MIGRATION_2_3,
                OrnaDatabase.MIGRATION_3_4
            )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideDungeonVisitDao(database: OrnaDatabase): DungeonVisitDao {
        return database.dungeonVisitDao()
    }

    @Provides
    fun provideKingdomMemberDao(database: OrnaDatabase): KingdomMemberDao {
        return database.kingdomMemberDao()
    }

    @Provides
    fun provideItemAssessmentDao(database: OrnaDatabase): ItemAssessmentDao {
        return database.itemAssessmentDao()
    }

    @Provides
    fun provideMaterialDao(database: OrnaDatabase): MaterialDao {
        return database.materialDao()
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideContext(@ApplicationContext context: Context): Context {
        return context
    }

    @Provides
    @Singleton
    fun provideSharedPreferences(@ApplicationContext context: Context): android.content.SharedPreferences {
        return context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
    }

    @Provides
    @Singleton
    fun provideLanguageManager(@ApplicationContext context: Context): LanguageManager {
        return LanguageManager(context)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideGson(): Gson {
        return GsonBuilder()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss")
            .create()
    }


}

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): SettingsDataStore {
        return SettingsDataStore(context)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object WorkModule {

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager {
        return WorkManager.getInstance(context)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ServiceModule {
    // Screen parsers are automatically provided by Hilt since they have @Inject constructors
    // No need to provide them manually - Hilt will handle the dependency injection
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindDungeonRepository(
        dungeonRepositoryImpl: DungeonRepositoryImpl
    ): DungeonRepository

    @Binds
    abstract fun bindKingdomRepository(
        kingdomRepositoryImpl: KingdomRepositoryImpl
    ): KingdomRepository

    @Binds
    abstract fun bindItemAssessmentRepository(
        itemAssessmentRepositoryImpl: ItemAssessmentRepositoryImpl
    ): ItemAssessmentRepository

    @Binds
    abstract fun bindSettingsRepository(
        settingsRepositoryImpl: SettingsRepositoryImpl
    ): SettingsRepository

    @Binds
    abstract fun bindNotificationRepository(
        notificationRepositoryImpl: NotificationRepositoryImpl
    ): NotificationRepository

    @Binds
    abstract fun bindMaterialRepository(
        materialRepositoryImpl: MaterialRepositoryImpl
    ): MaterialRepository

    @Binds
    abstract fun bindOrnaItemRepository(
        ornaItemRepository: OrnaItemRepositoryImpl
    ): DomainOrnaItemRepository

    @Binds
    abstract fun bindItemDatabase(
        enhancedItemDatabaseImpl: EnhancedItemDatabaseImpl
    ): ItemDatabase

    @Binds
    abstract fun bindItemParser(
        jsonItemParserImpl: JsonItemParserImpl
    ): ItemParser


}
