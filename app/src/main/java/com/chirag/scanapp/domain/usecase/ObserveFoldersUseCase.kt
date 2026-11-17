package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.domain.repository.FolderRepository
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
