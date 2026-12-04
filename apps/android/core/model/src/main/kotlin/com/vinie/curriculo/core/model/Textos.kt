package com.vinie.curriculo.core.model

import kotlinx.serialization.json.JsonElement

/**
 * Textos de um idioma, já com a cadeia de reserva aplicada (idioma → pt-PT→pt-BR → en).
 * [t] procura em "ui" e depois em "resume": o editor usa os títulos de seção do currículo como rótulo.
 */
class Textos(val idioma: String, private val ui: Map<String, JsonElement>, val resume: Map<String, JsonElement>) {
    val rtl: Boolean get() = Idiomas.base(idioma) in setOf("ar", "fa", "he", "ur")

    fun t(chave: String, vararg params: Pair<String, Any?>): String {
        val modelo = (ui[chave] ?: resume[chave]).texto ?: chave
        if (params.isEmpty()) return modelo
        return params.fold(modelo) { s, (k, v) -> s.replace("{$k}", v?.toString() ?: "") }
    }

    fun lista(chave: String): List<String> = (resume[chave] ?: ui[chave]).textos

    /** Mapas para o motor JS: "labels" (idioma do currículo) e "ui" (idioma do app). */
    fun mapaUi(): Map<String, JsonElement> = ui

    companion object {
        val vazio = Textos("en", emptyMap(), emptyMap())
    }
}

object Idiomas {
    /** Os 21 arquivos de shared/i18n (mesma lista de config/app.json). */
    val suportados = listOf("en", "pt-BR", "pt-PT", "es", "fr", "de", "it", "nl", "pl", "ro", "ru", "uk", "tr", "ar", "hi", "id", "vi", "th", "ja", "ko", "zh-Hans")

    fun base(tag: String) = tag.substringBefore('-').lowercase()

    fun cadeia(tag: String): List<String> = buildList {
        add(tag)
        if (tag == "pt-PT") add("pt-BR")
        add("en")
    }.distinct()

    /** Idioma suportado mais próximo do sistema: pt-PT só para Portugal (e países africanos de língua portuguesa). */
    fun resolver(linguagem: String, regiao: String): String {
        val l = linguagem.lowercase()
        return when {
            l == "pt" -> if (regiao.uppercase() in setOf("PT", "AO", "MZ", "CV", "GW", "ST", "TL")) "pt-PT" else "pt-BR"
            l == "zh" -> "zh-Hans"
            l == "in" -> "id"
            else -> suportados.firstOrNull { it == l } ?: "en"
        }
    }
}
