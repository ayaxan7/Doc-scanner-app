package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.util.DocumentFormatters
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.domain.repository.DocumentRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Buckets the stored documents into month folders, newest month first. */
class ObserveFoldersUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val dispatchers: AppDispatchers,
) {
    operator fun invoke(): Flow<List<Folder>> =
        documentRepository.observeDocuments()
            .map { documents ->
                documents
                    .groupBy { DocumentFormatters.folderIdFor(it.createdAt) }
                    .map { (id, grouped) ->
                        Folder(
                            id = id,
                            label = DocumentFormatters.folderLabelFor(grouped.first().createdAt),
                            documentCount = grouped.size,
                        )
                    }
                    .sortedByDescending { it.id }
            }
            .flowOn(dispatchers.io)
}
