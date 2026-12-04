package com.vinie.curriculo.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Caminhos do editor (shared/editor.json) sobre o JSON do currículo: "basics.location.city",
 * "basics.profiles[network=LinkedIn].url" (o item da lista com network = LinkedIn; criado ao gravar).
 * Mesma sintaxe e regras do Caminho.swift. O JSON é imutável: [gravar] devolve um objeto novo.
 */
object Caminho {
    private data class Passo(val chave: String, val filtro: Pair<String, String>?)

    private fun passos(caminho: String): List<Passo> = caminho.split('.').map { parte ->
        val m = Regex("""^([^\[]+)\[([^=]+)=([^\]]*)]$""").find(parte)
        if (m == null) Passo(parte, null) else Passo(m.groupValues[1], m.groupValues[2] to m.groupValues[3])
    }

    fun ler(raiz: JsonElement?, caminho: String): JsonElement? {
        var atual: JsonElement? = raiz
        for (p in passos(caminho)) {
            val filho = (atual as? JsonObject)?.get(p.chave) ?: return null
            atual = if (p.filtro == null) filho else (filho as? JsonArray)?.firstOrNull { (it as? JsonObject)?.get(p.filtro.first).texto == p.filtro.second }
        }
        return atual
    }

    /** [valor] nulo, JsonNull, texto vazio ou lista vazia remove a chave (o arquivo fica limpo). */
    fun gravar(raiz: JsonObject, caminho: String, valor: JsonElement?): JsonObject = gravar(raiz, passos(caminho), limpar(valor))

    private fun limpar(v: JsonElement?): JsonElement? = when {
        v == null || v is JsonNull -> null
        v is JsonPrimitive && v.isString && v.content.isEmpty() -> null
        v is JsonArray && v.isEmpty() -> null
        else -> v
    }

    private fun gravar(obj: JsonObject, passos: List<Passo>, valor: JsonElement?): JsonObject {
        val p = passos.first()
        val resto = passos.drop(1)
        val m = obj.toMutableMap()
        if (p.filtro == null) {
            if (resto.isEmpty()) {
                if (valor == null) m.remove(p.chave) else m[p.chave] = valor
            } else {
                val filho = (obj[p.chave] as? JsonObject) ?: JsonObject(emptyMap())
                val novo = gravar(filho, resto, valor)
                if (novo.isEmpty()) m.remove(p.chave) else m[p.chave] = novo
            }
            return JsonObject(m)
        }
        val (k, v) = p.filtro
        val itens = (obj[p.chave] as? JsonArray)?.toMutableList() ?: mutableListOf()
        val i = itens.indexOfFirst { (it as? JsonObject)?.get(k).texto == v }
        val base = if (i >= 0) itens[i] as JsonObject else JsonObject(mapOf(k to JsonPrimitive(v)))
        val novo = if (resto.isEmpty()) (valor as? JsonObject ?: base) else gravar(base, resto, valor)
        // Item que ficou só com o filtro (ex.: LinkedIn sem URL) sai da lista.
        val vazio = novo.keys.all { it == k }
        when {
            i >= 0 && vazio -> itens.removeAt(i)
            i >= 0 -> itens[i] = novo
            !vazio -> itens.add(novo)
        }
        if (itens.isEmpty()) m.remove(p.chave) else m[p.chave] = JsonArray(itens)
        return JsonObject(m)
    }
}
