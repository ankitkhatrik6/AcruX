package com.acrux.ai.di

import android.content.Context
import com.acrux.ai.data.documents.DocumentService
import com.acrux.ai.data.model.ModelDescriptor
import com.acrux.ai.data.model.ModelDownloadManager
import com.acrux.ai.data.storage.AtomicFileStore
import com.acrux.ai.data.storage.AurenRepository
import com.acrux.ai.engine.AcruXEngine
import com.acrux.ai.engine.ContextBudgetManager
import com.acrux.ai.engine.LlamaAcruXEngine
import com.acrux.ai.engine.withLoadedInfo

class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  val fileStore = AtomicFileStore(appContext.filesDir)
  val repository = AurenRepository(fileStore)

  val downloadManager = ModelDownloadManager(appContext, ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B)

  val documentService = DocumentService(appContext)
  val contextBudgetManager = ContextBudgetManager()

  val acruXEngine: AcruXEngine =
    LlamaAcruXEngine(
      context = appContext,
      downloadManager = downloadManager,
      onModelMetaInspected = { info ->
        val existing = repository.loadModelRecord()
        if (existing != null) {
          repository.saveModelRecord(existing.withLoadedInfo(info))
        }
      },
    )
}
