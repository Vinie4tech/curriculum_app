package com.vinie.curriculo.core.render

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.print.GravadorPdf
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import com.vinie.curriculo.core.data.BaseCompartilhada
import com.vinie.curriculo.core.model.Caminho
import com.vinie.curriculo.core.model.JsonCurriculo
import com.vinie.curriculo.core.model.Textos
import com.vinie.curriculo.core.model.texto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.time.LocalDate
import kotlin.coroutines.resume

/**
 * Ponte com o motor comum (shared/render/curriculo.js), o mesmo do iOS e do gate de ATS.
 * A página é servida pelo WebViewAssetLoader (https://appassets.androidplatform.net), sem acesso a arquivos.
 * Use a partir da main thread. Uma instância por tela (a WebView só pode ter um pai).
 */
@SuppressLint("SetJavaScriptEnabled")
class MotorCurriculo(contexto: Context, private val base: BaseCompartilhada) {
    private val pronto = CompletableDeferred<Unit>()
    private val carregador = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(contexto)).build()

    init {
        // Só em build debuggable: chrome://inspect para depurar o motor.
        if (contexto.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) WebView.setWebContentsDebuggingEnabled(true)
    }

    val webView: WebView = WebView(contexto).apply {
        setBackgroundColor(Color.TRANSPARENT)
        settings.javaScriptEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? = carregador.shouldInterceptRequest(request.url)
            override fun onPageFinished(view: WebView, url: String) { pronto.complete(Unit) }
            // Links do currículo não navegam dentro da prévia.
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
        }
        loadUrl("https://appassets.androidplatform.net/assets/render/index.html")
    }

    /** Monta o payload do motor JS (ver o cabeçalho do curriculo.js). */
    fun payload(curriculo: JsonObject, textosApp: Textos, previa: Boolean, vaga: String? = null): JsonObject {
        val idioma = Caminho.ler(curriculo, "meta.resumeLanguage").texto ?: "en"
        val pais = Caminho.ler(curriculo, "meta.countryCode").texto
        return JsonObject(buildMap {
            put("resume", curriculo)
            put("profiles", base.perfisJson)
            put("presets", base.presetsJson)
            put("labels", JsonObject(base.textos(idioma).resume))
            put("ui", JsonObject(textosApp.mapaUi()))
            put("previa", JsonPrimitive(previa))
            put("nomePais", JsonPrimitive(base.nomePais(pais, textosApp)))
            put("hoje", JsonPrimitive(LocalDate.now().toString()))
            if (vaga != null) put("vaga", JsonPrimitive(vaga))
        })
    }

    suspend fun chamar(funcao: String, payload: JsonObject): JsonObject {
        pronto.await()
        val js = "Curriculo.chamar('$funcao', ${JsonCurriculo.encodeToString(JsonObject.serializer(), payload)})"
        val bruto = suspendCancellableCoroutine { c -> webView.evaluateJavascript(js) { c.resume(it) } }
        // evaluateJavascript devolve o valor JS em JSON: a string com o JSON do resultado vem entre aspas.
        val texto = (JsonCurriculo.parseToJsonElement(bruto ?: "null") as? JsonPrimitive)?.content ?: "{}"
        val r = JsonCurriculo.parseToJsonElement(texto) as? JsonObject ?: JsonObject(emptyMap())
        r["erro"]?.let { Log.w(TAG, "$funcao: ${it.texto}") }
        return r
    }

    /**
     * PDF do que está renderizado (rode [chamar] "renderizar" antes). Margens vêm do @page do CSS.
     * Devolve false se o sistema não permitir a gravação direta; nesse caso abra [imprimirPeloSistema].
     */
    suspend fun exportarPdf(arquivo: File, papel: String): Boolean {
        pronto.await()
        arquivo.parentFile?.mkdirs()
        return runCatching {
            suspendCancellableCoroutine { c ->
                GravadorPdf.gravar(webView.createPrintDocumentAdapter(arquivo.nameWithoutExtension), atributos(papel), arquivo) { ok -> if (c.isActive) c.resume(ok) }
            }
        }.onFailure { Log.w(TAG, "PDF direto indisponível: $it") }.getOrDefault(false)
    }

    /** Alternativa: tela de impressão do sistema ("Salvar como PDF"). Precisa do contexto de uma Activity. */
    fun imprimirPeloSistema(contextoActivity: Context, nome: String, papel: String) {
        val gerenciador = contextoActivity.getSystemService(Context.PRINT_SERVICE) as PrintManager
        gerenciador.print(nome, webView.createPrintDocumentAdapter(nome), atributos(papel))
    }

    private fun atributos(papel: String) = PrintAttributes.Builder()
        .setMediaSize(if (papel == "Letter") PrintAttributes.MediaSize.NA_LETTER else PrintAttributes.MediaSize.ISO_A4)
        .setResolution(PrintAttributes.Resolution("pdf", "pdf", 600, 600))
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .build()

    fun destruir() {
        (webView.parent as? android.view.ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    private companion object { const val TAG = "Curriculo" }
}

/** Resultado do verificador (Curriculo.chamar('verificar')). */
data class ItemAts(val id: String, val nivel: String, val texto: String, val secao: String?)
data class ResultadoAts(val pontuacao: Int, val paginas: Int, val itens: List<ItemAts>) {
    companion object {
        fun de(j: JsonObject) = ResultadoAts(
            pontuacao = j["pontuacao"].texto?.toIntOrNull() ?: 0,
            paginas = j["paginas"].texto?.toIntOrNull() ?: 1,
            itens = (j["itens"] as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull { it as? JsonObject }.map {
                ItemAts(it["id"].texto.orEmpty(), it["nivel"].texto.orEmpty(), it["texto"].texto.orEmpty(), it["secao"].texto)
            },
        )
    }
}

data class ResultadoVaga(val percentual: Int, val faltando: List<String>, val presentes: List<String>) {
    companion object {
        private fun lista(e: JsonElement?) = (e as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull { it.texto }
        fun de(j: JsonObject) = ResultadoVaga(j["percentual"].texto?.toIntOrNull() ?: 0, lista(j["faltando"]), lista(j["presentes"]))
    }
}
