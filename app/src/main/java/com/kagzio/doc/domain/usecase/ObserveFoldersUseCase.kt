package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.domain.model.Folder
import com.kagzio.doc.domain.repository.FolderRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn

/** Observes all content-based folders from the folder repository. */
class ObserveFoldersUseCase @Inject constructor(
    private val folderRepository: FolderRepository,
    private val dispatchers: AppDispatchers,
) {
    operator fun invoke(): Flow<List<Folder>> =
        folderRepository.observeFolders().flowOn(dispatchers.io)
}
