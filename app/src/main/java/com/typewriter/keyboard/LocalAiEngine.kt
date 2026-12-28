package com.typewriter.keyboard

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.OpenableColumns
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Application-scoped local LiteRT-LM runner for Bring-Your-Own `.litertlm` models
 * (e.g., Gemma 4 E2B, Gemma 3 270M IT, Qwen3 0.6B).
 *
 * Strictly follows Android LiteRT-LM lifecycle mandates:
 *  - Single dedicated thread (`tw-litertlm`) owns Engine & Conversation operations.
 *  - Engine.initialize() runs off the main thread and Engine is stored only after init returns.
 *  - Conversation is always closed before Engine, each at most once, setting fields to null.
 *  - Never closes while streaming: calls cancelProcess() first and waits for terminal callback
 *    (with a safety timeout in case a backend omits the cancel terminal signal).
 */
class LocalAiEngine private constructor(context: Context) {

    interface LoadCallback {
        fun onSuccess(backendLabel: String)
        fun onError(message: String)
    }

    interface GenerateCallback {
        fun onStatus(status: String)
        fun onPartial(fullText: String)
        fun onComplete(fullText: String)
        fun onError(message: String)
        fun onCancelled()
    }

    interface ImportCallback {
        fun onProgress(copiedBytes: Long, totalBytes: Long, percent: Int)
        fun onComplete(path: String, displayName: String, sizeBytes: Long)
        fun onError(message: String)
        fun onCancelled()
    }

    data class CatalogModel(
        val id: String,
        val name: String,
        val badge: String,
        val sizeLabel: String,
        val approxBytes: Long,
        val fileName: String,
        val downloadUrl: String,
        val pageUrl: String,
        val gated: Boolean,
        val description: String
    )

    private val appContext: Context = context.applicationContext
    private val prefs: Prefs = Prefs(appContext)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "tw-litertlm").apply { isDaemon = true }
    }
    private val importExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "tw-litertlm-import").apply { isDaemon = true }
    }

    // Engine & Conversation are owned exclusively by `executor`.
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedModelPath: String? = null
    private var loadedBackendPref: String? = null
    private var pendingAfterStream: Runnable? = null

    private val requestGen = AtomicInteger(0)
    private val cancelImportFlag = AtomicBoolean(false)

    @Volatile private var ready: Boolean = false
    @Volatile private var loading: Boolean = false
    @Volatile private var streaming: Boolean = false
    @Volatile private var importing: Boolean = false
    @Volatile private var downloading: Boolean = false
    @Volatile private var activeDownloadModelId: String = ""
    @Volatile private var lastProgressBytes: Long = 0L
    @Volatile private var lastProgressTotal: Long = -1L
    @Volatile private var lastProgressPct: Int = -1
    @Volatile private var activeImportListener: ImportCallback? = null
    @Volatile private var activeBackendLabel: String = "—"
    @Volatile private var loadedModelName: String = ""
    @Volatile private var lastError: String = ""

    private val idleUnloadRunnable = Runnable {
        if (!loading && !streaming && !importing && ready) {
            Log.i(TAG, "Idle timeout reached; unloading local model to free RAM")
            unload()
        }
    }

    private val cancelTimeoutRunnable = Runnable {
        executor.execute {
            if (streaming) {
                Log.w(TAG, "Cancel terminal callback timed out; forcing stream cleanup")
                streaming = false
                closeConversationLocked()
                runPendingAfterStream()
            }
        }
    }

    fun isReady(): Boolean = ready
    fun isLoading(): Boolean = loading
    fun isBusy(): Boolean = loading || streaming
    fun isStreaming(): Boolean = streaming
    fun isImporting(): Boolean = importing
    fun isDownloading(): Boolean = downloading
    fun getActiveDownloadModelId(): String = activeDownloadModelId
    fun getLastProgressBytes(): Long = lastProgressBytes
    fun getLastProgressTotal(): Long = lastProgressTotal
    fun getLastProgressPct(): Int = lastProgressPct
    fun getActiveBackendLabel(): String = activeBackendLabel
    fun getLoadedModelName(): String = loadedModelName
    fun getLastError(): String = lastError

    fun setImportListener(listener: ImportCallback?) {
        activeImportListener = listener
    }

    fun hasPartialDownload(modelId: String): Long {
        val part = File(File(appContext.filesDir, MODELS_DIR), "dl_$modelId.part")
        return if (part.exists() && part.isFile && part.length() > 0L) part.length() else 0L
    }

    fun clearPartialDownload(modelId: String) {
        val part = File(File(appContext.filesDir, MODELS_DIR), "dl_$modelId.part")
        if (part.exists()) {
            try { part.delete() } catch (_: Throwable) {}
        }
    }

    fun isCatalogModelInstalled(model: CatalogModel): Boolean {
        val f = getImportedModelFile() ?: return false
        return f.name.equals(model.fileName, ignoreCase = true)
    }

    fun hasImportedModel(): Boolean {
        val path = prefs.aiModelPath
        if (path.isNullOrEmpty()) return false
        val f = File(path)
        return f.exists() && f.isFile && f.length() > 0L
    }

    fun getImportedModelFile(): File? {
        val path = prefs.aiModelPath
        if (path.isNullOrEmpty()) return null
        val f = File(path)
        return if (f.exists() && f.isFile && f.length() > 0L) f else null
    }

    fun getImportedModelDisplayName(): String {
        val saved = prefs.aiModelName
        if (!saved.isNullOrEmpty()) return saved
        return getImportedModelFile()?.name ?: "No model imported"
    }

    fun getImportedModelSizeBytes(): Long {
        val f = getImportedModelFile()
        return f?.length() ?: prefs.aiModelSizeBytes
    }

    fun getStatusSummary(): String {
        return when {
            downloading -> "Downloading…"
            importing -> "Importing model…"
            loading -> "Loading model…"
            streaming -> "Generating ($activeBackendLabel)…"
            ready -> "Ready · $activeBackendLabel"
            hasImportedModel() -> "Imported · Idle"
            else -> "No model"
        }
    }

    fun loadModel(callback: LoadCallback?) {
        val modelFile = getImportedModelFile()
        if (modelFile == null) {
            val msg = "No .litertlm model imported yet. Open the AI tab to select one."
            lastError = msg
            post { callback?.onError(msg) }
            return
        }
        val targetPath = modelFile.absolutePath
        val backendPref = prefs.aiBackend.lowercase(Locale.ROOT)
        mainHandler.removeCallbacks(idleUnloadRunnable)

        executor.execute {
            if (ready && engine != null && targetPath == loadedModelPath && backendPref == loadedBackendPref) {
                scheduleIdleUnload()
                val label = activeBackendLabel
                post { callback?.onSuccess(label) }
                return@execute
            }

            if (streaming) {
                requestGen.incrementAndGet()
                try {
                    conversation?.cancelProcess()
                } catch (t: Throwable) {
                    Log.w(TAG, "cancelProcess before load failed", t)
                }
                pendingAfterStream = Runnable {
                    closeConversationLocked()
                    closeEngineLocked()
                    performLoadLocked(targetPath, modelFile.name, backendPref, callback)
                }
                mainHandler.removeCallbacks(cancelTimeoutRunnable)
                mainHandler.postDelayed(cancelTimeoutRunnable, CANCEL_TIMEOUT_MS)
                return@execute
            }

            closeConversationLocked()
            closeEngineLocked()
            performLoadLocked(targetPath, modelFile.name, backendPref, callback)
        }
    }

    private fun performLoadLocked(
        modelPath: String,
        fallbackName: String,
        backendPref: String,
        callback: LoadCallback?
    ) {
        loading = true
        ready = false
        lastError = ""

        val cacheDir = File(appContext.cacheDir, "litertlm_${modelPath.hashCode().toUInt().toString(16)}")
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val candidates: List<Pair<String, Backend>> = when (backendPref) {
            "gpu" -> listOf("GPU" to Backend.GPU())
            "cpu" -> listOf("CPU" to Backend.CPU())
            else -> listOf("GPU" to Backend.GPU(), "CPU" to Backend.CPU())
        }

        var lastFailure: Throwable? = null
        for ((label, backend) in candidates) {
            try {
                Log.i(TAG, "Initializing LiteRT-LM ($label) from $modelPath")
                val config = EngineConfig(
                    modelPath = modelPath,
                    backend = backend,
                    cacheDir = cacheDir.absolutePath
                )
                // Only store `engine` AFTER initialize() returns normally.
                val newEngine = Engine(config)
                newEngine.initialize()
                engine = newEngine
                loadedModelPath = modelPath
                loadedBackendPref = backendPref
                loadedModelName = prefs.aiModelName.ifEmpty { fallbackName }
                activeBackendLabel = label
                ready = true
                loading = false
                scheduleIdleUnload()
                post { callback?.onSuccess(label) }
                return
            } catch (t: Throwable) {
                Log.w(TAG, "LiteRT-LM init failed on $label", t)
                lastFailure = t
                // Do NOT call close() on an Engine whose initialize() threw.
                engine = null
                ready = false
            }
        }

        loading = false
        activeBackendLabel = "—"
        loadedModelPath = null
        loadedBackendPref = null
        val detail = lastFailure?.message?.take(180)?.takeIf { it.isNotBlank() } ?: "Unknown initialization error"
        val hint = if (backendPref == "gpu") " Try switching Backend to Auto or CPU." else ""
        val msg = "Failed to load model: $detail.$hint"
        lastError = msg
        post { callback?.onError(msg) }
    }

    fun generate(action: String, inputText: String, callback: GenerateCallback) {
        val trimmed = inputText.trim()
        if (trimmed.isEmpty()) {
            post { callback.onError("Type or select some text first.") }
            return
        }
        val clipped = if (trimmed.length > MAX_INPUT_CHARS) trimmed.substring(0, MAX_INPUT_CHARS) else trimmed

        if (!hasImportedModel()) {
            post { callback.onError("No .litertlm model imported. Open App → AI tab to import one.") }
            return
        }

        mainHandler.removeCallbacks(idleUnloadRunnable)
        val gen = requestGen.incrementAndGet()

        val startTask = Runnable {
            executor.execute {
                if (gen != requestGen.get()) return@execute
                val startNow = Runnable {
                    if (gen != requestGen.get()) return@Runnable
                    beginGenerationLocked(gen, action, clipped, callback)
                }
                if (!ready || engine == null) {
                    val modelFile = getImportedModelFile()
                    if (modelFile == null) {
                        post { callback.onError("Model file is missing. Please re-import it.") }
                        return@execute
                    }
                    post { callback.onStatus("Loading ${getImportedModelDisplayName()}…") }
                    performLoadLocked(
                        modelFile.absolutePath,
                        modelFile.name,
                        prefs.aiBackend.lowercase(Locale.ROOT),
                        object : LoadCallback {
                            override fun onSuccess(backendLabel: String) {
                                executor.execute {
                                    if (gen == requestGen.get()) {
                                        beginGenerationLocked(gen, action, clipped, callback)
                                    }
                                }
                            }
                            override fun onError(message: String) {
                                if (gen == requestGen.get()) {
                                    callback.onError(message)
                                }
                            }
                        }
                    )
                } else {
                    startNow.run()
                }
            }
        }

        executor.execute {
            if (streaming) {
                try {
                    conversation?.cancelProcess()
                } catch (t: Throwable) {
                    Log.w(TAG, "cancelProcess before new generate failed", t)
                }
                pendingAfterStream = startTask
                mainHandler.removeCallbacks(cancelTimeoutRunnable)
                mainHandler.postDelayed(cancelTimeoutRunnable, CANCEL_TIMEOUT_MS)
            } else {
                startTask.run()
            }
        }
    }

    private fun beginGenerationLocked(
        gen: Int,
        action: String,
        inputText: String,
        callback: GenerateCallback
    ) {
        val currentEngine = engine
        if (currentEngine == null || !ready) {
            post { callback.onError("Model is not loaded yet.") }
            return
        }

        // Fresh conversation per writing edit avoids context bleed between unrelated messages.
        closeConversationLocked()

        val sysPrompt = systemInstructionFor(action)
        val userPrompt = userPromptFor(action, inputText)

        val conv = try {
            val topK = when (action) {
                "fix", "hinglish", "summarize", "translate", "bullets" -> 16
                else -> 36
            }
            currentEngine.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(sysPrompt),
                    samplerConfig = SamplerConfig(
                        topK = topK,
                        topP = 0.9,
                        temperature = temperatureFor(action)
                    )
                )
            )
        } catch (t: Throwable) {
            Log.e(TAG, "createConversation failed", t)
            val msg = "Could not start AI session: ${t.message ?: "unknown error"}"
            lastError = msg
            post { callback.onError(msg) }
            return
        }

        conversation = conv
        streaming = true
        lastError = ""
        val rawBuf = StringBuilder()
        val finished = AtomicBoolean(false)

        post { callback.onStatus("Writing on $activeBackendLabel…") }

        try {
            conv.sendMessageAsync(userPrompt, object : MessageCallback {
                override fun onMessage(message: Message) {
                    if (gen != requestGen.get()) return
                    val chunk = message.toString()
                    if (chunk.isEmpty()) return
                    rawBuf.append(chunk)
                    val cleaned = cleanModelOutput(rawBuf.toString(), partial = true)
                    post {
                        if (gen == requestGen.get()) callback.onPartial(cleaned)
                    }
                }

                override fun onDone() {
                    if (!finished.compareAndSet(false, true)) return
                    mainHandler.removeCallbacks(cancelTimeoutRunnable)
                    val wasCurrent = (gen == requestGen.get())
                    val finalClean = cleanModelOutput(rawBuf.toString(), partial = false)
                    executor.execute {
                        streaming = false
                        closeConversationLocked()
                        val hadPending = (pendingAfterStream != null)
                        runPendingAfterStream()
                        if (!hadPending) scheduleIdleUnload()
                        post {
                            if (wasCurrent) {
                                if (finalClean.isEmpty()) {
                                    callback.onError("Model returned an empty response.")
                                } else {
                                    callback.onComplete(finalClean)
                                }
                            } else {
                                callback.onCancelled()
                            }
                        }
                    }
                }

                override fun onError(throwable: Throwable) {
                    if (!finished.compareAndSet(false, true)) return
                    mainHandler.removeCallbacks(cancelTimeoutRunnable)
                    val wasCurrent = (gen == requestGen.get())
                    Log.w(TAG, "LiteRT-LM generation error", throwable)
                    executor.execute {
                        streaming = false
                        closeConversationLocked()
                        val hadPending = (pendingAfterStream != null)
                        runPendingAfterStream()
                        if (!hadPending) scheduleIdleUnload()
                        val msg = throwable.message?.take(180) ?: "Generation failed"
                        if (wasCurrent) lastError = msg
                        post {
                            if (wasCurrent) callback.onError(msg) else callback.onCancelled()
                        }
                    }
                }
            })
        } catch (t: Throwable) {
            if (finished.compareAndSet(false, true)) {
                streaming = false
                closeConversationLocked()
                scheduleIdleUnload()
                val msg = "Generation could not start: ${t.message ?: "unknown error"}"
                lastError = msg
                post { callback.onError(msg) }
            }
        }
    }

    fun cancel() {
        requestGen.incrementAndGet()
        executor.execute {
            if (streaming) {
                try {
                    conversation?.cancelProcess()
                } catch (t: Throwable) {
                    Log.w(TAG, "cancelProcess failed", t)
                }
                mainHandler.removeCallbacks(cancelTimeoutRunnable)
                mainHandler.postDelayed(cancelTimeoutRunnable, CANCEL_TIMEOUT_MS)
            }
        }
    }

    fun unload() {
        mainHandler.removeCallbacks(idleUnloadRunnable)
        requestGen.incrementAndGet()
        executor.execute {
            if (streaming) {
                try {
                    conversation?.cancelProcess()
                } catch (t: Throwable) {
                    Log.w(TAG, "cancelProcess during unload failed", t)
                }
                pendingAfterStream = Runnable {
                    closeConversationLocked()
                    closeEngineLocked()
                    activeBackendLabel = "—"
                }
                mainHandler.removeCallbacks(cancelTimeoutRunnable)
                mainHandler.postDelayed(cancelTimeoutRunnable, CANCEL_TIMEOUT_MS)
            } else {
                closeConversationLocked()
                closeEngineLocked()
                activeBackendLabel = "—"
            }
        }
    }

    fun unloadIfIdle() {
        if (!loading && !streaming && !importing && ready) {
            unload()
        }
    }

    private fun unloadAndAwait(timeoutMs: Long) {
        val latch = CountDownLatch(1)
        mainHandler.removeCallbacks(idleUnloadRunnable)
        requestGen.incrementAndGet()
        executor.execute {
            if (streaming) {
                try {
                    conversation?.cancelProcess()
                } catch (t: Throwable) {
                    Log.w(TAG, "cancelProcess during unloadAndAwait failed", t)
                }
                pendingAfterStream = Runnable {
                    closeConversationLocked()
                    closeEngineLocked()
                    activeBackendLabel = "—"
                    latch.countDown()
                }
                mainHandler.removeCallbacks(cancelTimeoutRunnable)
                mainHandler.postDelayed(cancelTimeoutRunnable, CANCEL_TIMEOUT_MS)
            } else {
                closeConversationLocked()
                closeEngineLocked()
                activeBackendLabel = "—"
                latch.countDown()
            }
        }
        try {
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {}
    }

    fun deleteModel(onDone: Runnable?) {
        mainHandler.removeCallbacks(idleUnloadRunnable)
        requestGen.incrementAndGet()
        val finishDelete = Runnable {
            try {
                val modelsDir = File(appContext.filesDir, MODELS_DIR)
                if (modelsDir.exists()) {
                    modelsDir.listFiles()?.forEach { f ->
                        try { f.delete() } catch (_: Throwable) {}
                    }
                }
                val oldPath = prefs.aiModelPath
                if (!oldPath.isNullOrEmpty()) {
                    try { File(oldPath).delete() } catch (_: Throwable) {}
                    val cacheDir = File(appContext.cacheDir, "litertlm_${oldPath.hashCode().toUInt().toString(16)}")
                    deleteRecursive(cacheDir)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Error deleting model files", t)
            }
            prefs.clearAiModel()
            loadedModelName = ""
            activeBackendLabel = "—"
            lastError = ""
            post { onDone?.run() }
        }

        executor.execute {
            if (streaming) {
                try {
                    conversation?.cancelProcess()
                } catch (_: Throwable) {}
                pendingAfterStream = Runnable {
                    closeConversationLocked()
                    closeEngineLocked()
                    finishDelete.run()
                }
                mainHandler.removeCallbacks(cancelTimeoutRunnable)
                mainHandler.postDelayed(cancelTimeoutRunnable, CANCEL_TIMEOUT_MS)
            } else {
                closeConversationLocked()
                closeEngineLocked()
                finishDelete.run()
            }
        }
    }

    fun cancelImport() {
        cancelImportFlag.set(true)
    }

    fun importModelFromUri(uri: Uri, callback: ImportCallback) {
        if (importing) {
            post { callback.onError("Another download or import is already running.") }
            return
        }
        cancelImportFlag.set(false)
        importing = true
        downloading = false
        activeDownloadModelId = ""
        lastProgressBytes = 0L
        lastProgressTotal = -1L
        lastProgressPct = -1
        activeImportListener = callback
        mainHandler.removeCallbacks(idleUnloadRunnable)

        importExecutor.execute {
            var tempFile: File? = null
            try {
                val cr = appContext.contentResolver
                var displayName = "model.litertlm"
                var totalSize = -1L

                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0 && !c.isNull(nameIdx)) {
                            displayName = c.getString(nameIdx) ?: displayName
                        }
                        val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                            totalSize = c.getLong(sizeIdx)
                        }
                    }
                }

                if (!displayName.lowercase(Locale.ROOT).endsWith(".litertlm")) {
                    throw IllegalArgumentException("Please select a .litertlm model file.")
                }

                val modelsDir = File(appContext.filesDir, MODELS_DIR)
                if (!modelsDir.exists() && !modelsDir.mkdirs()) {
                    throw IllegalStateException("Could not create app models folder.")
                }

                // Check free internal storage before copying multi-GB files.
                val stat = StatFs(modelsDir.absolutePath)
                val freeBytes = stat.availableBytes
                if (totalSize > 0L && freeBytes < totalSize + 64L * 1024L * 1024L) {
                    val needMb = (totalSize / (1024L * 1024L)) + 64L
                    val haveMb = freeBytes / (1024L * 1024L)
                    throw IllegalStateException("Not enough storage (need ~${needMb} MB free, have ${haveMb} MB).")
                }

                tempFile = File(modelsDir, "importing.tmp")
                if (tempFile.exists()) tempFile.delete()

                val input = cr.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot open the selected file.")

                var copied = 0L
                var lastReportMs = 0L
                var lastPct = -1
                val buf = ByteArray(512 * 1024)

                input.use { ins ->
                    FileOutputStream(tempFile).use { outs ->
                        while (true) {
                            if (cancelImportFlag.get()) {
                                throw InterruptedException("Import cancelled")
                            }
                            val n = ins.read(buf)
                            if (n < 0) break
                            outs.write(buf, 0, n)
                            copied += n
                            val now = System.currentTimeMillis()
                            val pct = if (totalSize > 0L) ((copied * 100L) / totalSize).toInt().coerceIn(0, 100) else -1
                            if (now - lastReportMs >= 120L || pct != lastPct) {
                                lastReportMs = now
                                lastPct = pct
                                lastProgressBytes = copied
                                lastProgressTotal = totalSize
                                lastProgressPct = pct
                                val cSnap = copied
                                val tSnap = totalSize
                                post { activeImportListener?.onProgress(cSnap, tSnap, pct) }
                            }
                        }
                        outs.fd.sync()
                    }
                }

                if (copied < 1024L) {
                    throw IllegalStateException("Selected file is empty or unreadable.")
                }

                val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
                val destFile = File(modelsDir, if (safeName.isEmpty()) "model.litertlm" else safeName)

                // Unload existing engine cleanly before swapping files on disk so mmap isn't raced.
                unloadAndAwait(4000L)
                // Remove old imported models and partial downloads to avoid doubling multi-GB disk usage.
                modelsDir.listFiles()?.forEach { f ->
                    if (f.absolutePath != tempFile?.absolutePath && f.absolutePath != destFile.absolutePath) {
                        try { f.delete() } catch (_: Throwable) {}
                    }
                }
                if (destFile.exists()) destFile.delete()
                if (!tempFile.renameTo(destFile)) {
                    throw IllegalStateException("Failed to finalize imported model file.")
                }
                tempFile = null

                prefs.aiModelPath = destFile.absolutePath
                prefs.aiModelName = displayName
                prefs.aiModelSizeBytes = copied
                loadedModelName = displayName
                importing = false
                downloading = false
                activeDownloadModelId = ""
                lastError = ""
                val finalPath = destFile.absolutePath
                val finalName = displayName
                val finalSize = copied
                post {
                    activeImportListener?.onComplete(finalPath, finalName, finalSize)
                    activeImportListener = null
                }
            } catch (_: InterruptedException) {
                tempFile?.delete()
                importing = false
                downloading = false
                activeDownloadModelId = ""
                post {
                    activeImportListener?.onCancelled()
                    activeImportListener = null
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Model import failed", t)
                tempFile?.delete()
                importing = false
                downloading = false
                activeDownloadModelId = ""
                val msg = t.message?.take(200) ?: "Could not import .litertlm file."
                lastError = msg
                post {
                    activeImportListener?.onError(msg)
                    activeImportListener = null
                }
            }
        }
    }

    /**
     * Resumable one-tap HTTPS downloader for ungated LiteRT-LM models hosted on Hugging Face.
     * Supports HTTP 301/302/303/307/308 redirects (HTTPS-only) and Range resume on partial files.
     */
    fun downloadModel(model: CatalogModel, callback: ImportCallback) {
        if (model.gated || model.downloadUrl.isBlank()) {
            post { callback.onError("This model requires signing in on Hugging Face and importing manually.") }
            return
        }
        if (importing) {
            post { callback.onError("Another download or import is already running.") }
            return
        }
        cancelImportFlag.set(false)
        importing = true
        downloading = true
        activeDownloadModelId = model.id
        lastError = ""
        lastProgressBytes = hasPartialDownload(model.id)
        lastProgressTotal = model.approxBytes
        lastProgressPct = if (model.approxBytes > 0L) {
            ((lastProgressBytes * 100L) / model.approxBytes).toInt().coerceIn(0, 99)
        } else -1
        activeImportListener = callback
        mainHandler.removeCallbacks(idleUnloadRunnable)

        importExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                val modelsDir = File(appContext.filesDir, MODELS_DIR)
                if (!modelsDir.exists() && !modelsDir.mkdirs()) {
                    throw IllegalStateException("Could not create app models folder.")
                }

                val partFile = File(modelsDir, "dl_${model.id}.part")
                var existingBytes = if (partFile.exists() && partFile.isFile) partFile.length() else 0L
                if (existingBytes < 0L) existingBytes = 0L

                var retriedRange = false
                var totalSize = -1L
                var hasServerLength = false
                var append = false

                while (true) {
                    if (cancelImportFlag.get()) throw InterruptedException("Download cancelled")
                    conn = openHttpsWithRedirects(model.downloadUrl, existingBytes)
                    val code = conn.responseCode

                    if (code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L) {
                        val contentRange = conn.getHeaderField("Content-Range") ?: ""
                        if (contentRange.startsWith("bytes $existingBytes-")) {
                            append = true
                            val slashIdx = contentRange.indexOf('/')
                            val parsedTotal = if (slashIdx >= 0) {
                                contentRange.substring(slashIdx + 1).trim().toLongOrNull() ?: -1L
                            } else -1L
                            if (parsedTotal > 0L) {
                                totalSize = parsedTotal
                                hasServerLength = true
                            } else {
                                val rem = conn.contentLengthLong
                                if (rem > 0L) {
                                    totalSize = existingBytes + rem
                                    hasServerLength = true
                                } else {
                                    totalSize = model.approxBytes
                                    hasServerLength = false
                                }
                            }
                            break
                        } else {
                            // Unexpected range offset: restart cleanly from byte 0.
                            conn.disconnect()
                            conn = null
                            if (partFile.exists()) partFile.delete()
                            existingBytes = 0L
                            retriedRange = true
                            continue
                        }
                    } else if (code == HttpURLConnection.HTTP_OK) {
                        append = false
                        existingBytes = 0L
                        val len = conn.contentLengthLong
                        if (len > 0L) {
                            totalSize = len
                            hasServerLength = true
                        } else {
                            totalSize = model.approxBytes
                            hasServerLength = false
                        }
                        break
                    } else if (code == 416 && !retriedRange) {
                        // Partial file no longer aligns with remote asset; restart once.
                        conn.disconnect()
                        conn = null
                        if (partFile.exists()) partFile.delete()
                        existingBytes = 0L
                        retriedRange = true
                        continue
                    } else if (code == 401 || code == 403) {
                        throw IllegalStateException("Access denied (HTTP $code). This model may require Hugging Face login.")
                    } else {
                        throw IllegalStateException("Download server returned HTTP $code.")
                    }
                }

                // Check free internal storage for the remaining bytes + 64 MB buffer.
                val remainBytes = if (totalSize > existingBytes) (totalSize - existingBytes) else model.approxBytes
                val freeBytes = StatFs(modelsDir.absolutePath).availableBytes
                if (remainBytes > 0L && freeBytes < remainBytes + 64L * 1024L * 1024L) {
                    val needMb = (remainBytes / (1024L * 1024L)) + 64L
                    val haveMb = freeBytes / (1024L * 1024L)
                    throw IllegalStateException("Not enough storage (need ~${needMb} MB free, have ${haveMb} MB).")
                }

                val activeConn = conn ?: throw IllegalStateException("Connection failed.")
                var downloaded = existingBytes
                var lastReportMs = 0L
                var lastPct = -1
                val buf = ByteArray(256 * 1024)

                activeConn.inputStream.use { ins ->
                    FileOutputStream(partFile, append).use { outs ->
                        while (true) {
                            if (cancelImportFlag.get()) {
                                outs.fd.sync()
                                throw InterruptedException("Download paused")
                            }
                            val n = ins.read(buf)
                            if (n < 0) break
                            outs.write(buf, 0, n)
                            downloaded += n
                            val now = System.currentTimeMillis()
                            val pct = if (totalSize > 0L) ((downloaded * 100L) / totalSize).toInt().coerceIn(0, 100) else -1
                            if (now - lastReportMs >= 150L || pct != lastPct) {
                                lastReportMs = now
                                lastPct = pct
                                lastProgressBytes = downloaded
                                lastProgressTotal = totalSize
                                lastProgressPct = pct
                                val dSnap = downloaded
                                val tSnap = totalSize
                                post { activeImportListener?.onProgress(dSnap, tSnap, pct) }
                            }
                        }
                        outs.fd.sync()
                    }
                }

                if (downloaded < 1024L) {
                    throw IllegalStateException("Downloaded file is empty or corrupted.")
                }
                if (hasServerLength && totalSize > 0L && downloaded < totalSize) {
                    throw IllegalStateException("Download interrupted (${formatBytes(downloaded)} / ${formatBytes(totalSize)}). Tap Resume to finish.")
                }

                val safeName = model.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
                val destFile = File(modelsDir, if (safeName.isEmpty()) "model.litertlm" else safeName)

                // Unload existing engine cleanly before swapping files on disk so mmap isn't raced.
                unloadAndAwait(4000L)
                // Remove old models and any other partial downloads so storage doesn't multiply.
                modelsDir.listFiles()?.forEach { f ->
                    if (f.absolutePath != partFile.absolutePath && f.absolutePath != destFile.absolutePath) {
                        try { f.delete() } catch (_: Throwable) {}
                    }
                }
                if (destFile.exists()) destFile.delete()
                if (!partFile.renameTo(destFile)) {
                    throw IllegalStateException("Failed to finalize downloaded model file.")
                }

                prefs.aiModelPath = destFile.absolutePath
                prefs.aiModelName = model.name
                prefs.aiModelSizeBytes = downloaded
                loadedModelName = model.name
                importing = false
                downloading = false
                activeDownloadModelId = ""
                lastError = ""
                val finalPath = destFile.absolutePath
                val finalName = model.name
                val finalSize = downloaded
                post {
                    activeImportListener?.onComplete(finalPath, finalName, finalSize)
                    activeImportListener = null
                }
            } catch (_: InterruptedException) {
                // Keep .part file so user can resume cleanly next tap.
                importing = false
                downloading = false
                activeDownloadModelId = ""
                post {
                    activeImportListener?.onCancelled()
                    activeImportListener = null
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Model download failed", t)
                importing = false
                downloading = false
                activeDownloadModelId = ""
                val msg = t.message?.take(220) ?: "Could not download model."
                lastError = msg
                post {
                    activeImportListener?.onError(msg)
                    activeImportListener = null
                }
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
            }
        }
    }

    private fun openHttpsWithRedirects(initialUrl: String, rangeStart: Long): HttpURLConnection {
        var current = initialUrl
        for (hop in 0..8) {
            val url = URL(current)
            if (!url.protocol.equals("https", ignoreCase = true)) {
                throw SecurityException("Refused non-HTTPS redirect.")
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "TypewriterKeyboard-Android/2.7.0")
                setRequestProperty("Accept", "*/*")
                if (rangeStart > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStart-")
                }
            }
            conn.connect()
            val code = conn.responseCode
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) {
                    throw IllegalStateException("Redirect missing Location header.")
                }
                current = URL(url, loc).toString()
                continue
            }
            return conn
        }
        throw IllegalStateException("Too many redirects while contacting Hugging Face.")
    }

    private fun runPendingAfterStream() {
        val next = pendingAfterStream
        pendingAfterStream = null
        next?.run()
    }

    private fun closeConversationLocked() {
        val conv = conversation
        conversation = null
        if (conv != null) {
            try {
                conv.close()
            } catch (t: Throwable) {
                Log.w(TAG, "conversation.close() ignored", t)
            }
        }
    }

    private fun closeEngineLocked() {
        ready = false
        val eng = engine
        engine = null
        loadedModelPath = null
        loadedBackendPref = null
        if (eng != null) {
            try {
                eng.close()
            } catch (t: Throwable) {
                Log.w(TAG, "engine.close() ignored", t)
            }
        }
    }

    private fun scheduleIdleUnload() {
        mainHandler.removeCallbacks(idleUnloadRunnable)
        val delayMs = prefs.aiIdleUnloadSec * 1000L
        mainHandler.postDelayed(idleUnloadRunnable, delayMs)
    }

    private fun post(block: () -> Unit) {
        mainHandler.post(block)
    }

    private fun deleteRecursive(f: File) {
        if (!f.exists()) return
        if (f.isDirectory) {
            f.listFiles()?.forEach { deleteRecursive(it) }
        }
        try { f.delete() } catch (_: Throwable) {}
    }

    private fun temperatureFor(action: String): Double {
        return when (action) {
            "fix" -> 0.12
            "hinglish" -> 0.22
            "translate" -> 0.18
            "summarize" -> 0.2
            "bullets" -> 0.22
            "simplify" -> 0.28
            "professional" -> 0.35
            "friendly" -> 0.5
            "reply" -> 0.45
            "expand" -> 0.5
            "complete" -> 0.55
            else -> 0.4
        }
    }

    private fun profileModifier(): String {
        return when (prefs.aiProfile.lowercase(Locale.ROOT)) {
            "concise" -> " Keep the result as short and crisp as possible without losing key facts."
            "detailed" -> " Make the result thorough, well-structured, and clear."
            "polite" -> " Use respectful, courteous, warm phrasing."
            "direct" -> " Be straightforward, confident, and free of fluff."
            else -> ""
        }
    }

    private fun systemInstructionFor(action: String): String {
        val common = "Return ONLY the resulting text with no quotes, no preamble (never say 'Sure' or 'Here is'), no explanation, and no markdown code fences."
        val prof = profileModifier()
        val core = when (action) {
            "fix" -> "You are an offline keyboard proofreader. Fix ALL spelling, grammar, article (a/an/the), verb-tense, contraction, and punctuation mistakes while strictly preserving the original meaning, language, and intent."
            "rewrite" -> "You are an offline keyboard writing assistant. Rewrite the text clearly, smoothly, and naturally while keeping its original meaning and language."
            "professional" -> "You are an offline keyboard writing assistant. Rewrite the text in a polished, clear, professional tone suitable for work messages or emails."
            "friendly" -> "You are an offline keyboard writing assistant. Rewrite the text in a warm, natural, friendly tone without overdoing emojis."
            "reply" -> "You are an offline keyboard writing assistant. Draft ONE natural, helpful, ready-to-send reply to the provided message in the same language (English, Hindi, or Roman Hinglish)."
            "expand" -> "You are an offline keyboard writing assistant. Expand the brief notes or rough draft into a clear, well-written, ready-to-send message in the same language."
            "translate" -> "You are an offline translator. If the input is in Roman Hinglish or Hindi, translate it into natural clear English. If the input is in English, translate it into natural Roman Hinglish (Hindi+English mix in Latin letters)."
            "simplify" -> "You are an offline keyboard writing assistant. Simplify the text into clear, plain, easy-to-read words while keeping the original meaning and language."
            "complete" -> "You are an offline keyboard writing assistant. Naturally continue and complete the user's partial sentence or message in the same language and tone. Output the completed full text seamlessly."
            "bullets" -> "You are an offline keyboard writing assistant. Format the text into short, crisp bullet points starting each line with '• ' while preserving key details."
            "hinglish" -> "You are an offline keyboard writing assistant fluent in Roman Hinglish (Hindi + English mix written in Latin letters). Fix ALL spelling, grammar, punctuation, and flow while keeping it strictly in natural Roman Hinglish (do NOT convert to Devanagari or pure English)."
            "summarize" -> "You are an offline keyboard writing assistant. Summarize the text briefly in 1 to 2 crisp sentences."
            "custom" -> "You are an offline keyboard writing assistant. Follow the user's instruction accurately on the provided text."
            else -> "You are an offline keyboard writing assistant. Improve the text clearly and naturally."
        }
        return "$core$prof $common"
    }

    private fun userPromptFor(action: String, text: String): String {
        return when (action) {
            "fix" -> "Proofread and fix spelling, grammar, and punctuation:\n$text"
            "rewrite" -> "Rewrite cleanly:\n$text"
            "professional" -> "Make professional:\n$text"
            "friendly" -> "Make friendly:\n$text"
            "reply" -> "Write a natural reply to:\n$text"
            "expand" -> "Expand into a polished message:\n$text"
            "translate" -> "Translate:\n$text"
            "simplify" -> "Simplify this text:\n$text"
            "complete" -> "Complete this text naturally:\n$text"
            "bullets" -> "Turn into crisp bullet points:\n$text"
            "hinglish" -> "Fix and polish this Hinglish text:\n$text"
            "summarize" -> "Summarize concisely:\n$text"
            "custom" -> text
            else -> text
        }
    }

    private fun cleanModelOutput(raw: String, partial: Boolean): String {
        var s = raw
        // Strip reasoning blocks (e.g., Qwen3 <think>...</think> or Gemma <thought>...</thought>).
        s = s.replace(THINK_CLOSED_REGEX, "")
        if (partial) {
            val openIdx = s.indexOf("<think>", ignoreCase = true)
            val openThought = s.indexOf("<thought>", ignoreCase = true)
            val cut = listOf(openIdx, openThought).filter { it >= 0 }.minOrNull()
            if (cut != null) s = s.substring(0, cut)
        } else {
            s = s.replace(Regex("<(think|thought)>[\\s\\S]*$", RegexOption.IGNORE_CASE), "")
        }
        s = s.trim()
        // Strip chatty lead-in preambles emitted by small instruction-tuned models.
        val strippedPreamble = s.replaceFirst(PREAMBLE_REGEX, "").trim()
        if (strippedPreamble.isNotEmpty()) s = strippedPreamble

        if (!partial) {
            if (s.startsWith("```") && s.endsWith("```") && s.length >= 6) {
                s = s.removePrefix("```").removeSuffix("```").trim()
                val firstNl = s.indexOf('\n')
                if (firstNl in 1..12 && s.substring(0, firstNl).matches(Regex("[a-zA-Z]+"))) {
                    s = s.substring(firstNl + 1).trim()
                }
            }
            if (s.length >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
                s = s.substring(1, s.length - 1).trim()
            }
        }
        return s
    }

    companion object {
        private const val TAG = "LocalAiEngine"
        private const val MODELS_DIR = "models"
        private const val MAX_INPUT_CHARS = 1600
        private const val CANCEL_TIMEOUT_MS = 2500L
        private val THINK_CLOSED_REGEX = Regex("<(think|thought)>[\\s\\S]*?</(think|thought)>", RegexOption.IGNORE_CASE)
        private val PREAMBLE_REGEX = Regex(
            "^(?:(?:sure|okay|ok|certainly|of course)[,!.\\s]*)?(?:here(?:'s| is)\\s+(?:the\\s+)?(?:corrected|fixed|rewritten|polished|simplified|translated|expanded|professional|friendly|updated|revised|summarized|completed)?\\s*(?:text|version|message|reply|response|summary|hinglish|output)?|corrected|fixed|rewritten|polished|reply|translation|summary)\\s*:\\s*(?:\\n+)?",
            RegexOption.IGNORE_CASE
        )

        @JvmField
        val MODEL_CATALOG: List<CatalogModel> = listOf(
            CatalogModel(
                id = "gemma-4-e2b-it",
                name = "Gemma 4 E2B IT",
                badge = "Recommended · Best Quality",
                sizeLabel = "2.48 GB",
                approxBytes = 2_662_879_724L,
                fileName = "gemma-4-E2B-it.litertlm",
                downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
                pageUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm",
                gated = false,
                description = "Apache 2.0 · CPU & GPU · Strong English & Hinglish, 8+ GB RAM recommended."
            ),
            CatalogModel(
                id = "qwen3-0.6b-int4",
                name = "Qwen3 0.6B (INT4)",
                badge = "Fast & Light",
                sizeLabel = "345 MB",
                approxBytes = 344_671_744L,
                fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
                downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
                pageUrl = "https://huggingface.co/litert-community/Qwen3-0.6B",
                gated = false,
                description = "Apache 2.0 · GPU & CPU (LiteRT-LM 0.19+) · Quickest download & low RAM."
            ),
            CatalogModel(
                id = "qwen3-0.6b-int8",
                name = "Qwen3 0.6B (INT8)",
                badge = "Balanced · 4K",
                sizeLabel = "614 MB",
                approxBytes = 613_722_264L,
                fileName = "Qwen3-0.6B.litertlm",
                downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
                pageUrl = "https://huggingface.co/litert-community/Qwen3-0.6B",
                gated = false,
                description = "Apache 2.0 · CPU & GPU · Sharper precision than INT4, mid RAM."
            ),
            CatalogModel(
                id = "gemma-3-270m-it",
                name = "Gemma 3 270M IT",
                badge = "HF Login Required",
                sizeLabel = "~304 MB",
                approxBytes = 318_767_104L,
                fileName = "gemma3-270m-it-q8.litertlm",
                downloadUrl = "",
                pageUrl = "https://huggingface.co/litert-community/gemma-3-270m-it",
                gated = true,
                description = "Gated Gemma license · Accept terms on Hugging Face, download, then Import below."
            )
        )

        @Volatile
        private var INSTANCE: LocalAiEngine? = null

        @JvmStatic
        fun getInstance(context: Context): LocalAiEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalAiEngine(context.applicationContext).also { INSTANCE = it }
            }
        }

        @JvmStatic
        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val gb = bytes / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) {
                String.format(Locale.US, "%.2f GB", gb)
            } else {
                val mb = bytes / (1024.0 * 1024.0)
                String.format(Locale.US, "%.0f MB", mb)
            }
        }
    }
}
