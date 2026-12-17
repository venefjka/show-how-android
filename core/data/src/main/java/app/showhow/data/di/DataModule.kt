package app.showhow.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import app.showhow.data.db.ShowHowDatabase
import app.showhow.data.files.PhotoFiles
import app.showhow.data.files.PhotoImporter
import app.showhow.data.repo.FileSweeper
import app.showhow.data.repo.FolderRepository
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.PreferencesRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.preferences: DataStore<Preferences> by preferencesDataStore("settings")

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): ShowHowDatabase =
        Room.databaseBuilder(context, ShowHowDatabase::class.java, ShowHowDatabase.NAME).build()

    @Provides @Singleton
    fun photoFiles(@ApplicationContext context: Context) = PhotoFiles(context.filesDir, context.cacheDir)

    @Provides @Singleton fun importer(files: PhotoFiles) = PhotoImporter(files)
    @Provides @Singleton fun sweeper(db: ShowHowDatabase, files: PhotoFiles) = FileSweeper(db, files)

    @Provides @Singleton
    fun guides(db: ShowHowDatabase, files: PhotoFiles, importer: PhotoImporter, sweeper: FileSweeper) =
        GuideRepository(db, files, importer, sweeper)

    @Provides @Singleton fun folders(db: ShowHowDatabase) = FolderRepository(db)

    @Provides @Singleton
    fun preferences(@ApplicationContext context: Context) = PreferencesRepository(context.preferences)
}
