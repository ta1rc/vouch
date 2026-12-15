package app.vouch.feature.mentor

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A model the mentor can run, smallest first. */
enum class MentorModel(val label: String, val file: String, val url: String, val sizeMb: Int) {
    Gemma4(
        "Gemma 4 E2B", "gemma-4-E2B-it.litertlm",
        "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm", 2482,
    ),
    Qwen3(
        "Qwen3 0.6B", "qwen3-0.6b-int4.litertlm",
        "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm", 343,
    ),
}

sealed interface MentorState {
    data object Missing : MentorState
    data class Downloading(val progress: Float) : MentorState
    data object Loading : MentorState
    data class Ready(val model: MentorModel, val backend: String, val loadSeconds: Float) : MentorState
    data class Failed(val reason: String) : MentorState
}

/** One streamed piece of a reply, with running speed. */
data class Chunk(val text: String, val tokensPerSecond: Float?)

/**
 * Runs a small language model entirely on the phone. Loaded once, kept warm,
 * and shared by the coach line on Today and the mentor chat.
 */
@OptIn(com.google.ai.edge.litertlm.ExperimentalApi::class)
class MentorEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val _state = MutableStateFlow<MentorState>(MentorState.Missing)
    val state: StateFlow<MentorState> = _state.asStateFlow()

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    private val modelsDir: File get() = File(context.getExternalFilesDir(null), "models").apply { mkdirs() }

    /** The best model already on the phone, if any. */
    fun installedModel(): MentorModel? {
        val installed = MentorModel.entries.filter { File(modelsDir, it.file).length() > it.sizeMb * 900_000L }
        val pick = prefer().firstOrNull()?.let { want -> installed.firstOrNull { it.name.equals(want, true) } }
        return pick ?: installed.firstOrNull()
    }

    /** Optional "Qwen3 CPU" style override in models/prefer, for benchmarking on a device. */
    private fun prefer(): List<String> = File(modelsDir, "prefer").takeIf { it.exists() }?.readText()?.trim()?.split(Regex("\\s+")) ?: emptyList()

    /** Load whatever is installed. Safe to call repeatedly. */
    fun warmUp() {
        if (_state.value is MentorState.Ready || _state.value is MentorState.Loading || _state.value is MentorState.Downloading) return
        val model = installedModel() ?: run { _state.value = MentorState.Missing; return }
        scope.launch { load(model) }
    }

    /** Download a model over the network, then load it. */
    fun download(model: MentorModel) {
        if (_state.value is MentorState.Downloading) return
        scope.launch {
            val target = File(modelsDir, model.file)
            val part = File(modelsDir, model.file + ".part")
            try {
                _state.value = MentorState.Downloading(0f)
                val conn = (URL(model.url).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    if (part.exists()) setRequestProperty("Range", "bytes=${part.length()}-")
                }
                val resumed = conn.responseCode == 206
                val total = (if (resumed) part.length() else 0L) + conn.contentLengthLong
                conn.inputStream.use { input ->
                    java.io.FileOutputStream(part, resumed).use { out ->
                        val buf = ByteArray(1 shl 16)
                        var done = if (resumed) part.length() else 0L
                        var lastTick = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val now = SystemClock.uptimeMillis()
                            if (now - lastTick > 250) {
                                _state.value = MentorState.Downloading(if (total > 0) done / total.toFloat() else 0f)
                                lastTick = now
                            }
                        }
                    }
                }
                part.renameTo(target)
                load(model)
            } catch (e: Exception) {
                Log.w(TAG, "Download failed", e)
                _state.value = MentorState.Failed("Download stopped. Check your connection and try again.")
            }
        }
    }

    private suspend fun load(model: MentorModel) = lock.withLock {
        if (_state.value is MentorState.Ready) return@withLock
        _state.value = MentorState.Loading
        val path = File(modelsDir, model.file).absolutePath
        val start = SystemClock.uptimeMillis()
        // On a Snapdragon 865 the CPU decodes faster than the GPU (14 vs 11 tok/s); override via models/prefer.
        val backends = listOf("CPU" to Backend.CPU(4, null), "GPU" to Backend.GPU())
            .sortedBy { if (prefer().getOrNull(1).equals(it.first, true)) 0 else 1 }
        for ((name, backend) in backends) {
            try {
                val e = Engine(EngineConfig(path, backend, null, null, 1024, null, context.cacheDir.absolutePath))
                e.initialize()
                engine = e
                val secs = (SystemClock.uptimeMillis() - start) / 1000f
                Log.i(TAG, "${model.label} ready on $name in ${secs}s")
                _state.value = MentorState.Ready(model, name, secs)
                return@withLock
            } catch (t: Throwable) {
                Log.w(TAG, "${model.label} failed on $name: ${t.message}")
            }
        }
        _state.value = MentorState.Failed("This phone couldn't load the model.")
    }

    /** Start a fresh conversation grounded in today's data. */
    fun newConversation(dayContext: String) {
        val e = engine ?: return
        conversation?.close()
        conversation = e.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(MentorPrompts.system(dayContext)),
                samplerConfig = SamplerConfig(40, 0.95, 0.6, 7),
                maxOutputToken = 220,
                thinkingConfig = ThinkingConfig(false),
            ),
        )
    }

    /** Stream a reply. Starts a conversation if there isn't one. */
    fun ask(message: String, dayContext: String): Flow<Chunk> = flow {
        if (conversation == null) newConversation(dayContext)
        val convo = conversation ?: error("Mentor isn't ready")
        val start = SystemClock.uptimeMillis()
        var firstAt = 0L
        var pieces = 0
        convo.sendMessageAsync(MentorPrompts.user(message)).collect { msg ->
            val text = msg.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
            if (text.isEmpty()) return@collect
            if (firstAt == 0L) firstAt = SystemClock.uptimeMillis()
            pieces++
            emit(Chunk(text, null))
        }
        val bench = runCatching { convo.getBenchmarkInfo() }.getOrNull()
        val tps = bench?.lastDecodeTokensPerSecond?.toFloat()?.takeIf { it > 0 }
            ?: (pieces / ((SystemClock.uptimeMillis() - firstAt) / 1000f).coerceAtLeast(0.1f))
        emit(Chunk("", tps))
        Log.i(TAG, "Reply in ${SystemClock.uptimeMillis() - start}ms, first token ${firstAt - start}ms, $pieces chunks, " +
            "decode ${bench?.lastDecodeTokensPerSecond} tok/s (${bench?.lastDecodeTokenCount}), prefill ${bench?.lastPrefillTokensPerSecond} tok/s (${bench?.lastPrefillTokenCount})")
        Log.d(TAG, "Context:\n$dayContext")
    }.flowOn(Dispatchers.IO)

    fun stop() = conversation?.cancelProcess()

    companion object { private const val TAG = "Mentor" }
}
