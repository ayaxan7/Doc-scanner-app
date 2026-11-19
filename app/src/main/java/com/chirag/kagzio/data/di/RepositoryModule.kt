package com.chirag.kagzio.data.di

import com.chirag.kagzio.data.ai.AzureOpenAiDocumentAnalyzer
import com.chirag.kagzio.data.ai.AzureOpenAiFolderCategorizer
import com.chirag.kagzio.data.file.DocumentPdfExporter
import com.chirag.kagzio.data.file.FilePageSizeProvider
import com.chirag.kagzio.data.file.FileScanSessionRepository
import com.chirag.kagzio.data.image.AndroidPageImageEncoder
import com.chirag.kagzio.data.image.AndroidPageImageProcessor
import com.chirag.kagzio.data.ocr.MlKitOcrEngine
import com.chirag.kagzio.data.repository.DocumentRepositoryImpl
import com.chirag.kagzio.data.repository.FolderRepositoryImpl
import com.chirag.kagzio.domain.repository.DocumentAnalyzer
import com.chirag.kagzio.domain.repository.DocumentExporter
import com.chirag.kagzio.domain.repository.DocumentRepository
import com.chirag.kagzio.domain.repository.FolderCategorizer
import com.chirag.kagzio.domain.repository.FolderRepository
import com.chirag.kagzio.domain.repository.OcrEngine
import com.chirag.kagzio.domain.repository.PageSizeProvider
import com.chirag.kagzio.domain.repository.PageImageEncoder
import com.chirag.kagzio.domain.repository.PageImageProcessor
import com.chirag.kagzio.domain.repository.ScanSessionRepository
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
