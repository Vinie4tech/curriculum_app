package com.vinie.curriculo.core.model

import kotlinx.serialization.Serializable

@Serializable
data class GrupoSugestao(val key: String, val suggestions: List<String> = emptyList())

/** Preset de área (shared/presets.json). */
@Serializable
data class Preset(
    val id: String,
    val icon: Map<String, String> = emptyMap(),
    val skillsFirst: Boolean = false,
    val sections: List<String> = emptyList(),
    val links: List<String> = emptyList(),
    val skillGroups: List<GrupoSugestao> = emptyList(),
    val certificates: List<String> = emptyList(),
)

@Serializable
data class Presets(val presets: List<Preset> = emptyList(), val levels: List<String> = emptyList())
