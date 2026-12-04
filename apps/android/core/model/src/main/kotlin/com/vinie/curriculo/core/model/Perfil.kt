package com.vinie.curriculo.core.model

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Estado de um campo no perfil de país (shared/profiles.json). */
enum class EstadoCampo { HIDDEN, DISCOURAGED, OPTIONAL, RECOMMENDED;
    companion object { fun de(v: String?) = entries.firstOrNull { it.name.equals(v, ignoreCase = true) } ?: HIDDEN }
}

/** Perfil de país já mesclado com o "default" (mesma regra do Curriculo.mesclarPerfil no JS). */
data class Perfil(
    val id: String,
    val paises: List<String>,
    val bandeira: String,
    val idiomas: List<String>,
    val papel: String,
    val modelo: String,
    val maxPaginas: Int,
    val ordemSecoes: List<String>,
    val campos: Map<String, EstadoCampo>,
    val dicas: List<String>,
) {
    fun campo(nome: String): EstadoCampo = campos[nome] ?: EstadoCampo.HIDDEN

    companion object {
        fun todos(dados: JsonObject): List<Perfil> {
            val base = dados["default"].objeto ?: JsonObject(emptyMap())
            return dados["profiles"].lista.mapNotNull { it.objeto }.map { mesclar(base, it) }
        }

        private fun mesclar(base: JsonObject, p: JsonObject): Perfil {
            fun v(k: String): JsonElement? = p[k] ?: base[k]
            val campos = (base["fields"].objeto.orEmpty() + p["fields"].objeto.orEmpty()).mapValues { EstadoCampo.de(it.value.texto) }
            return Perfil(
                id = p["id"].texto ?: "INTL",
                paises = p["countries"].textos,
                bandeira = p["flag"].texto ?: "🌐",
                idiomas = p["languages"].textos.ifEmpty { listOf("en") },
                papel = v("paper").texto ?: "A4",
                modelo = v("template").texto ?: "classic",
                maxPaginas = v("maxPages")?.jsonPrimitive?.intOrNull ?: 2,
                ordemSecoes = v("sectionOrder").textos,
                campos = campos,
                dicas = p["tips"].textos,
            )
        }

        private fun JsonObject?.orEmpty(): Map<String, JsonElement> = this ?: emptyMap()
    }
}

/** Mesma regra do Curriculo.ordemSecoes (JS) e do iOS: TI põe competências antes da experiência; estudante, formação. */
object OrdemSecoes {
    fun calcular(base: List<String>, competenciasPrimeiro: Boolean, nivel: String?): List<String> {
        val o = base.toMutableList()
        fun antesDe(sec: String, alvo: String) {
            val i = o.indexOf(sec); val j = o.indexOf(alvo)
            if (i < 0 || j < 0 || i < j) return
            o.removeAt(i); o.add(j, sec)
        }
        if (competenciasPrimeiro) antesDe("skills", "work")
        if (nivel == "student") antesDe("education", "work")
        return o
    }
}
