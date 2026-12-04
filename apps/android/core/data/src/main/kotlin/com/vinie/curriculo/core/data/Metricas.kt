package com.vinie.curriculo.core.data

/** Firebase Analytics no app; aqui só a interface (módulos de tela não dependem do Firebase). Nunca leva dado pessoal. */
interface Metricas {
    fun tela(nome: String) {}
    fun evento(nome: String, dados: Map<String, Any> = emptyMap()) {}
    fun consentimento(anunciosPermitidos: Boolean) {}

    object Nenhuma : Metricas
}
