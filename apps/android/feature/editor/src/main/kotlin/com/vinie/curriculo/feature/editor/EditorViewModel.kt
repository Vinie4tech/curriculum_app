package com.vinie.curriculo.feature.editor

import androidx.lifecycle.ViewModel
import com.vinie.curriculo.core.data.BaseCompartilhada
import com.vinie.curriculo.core.data.Metricas
import com.vinie.curriculo.core.data.RepositorioCurriculos
import com.vinie.curriculo.core.model.CampoSpec
import com.vinie.curriculo.core.model.Caminho
import com.vinie.curriculo.core.model.EstadoCampo
import com.vinie.curriculo.core.model.OrdemSecoes
import com.vinie.curriculo.core.model.Perfil
import com.vinie.curriculo.core.model.Preset
import com.vinie.curriculo.core.model.SecaoSpec
import com.vinie.curriculo.core.model.Textos
import com.vinie.curriculo.core.model.booleano
import com.vinie.curriculo.core.model.json
import com.vinie.curriculo.core.model.lista
import com.vinie.curriculo.core.model.objeto
import com.vinie.curriculo.core.model.texto
import com.vinie.curriculo.core.model.textos
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import com.vinie.curriculo.core.ads.Anuncios
import javax.inject.Inject

/**
 * Regras do editor genérico (shared/editor.json), iguais no iOS (EditorModelo.swift):
 * quais seções e campos aparecem para o perfil do país e o preset da área, e como gravar no JSON.
 */
@HiltViewModel
class EditorViewModel @Inject constructor(
    val base: BaseCompartilhada,
    private val repositorio: RepositorioCurriculos,
    val metricas: Metricas,
    val anuncios: Anuncios,
) : ViewModel() {
    fun observar(id: String): Flow<JsonObject?> = repositorio.observar(id)

    fun perfil(c: JsonObject): Perfil = base.perfil(Caminho.ler(c, "meta.country").texto)
    fun preset(c: JsonObject): Preset = base.preset(Caminho.ler(c, "meta.area").texto)
    fun idiomaCurriculo(c: JsonObject): String = Caminho.ler(c, "meta.resumeLanguage").texto ?: "en"
    fun textosCurriculo(c: JsonObject): Textos = base.textos(idiomaCurriculo(c))
    fun nomePais(c: JsonObject, textos: Textos) = base.nomePais(Caminho.ler(c, "meta.countryCode").texto ?: perfil(c).id, textos)

    fun secao(id: String): SecaoSpec? = base.editor.sections.firstOrNull { it.id == id }

    fun campoVisivel(campo: CampoSpec, c: JsonObject, item: JsonObject? = null): Boolean {
        if (campo.profileField != null && perfil(c).campo(campo.profileField!!) == EstadoCampo.HIDDEN) return false
        if (campo.presets.isNotEmpty() && preset(c).id !in campo.presets) return false
        if (campo.hiddenWhen != null && item?.get(campo.hiddenWhen!!).booleano == true) return false
        return true
    }

    private fun extras(c: JsonObject) = Caminho.ler(c, "meta.sections").textos

    /** Cabeçalho, depois as seções na ordem do perfil (a mesma do PDF). */
    fun secoes(c: JsonObject): List<SecaoSpec> {
        val ordem = listOf("header") + OrdemSecoes.calcular(perfil(c).ordemSecoes, preset(c).skillsFirst, Caminho.ler(c, "meta.level").texto)
        return base.editor.sections.filter { s -> s.id in ordem && visivel(s, c) }.sortedBy { ordem.indexOf(it.id) }
    }

    private fun visivel(s: SecaoSpec, c: JsonObject): Boolean = when {
        s.optional -> s.id in preset(c).sections || s.id in extras(c) || Caminho.ler(c, s.path!!).lista.isNotEmpty()
        s.lista -> true
        else -> s.fields.any { campoVisivel(it, c) }
    }

    /** Seções opcionais que ainda podem ser acrescentadas (projetos, certificações, voluntariado). */
    fun secoesParaAdicionar(c: JsonObject): List<SecaoSpec> = base.editor.sections.filter { it.optional && !visivel(it, c) }

    fun adicionarSecao(id: String, secao: String) = editar(id) { c -> Caminho.gravar(c, "meta.sections", (extras(c) + secao).distinct().json()) }

    fun editar(id: String, mudanca: (JsonObject) -> JsonObject) = repositorio.editar(id, mudanca)
    fun gravar(id: String, caminho: String, valor: JsonElement?) = editar(id) { Caminho.gravar(it, caminho, valor) }

    // --- Listas (experiência, formação…) ---

    fun itens(c: JsonObject, secao: SecaoSpec): List<JsonObject> = Caminho.ler(c, secao.path!!).lista.map { it.objeto ?: JsonObject(emptyMap()) }

    private fun gravarLista(id: String, secao: SecaoSpec, mudanca: (MutableList<JsonElement>) -> Unit) = editar(id) { c ->
        val l = Caminho.ler(c, secao.path!!).lista.toMutableList()
        mudanca(l)
        Caminho.gravar(c, secao.path!!, JsonArray(l))
    }

    fun gravarItem(id: String, secao: SecaoSpec, indice: Int, caminho: String, valor: JsonElement?) = gravarLista(id, secao) { l ->
        if (indice in l.indices) l[indice] = Caminho.gravar(l[indice].objeto ?: JsonObject(emptyMap()), caminho, valor)
    }

    /** Item novo no fim da lista; devolve o índice. Um item vazio ainda não "conta" (não sai no PDF). */
    fun novoItem(id: String, c: JsonObject, secao: SecaoSpec): Int {
        val n = itens(c, secao).size
        gravarLista(id, secao) { it.add(JsonObject(emptyMap())) }
        return n
    }

    fun removerItem(id: String, secao: SecaoSpec, indice: Int) = gravarLista(id, secao) { if (indice in it.indices) it.removeAt(indice) }
    fun moverItem(id: String, secao: SecaoSpec, de: Int, para: Int) = gravarLista(id, secao) { l -> if (de in l.indices && para in l.indices) l.add(para, l.removeAt(de)) }

    /** Itens vazios (criados e abandonados) saem ao voltar da tela do item. */
    fun limparVazios(id: String, secao: SecaoSpec) = gravarLista(id, secao) { l -> l.removeAll { (it.objeto?.keys?.filterNot { k -> k == "key" }).isNullOrEmpty() } }

    /** Resumo do cartão de uma seção no editor. */
    fun resumo(c: JsonObject, secao: SecaoSpec, textos: Textos): String {
        if (secao.lista) {
            val itens = itens(c, secao)
            if (itens.isEmpty()) return textos.t("common.notSet")
            return itens.take(3).joinToString(" · ") { tituloItem(it, secao, textos) }.ifBlank { textos.t("editor.items", "n" to itens.size) }
        }
        val visiveis = secao.fields.filter { campoVisivel(it, c) && it.type != "bool" }
        val preenchidos = visiveis.count { Caminho.ler(c, it.path) != null }
        return if (secao.id == "summary") Caminho.ler(c, "basics.summary").texto?.take(80) ?: textos.t("common.notSet") else "$preenchidos/${visiveis.size}"
    }

    fun tituloItem(item: JsonObject, secao: SecaoSpec, textos: Textos): String {
        val chave = secao.itemTitle ?: return ""
        val v = item[chave]
        if (secao.id == "languages") return v.texto?.let { base.nomeIdioma(it, textos.idioma) }.orEmpty()
        return v.texto ?: v.textos.joinToString(", ")
    }

    fun subtituloItem(item: JsonObject, secao: SecaoSpec, textos: Textos): String {
        val chave = secao.itemSubtitle ?: return ""
        val v = item[chave]
        if (secao.id == "languages") return v.texto?.let { textos.t("fluency.$it") }.orEmpty()
        val datas = secao.itemDates.takeIf { it.size == 3 }?.let { (ini, fim, atual) ->
            listOfNotNull(mesAno(item[ini].texto), if (item[atual].booleano == true) textos.t("present") else mesAno(item[fim].texto)).joinToString(" – ")
        }.orEmpty()
        return listOf(v.texto ?: v.textos.joinToString(", "), datas).filter { it.isNotBlank() }.joinToString(" · ")
    }
}

/** "2022-03" → "03/2022" */
fun mesAno(v: String?): String? = v?.let { Regex("""^(\d{4})-(\d{2})""").find(it)?.let { m -> "${m.groupValues[2]}/${m.groupValues[1]}" } ?: it }
