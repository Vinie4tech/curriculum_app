package com.vinie.curriculo.core.data

import android.content.Context
import com.vinie.curriculo.core.model.Caminho
import com.vinie.curriculo.core.model.JsonCurriculo
import com.vinie.curriculo.core.model.json
import com.vinie.curriculo.core.model.lista
import com.vinie.curriculo.core.model.objeto
import com.vinie.curriculo.core.model.texto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Currículos como JSON (formato compatível com JSON Resume, mais "meta" e "personal"), um arquivo por currículo
 * em files/curriculos/. Nada sai do aparelho. Gravação atômica (tmp + rename).
 */
@Singleton
class RepositorioCurriculos @Inject constructor(@ApplicationContext contexto: Context) {
    private val pasta = File(contexto.filesDir, "curriculos").apply { mkdirs() }
    private val trava = Mutex()
    private val _todos = MutableStateFlow<List<JsonObject>>(emptyList())
    val todos: StateFlow<List<JsonObject>> = _todos.asStateFlow()
    private var carregado = false

    suspend fun carregar() = trava.withLock {
        if (carregado) return@withLock
        _todos.value = withContext(Dispatchers.IO) {
            pasta.listFiles { f -> f.extension == "json" }.orEmpty().mapNotNull { f ->
                runCatching { JsonCurriculo.parseToJsonElement(f.readText()) as JsonObject }.getOrNull()
            }
        }.ordenados()
        carregado = true
    }

    fun observar(id: String): Flow<JsonObject?> = todos.map { l -> l.firstOrNull { it.id == id } }
    fun obter(id: String): JsonObject? = _todos.value.firstOrNull { it.id == id }

    suspend fun salvar(curriculo: JsonObject): JsonObject = trava.withLock {
        val c = Caminho.gravar(curriculo, "updatedAt", JsonPrimitive(System.currentTimeMillis()))
        withContext(Dispatchers.IO) {
            val tmp = File(pasta, "${c.id}.json.tmp")
            tmp.writeText(JsonCurriculo.encodeToString(JsonObject.serializer(), c))
            tmp.renameTo(File(pasta, "${c.id}.json"))
        }
        _todos.value = (_todos.value.filterNot { it.id == c.id } + c).ordenados()
        c
    }

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendentes = mutableMapOf<String, Job>()

    /**
     * Edição do editor: aplica [mudanca] na memória na hora (todas as telas veem o mesmo estado) e grava no disco
     * 600 ms depois da última mudança. Chame [gravarPendentes] quando o app vai para segundo plano.
     */
    fun editar(id: String, mudanca: (JsonObject) -> JsonObject) {
        val atual = obter(id) ?: return
        val novo = Caminho.gravar(mudanca(atual), "updatedAt", JsonPrimitive(System.currentTimeMillis()))
        _todos.value = _todos.value.map { if (it.id == id) novo else it }
        synchronized(pendentes) {
            pendentes.remove(id)?.cancel()
            pendentes[id] = escopo.launch { delay(600); gravarArquivo(id) }
        }
    }

    fun gravarPendentes() {
        val ids = synchronized(pendentes) { pendentes.keys.toList().also { l -> l.forEach { pendentes.remove(it)?.cancel() } } }
        escopo.launch { ids.forEach { gravarArquivo(it) } }
    }

    private suspend fun gravarArquivo(id: String) = trava.withLock {
        val c = obter(id) ?: return@withLock
        withContext(Dispatchers.IO) {
            val tmp = File(pasta, "$id.json.tmp")
            tmp.writeText(JsonCurriculo.encodeToString(JsonObject.serializer(), c))
            tmp.renameTo(File(pasta, "$id.json"))
        }
    }

    suspend fun excluir(id: String) = trava.withLock {
        withContext(Dispatchers.IO) { File(pasta, "$id.json").delete() }
        _todos.value = _todos.value.filterNot { it.id == id }
    }

    suspend fun duplicar(id: String, sufixo: String): JsonObject? {
        val original = obter(id) ?: return null
        val titulo = Caminho.ler(original, "meta.title").texto ?: Caminho.ler(original, "basics.name").texto ?: ""
        var c = Caminho.gravar(original, "id", novoId().json())
        c = Caminho.gravar(c, "createdAt", JsonPrimitive(System.currentTimeMillis()))
        c = Caminho.gravar(c, "meta.title", "$titulo ($sufixo)".trim().json())
        return salvar(c)
    }

    /** Backup: {"app":"curriculo-ats","versao":1,"curriculos":[...]} */
    fun backup(): String = JsonCurriculo.encodeToString(JsonObject.serializer(), JsonObject(mapOf(
        "app" to JsonPrimitive("curriculo-ats"), "versao" to JsonPrimitive(1), "curriculos" to JsonArray(_todos.value),
    )))

    /** Aceita o backup do app (Android ou iOS) ou um único JSON Resume. Devolve quantos entraram. */
    suspend fun importar(texto: String): Int {
        val raiz = runCatching { JsonCurriculo.parseToJsonElement(texto) }.getOrNull() ?: return 0
        val itens = raiz.objeto?.get("curriculos")?.lista?.mapNotNull { it.objeto } ?: listOfNotNull(raiz.objeto?.takeIf { it["basics"] != null })
        itens.forEach { item ->
            var c = item
            if (c.id.isBlank() || obter(c.id) != null) c = Caminho.gravar(c, "id", novoId().json())
            if (Caminho.ler(c, "schemaVersion") == null) c = Caminho.gravar(c, "schemaVersion", "1.0".json())
            salvar(c)
        }
        return itens.size
    }

    private fun List<JsonObject>.ordenados() = sortedByDescending { it["updatedAt"]?.jsonPrimitive?.longOrNull ?: 0L }

    companion object {
        fun novoId(): String = UUID.randomUUID().toString()
    }
}

val JsonObject.id: String get() = this["id"].texto.orEmpty()
val JsonObject.atualizadoEm: Long get() = this["updatedAt"]?.jsonPrimitive?.longOrNull ?: 0L
