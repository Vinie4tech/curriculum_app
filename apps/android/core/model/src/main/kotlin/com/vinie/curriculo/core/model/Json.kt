package com.vinie.curriculo.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** Leitura tolerante: campos novos de versões futuras são ignorados (mesma regra do contrato do Busão). */
val JsonCurriculo = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

val JsonElement?.texto: String? get() = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull
val JsonElement?.booleano: Boolean? get() = (this as? JsonPrimitive)?.booleanOrNull
val JsonElement?.objeto: JsonObject? get() = this as? JsonObject
val JsonElement?.lista: List<JsonElement> get() = (this as? JsonArray) ?: emptyList()
val JsonElement?.textos: List<String> get() = lista.mapNotNull { it.texto }

fun String?.json(): JsonElement = if (this == null) JsonNull else JsonPrimitive(this)
fun Boolean?.json(): JsonElement = if (this == null) JsonNull else JsonPrimitive(this)
fun List<String>.json(): JsonElement = JsonArray(map { JsonPrimitive(it) })
