package com.vinie.curriculo.app

import android.content.Context
import com.vinie.curriculo.core.ads.ConfigAnuncios
import com.vinie.curriculo.core.data.Metricas
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Ponte entre o BuildConfig (config/app.json) e o núcleo. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun metricas(@ApplicationContext contexto: Context): Metricas = MetricasFirebase.ouNenhuma(contexto)

    @Provides fun anuncios() = ConfigAnuncios(
        habilitado = !BuildConfig.SEM_ANUNCIOS,
        appId = BuildConfig.AD_APP_ID,
        banner = BuildConfig.AD_BANNER,
        intersticial = BuildConfig.AD_INTERSTITIAL,
        nativo = BuildConfig.AD_NATIVE,
        appOpen = BuildConfig.AD_APP_OPEN,
        premiado = BuildConfig.AD_REWARDED_INTERSTITIAL,
    )
}
