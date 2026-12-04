package com.vinie.curriculo.app

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.FirebaseAnalytics.ConsentStatus
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType
import com.vinie.curriculo.core.data.Metricas

/** Firebase Analytics. Nunca envia conteúdo do currículo: só país/perfil, idioma, área e contagens. */
class MetricasFirebase(contexto: Context) : Metricas {
    private val analytics = FirebaseAnalytics.getInstance(contexto)

    override fun tela(nome: String) = analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, Bundle().apply {
        putString(FirebaseAnalytics.Param.SCREEN_NAME, nome)
        putString(FirebaseAnalytics.Param.SCREEN_CLASS, nome)
    })

    override fun evento(nome: String, dados: Map<String, Any>) = analytics.logEvent(nome, Bundle().apply {
        dados.forEach { (chave, v) ->
            when (v) {
                is Long -> putLong(chave, v)
                is Int -> putLong(chave, v.toLong())
                is Double -> putDouble(chave, v)
                else -> putString(chave, v.toString().take(100))
            }
        }
    })

    override fun consentimento(anunciosPermitidos: Boolean) {
        val s = if (anunciosPermitidos) ConsentStatus.GRANTED else ConsentStatus.DENIED
        analytics.setConsent(mapOf(
            ConsentType.ANALYTICS_STORAGE to ConsentStatus.GRANTED,
            ConsentType.AD_STORAGE to s,
            ConsentType.AD_USER_DATA to s,
            ConsentType.AD_PERSONALIZATION to s,
        ))
    }

    companion object {
        /** Sem google-services.json o FirebaseApp não existe: não há métricas. */
        fun ouNenhuma(contexto: Context): Metricas =
            if (FirebaseApp.getApps(contexto).isNotEmpty()) MetricasFirebase(contexto) else Metricas.Nenhuma
    }
}
