package com.chirag.scanapp.data.di

import com.chirag.scanapp.data.file.FilePageSizeProvider
import com.chirag.scanapp.data.file.FileScanSessionRepository
import com.chirag.scanapp.data.image.AndroidPageImageProcessor
import com.chirag.scanapp.data.repository.DocumentRepositoryImpl
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.repository.PageSizeProvider
import com.chirag.scanapp.domain.repository.PageImageProcessor
import com.chirag.scanapp.domain.repository.ScanSessionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindDocumentRepository(impl: DocumentRepositoryImpl): DocumentRepository

    @Binds
    abstract fun bindScanSessionRepository(impl: FileScanSessionRepository): ScanSessionRepository

    @Binds
    abstract fun bindPageSizeProvider(impl: FilePageSizeProvider): PageSizeProvider

    @Binds
    abstract fun bindPageImageProcessor(impl: AndroidPageImageProcessor): PageImageProcessor
}
