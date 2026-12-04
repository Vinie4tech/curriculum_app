package com.vinie.curriculo.core.data

import android.content.Context
import com.vinie.curriculo.core.model.EditorSpec
import com.vinie.curriculo.core.model.Idiomas
import com.vinie.curriculo.core.model.JsonCurriculo
import com.vinie.curriculo.core.model.Perfil
import com.vinie.curriculo.core.model.Preset
import com.vinie.curriculo.core.model.Presets
import com.vinie.curriculo.core.model.Textos
import com.vinie.curriculo.core.model.objeto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** País escolhido pela pessoa e o perfil de mercado que vale para ele. */
data class Pais(val codigo: String, val perfil: Perfil) {
    val internacional: Boolean get() = codigo == INTERNACIONAL
    companion object { const val INTERNACIONAL = "INTL" }
}

/**
 * A base única (pasta shared/ do repositório, empacotada como assets): perfis, presets, editor e textos.
 * O iOS lê os mesmos arquivos do bundle (BaseCompartilhada.swift).
 */
@Singleton
class BaseCompartilhada @Inject constructor(@ApplicationContext private val contexto: Context) {
    private fun ler(caminho: String): String = contexto.assets.open(caminho).bufferedReader().use { it.readText() }
    private fun objeto(caminho: String): JsonObject = JsonCurriculo.parseToJsonElement(ler(caminho)) as JsonObject

    val perfisJson: JsonObject by lazy { objeto("profiles.json") }
    val presetsJson: JsonObject by lazy { objeto("presets.json") }
    val perfis: List<Perfil> by lazy { Perfil.todos(perfisJson) }
    val presets: Presets by lazy { JsonCurriculo.decodeFromString(Presets.serializer(), ler("presets.json")) }
    val editor: EditorSpec by lazy { JsonCurriculo.decodeFromString(EditorSpec.serializer(), ler("editor.json")) }

    fun perfil(id: String?): Perfil = perfis.firstOrNull { it.id == id } ?: perfis.first()
    fun preset(id: String?): Preset = presets.presets.firstOrNull { it.id == id } ?: presets.presets.last()

    /** Todos os países com perfil, mais o "Internacional". */
    val paises: List<Pais> by lazy {
        listOf(Pais(Pais.INTERNACIONAL, perfil("INTL"))) + perfis.flatMap { p -> p.paises.map { Pais(it, p) } }
    }

    fun pais(codigo: String?): Pais = paises.firstOrNull { it.codigo == codigo } ?: paises.first()

    /** Nome do país no idioma [idioma] ("Internacional" vem do i18n). */
    fun nomePais(codigo: String?, textos: Textos): String =
        if (codigo == null || codigo == Pais.INTERNACIONAL) textos.t("profile.INTL")
        else Locale.Builder().setRegion(codigo).build().getDisplayCountry(Locale.forLanguageTag(textos.idioma)).ifBlank { codigo }

    fun nomeIdioma(tag: String, emIdioma: String): String {
        val n = Locale.forLanguageTag(tag).getDisplayName(Locale.forLanguageTag(emIdioma))
        return n.replaceFirstChar { it.titlecase(Locale.forLanguageTag(emIdioma)) }
    }

    private val cache = ConcurrentHashMap<String, Textos>()

    fun textos(tag: String): Textos = cache.getOrPut(tag) {
        val ui = mutableMapOf<String, JsonElement>()
        val resume = mutableMapOf<String, JsonElement>()
        for (t in Idiomas.cadeia(tag).reversed()) {
            val dados = runCatching { objeto("i18n/$t.json") }.getOrNull() ?: continue
            dados["ui"].objeto?.let { ui.putAll(it) }
            dados["resume"].objeto?.let { resume.putAll(it) }
        }
        Textos(tag, ui, resume)
    }
}
