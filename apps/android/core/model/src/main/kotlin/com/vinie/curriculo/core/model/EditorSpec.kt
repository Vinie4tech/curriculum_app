package com.vinie.curriculo.core.model

import kotlinx.serialization.Serializable

/** shared/editor.json: os formulários que o editor desenha (iguais no iOS). */
@Serializable
data class EditorSpec(val sections: List<SecaoSpec> = emptyList(), val languageCodes: List<String> = emptyList())

@Serializable
data class SecaoSpec(
    val id: String,
    val title: String,
    val kind: String,
    val path: String? = null,
    val optional: Boolean = false,
    val icon: Map<String, String> = emptyMap(),
    val itemTitle: String? = null,
    val itemSubtitle: String? = null,
    val itemDates: List<String> = emptyList(),
    val fields: List<CampoSpec> = emptyList(),
) {
    val lista: Boolean get() = kind == "list"
}

@Serializable
data class CampoSpec(
    val path: String,
    val label: String,
    val type: String = "text",
    val hint: String? = null,
    val required: Boolean = false,
    val profileField: String? = null,
    val presets: List<String> = emptyList(),
    val hiddenWhen: String? = null,
    val options: List<String> = emptyList(),
    val optionLabel: String? = null,
    val suggestionsFrom: String? = null,
)
