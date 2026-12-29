package com.kagzio.doc.data.di

import com.kagzio.doc.data.ai.AzureOpenAiDocumentAnalyzer
import com.kagzio.doc.data.ai.AzureOpenAiDocumentChatRepository
import com.kagzio.doc.data.ai.AzureOpenAiExtractionRepository
import com.kagzio.doc.data.ai.AzureOpenAiFolderCategorizer
import com.kagzio.doc.data.file.DocumentPdfExporter
import com.kagzio.doc.data.file.FilePageSizeProvider
import com.kagzio.doc.data.file.FileScanSessionRepository
import com.kagzio.doc.data.image.AndroidPageImageEncoder
import com.kagzio.doc.data.image.AndroidPageImageProcessor
import com.kagzio.doc.data.ocr.MlKitOcrEngine
import com.kagzio.doc.data.repository.DocumentRepositoryImpl
import com.kagzio.doc.data.repository.FolderRepositoryImpl
import com.kagzio.doc.data.repository.RecentSearchRepositoryImpl
import com.kagzio.doc.data.repository.TrashRepositoryImpl
import com.kagzio.doc.data.time.FirebaseCloudTimeProvider
import com.kagzio.doc.domain.repository.AiExtractionRepository
import com.kagzio.doc.domain.repository.DocumentAnalyzer
import com.kagzio.doc.domain.repository.DocumentChatRepository
import com.kagzio.doc.domain.repository.DocumentExporter
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.FolderCategorizer
import com.kagzio.doc.domain.repository.FolderRepository
import com.kagzio.doc.domain.repository.OcrEngine
import com.kagzio.doc.domain.repository.PageSizeProvider
import com.kagzio.doc.domain.repository.PageImageEncoder
import com.kagzio.doc.domain.repository.PageImageProcessor
import com.kagzio.doc.domain.repository.RecentSearchRepository
import com.kagzio.doc.domain.repository.ScanSessionRepository
import com.kagzio.doc.domain.repository.TrashRepository
import com.kagzio.doc.domain.time.CloudTimeProvider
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
    abstract fun bindDocumentChatRepository(impl: AzureOpenAiDocumentChatRepository): DocumentChatRepository

    @Binds
    abstract fun bindChatSessionQuotaStore(impl: com.kagzio.doc.presentation.chat.SharedPreferencesChatSessionQuotaStore): com.kagzio.doc.presentation.chat.ChatSessionQuotaStore

    @Binds
    abstract fun bindChatEntitlementChecker(impl: com.kagzio.doc.presentation.chat.BillingChatEntitlementChecker): com.kagzio.doc.presentation.chat.ChatEntitlementChecker

    @Binds
    abstract fun bindAiExtractionRepository(impl: AzureOpenAiExtractionRepository): AiExtractionRepository

    @Binds
    abstract fun bindFolderCategorizer(impl: AzureOpenAiFolderCategorizer): FolderCategorizer

    @Binds
    abstract fun bindPageImageEncoder(impl: AndroidPageImageEncoder): PageImageEncoder

    @Binds
    abstract fun bindDocumentExporter(impl: DocumentPdfExporter): DocumentExporter

    @Binds
    abstract fun bindFolderRepository(impl: FolderRepositoryImpl): FolderRepository

    @Binds
    abstract fun bindRecentSearchRepository(impl: RecentSearchRepositoryImpl): RecentSearchRepository

    @Binds
    abstract fun bindTrashRepository(impl: TrashRepositoryImpl): TrashRepository

    @Binds
    abstract fun bindCloudTimeProvider(impl: FirebaseCloudTimeProvider): CloudTimeProvider
}
