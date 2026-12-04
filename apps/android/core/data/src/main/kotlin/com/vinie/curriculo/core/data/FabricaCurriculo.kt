package com.vinie.curriculo.core.data

import com.vinie.curriculo.core.model.EstadoCampo
import com.vinie.curriculo.core.model.Perfil
import com.vinie.curriculo.core.model.Preset
import com.vinie.curriculo.core.model.Textos
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Currículo novo a partir das escolhas do início (país, idioma, área e nível). Igual ao FabricaCurriculo.swift. */
object FabricaCurriculo {
    fun novo(pais: Pais, idioma: String, preset: Preset, nivel: String, textosCurriculo: Textos, titulo: String): JsonObject {
        val agora = System.currentTimeMillis()
        val perfil: Perfil = pais.perfil
        return buildJsonObject {
            put("schemaVersion", "1.0")
            put("id", RepositorioCurriculos.novoId())
            put("createdAt", agora)
            put("updatedAt", agora)
            putJsonObject("meta") {
                put("title", titulo)
                put("resumeLanguage", idioma)
                put("country", perfil.id)
                put("countryCode", pais.codigo)
                put("area", preset.id)
                put("level", nivel)
                put("template", if (nivel == "student" || nivel == "junior") (if (perfil.modelo == "classic") "compact" else perfil.modelo) else if (nivel == "executive" && perfil.modelo == "classic") "executive" else perfil.modelo)
                put("showPhoto", perfil.campo("photo") == EstadoCampo.RECOMMENDED)
            }
            putJsonObject("basics") {
                if (!pais.internacional) putJsonObject("location") { put("countryCode", pais.codigo) }
            }
            // Grupos de competências da área, já com o nome no idioma do currículo; as sugestões aparecem no editor.
            put("skills", JsonArray(preset.skillGroups.map { g ->
                JsonObject(mapOf("name" to JsonPrimitive(textosCurriculo.t("skillGroup.${g.key}")), "key" to JsonPrimitive(g.key)))
            } + JsonObject(mapOf("name" to JsonPrimitive(textosCurriculo.t("skillGroup.soft")), "key" to JsonPrimitive("soft")))))
            putJsonArray("languages") {
                add(JsonObject(mapOf("language" to JsonPrimitive(idioma.substringBefore('-')), "fluency" to JsonPrimitive("native"))))
            }
        }
    }
}
