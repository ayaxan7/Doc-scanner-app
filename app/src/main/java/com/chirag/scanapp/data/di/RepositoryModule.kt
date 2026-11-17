package com.chirag.scanapp.data.di

import android.content.Context
import com.chirag.scanapp.BuildConfig
import com.chirag.scanapp.data.ai.AzureOpenAiDocumentAnalyzer
import com.chirag.scanapp.data.ai.AzureOpenAiFolderCategorizer
import com.chirag.scanapp.data.file.DocumentPdfExporter
import com.chirag.scanapp.data.file.FilePageSizeProvider
import com.chirag.scanapp.data.file.FileScanSessionRepository
import com.chirag.scanapp.data.image.AndroidPageImageEncoder
import com.chirag.scanapp.data.image.AndroidPageImageProcessor
import com.chirag.scanapp.data.ocr.MlKitOcrEngine
import com.chirag.scanapp.data.repository.DocumentRepositoryImpl
import com.chirag.scanapp.data.repository.FolderRepositoryImpl
import com.chirag.scanapp.domain.repository.DocumentAnalyzer
import com.chirag.scanapp.domain.repository.DocumentExporter
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.repository.FolderCategorizer
import com.chirag.scanapp.domain.repository.FolderRepository
import com.chirag.scanapp.domain.repository.OcrEngine
import com.chirag.scanapp.domain.repository.PageSizeProvider
import com.chirag.scanapp.domain.repository.PageImageEncoder
import com.chirag.scanapp.domain.repository.PageImageProcessor
import com.chirag.scanapp.domain.repository.ScanSessionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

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

    @Binds
    abstract fun bindOcrEngine(impl: MlKitOcrEngine): OcrEngine

    @Binds
    abstract fun bindDocumentAnalyzer(impl: AzureOpenAiDocumentAnalyzer): DocumentAnalyzer

    @Binds
    abstract fun bindFolderCategorizer(impl: AzureOpenAiFolderCategorizer): FolderCategorizer

    @Binds
    abstract fun bindPageImageEncoder(impl: AndroidPageImageEncoder): PageImageEncoder

    @Binds
    abstract fun bindDocumentExporter(impl: DocumentPdfExporter): DocumentExporter

    @Binds
    abstract fun bindFolderRepository(impl: FolderRepositoryImpl): FolderRepository
}
