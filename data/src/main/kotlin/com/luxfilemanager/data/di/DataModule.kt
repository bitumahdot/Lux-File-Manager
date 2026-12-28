package com.luxfilemanager.data.di

import android.content.Context
import androidx.room.Room
import com.luxfilemanager.data.local.BookmarkDao
import com.luxfilemanager.data.local.FavoriteDao
import com.luxfilemanager.data.local.LuxDatabase
import com.luxfilemanager.data.local.RecentSearchDao
import com.luxfilemanager.data.local.TrashDao
import com.luxfilemanager.data.repository.AnalyzerRepositoryImpl
import com.luxfilemanager.data.repository.ArchiveRepositoryImpl
import com.luxfilemanager.data.repository.ChecksumRepositoryImpl
import com.luxfilemanager.data.repository.DocumentRepositoryImpl
import com.luxfilemanager.data.repository.FileRepositoryImpl
import com.luxfilemanager.data.repository.MediaStoreRepositoryImpl
import com.luxfilemanager.data.repository.MetadataRepositoryImpl
import com.luxfilemanager.data.repository.PreferencesRepositoryImpl
import com.luxfilemanager.data.repository.StorageRepositoryImpl
import com.luxfilemanager.domain.repository.AnalyzerRepository
import com.luxfilemanager.domain.repository.ArchiveRepository
import com.luxfilemanager.domain.repository.ChecksumRepository
import com.luxfilemanager.domain.repository.DocumentRepository
import com.luxfilemanager.domain.repository.FileRepository
import com.luxfilemanager.domain.repository.MediaStoreRepository
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.repository.PreferencesRepository
import com.luxfilemanager.domain.repository.StorageRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LuxDatabase =
        Room.databaseBuilder(context, LuxDatabase::class.java, "lux_file_manager.db")
            .fallbackToDestructiveMigration(true)
            .build()

    @Provides
    fun provideFavoriteDao(db: LuxDatabase): FavoriteDao = db.favoriteDao()

    @Provides
    fun provideBookmarkDao(db: LuxDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    fun provideRecentSearchDao(db: LuxDatabase): RecentSearchDao = db.recentSearchDao()

    @Provides
    fun provideTrashDao(db: LuxDatabase): TrashDao = db.trashDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindFileRepository(impl: FileRepositoryImpl): FileRepository

    @Binds
    @Singleton
    abstract fun bindStorageRepository(impl: StorageRepositoryImpl): StorageRepository

    @Binds
    @Singleton
    abstract fun bindMediaStoreRepository(impl: MediaStoreRepositoryImpl): MediaStoreRepository

    @Binds
    @Singleton
    abstract fun bindMetadataRepository(impl: MetadataRepositoryImpl): MetadataRepository

    @Binds
    @Singleton
    abstract fun bindArchiveRepository(impl: ArchiveRepositoryImpl): ArchiveRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: PreferencesRepositoryImpl): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindAnalyzerRepository(impl: AnalyzerRepositoryImpl): AnalyzerRepository

    @Binds
    @Singleton
    abstract fun bindChecksumRepository(impl: ChecksumRepositoryImpl): ChecksumRepository

    @Binds
    @Singleton
    abstract fun bindDocumentRepository(impl: DocumentRepositoryImpl): DocumentRepository
}
