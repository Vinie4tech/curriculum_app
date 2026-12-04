package com.vinie.curriculo.core.ads

import android.util.Log
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import kotlinx.coroutines.delay

/**
 * Banner adaptativo ancorado (Next-Gen SDK) como view comum do layout (o bug do app Capacitor vinha do overlay sobre a WebView).
 * - Tamanho "large anchored adaptive" na largura real; em janelas baixas (< 750 dp, celulares pequenos e paisagem)
 *   usa o anchored adaptive padrão, menor, para não roubar espaço do conteúdo. Recalculado em rotação e multijanela.
 * - Altura reservada antes de carregar (sem salto de layout); em falha, o espaço fecha e nova tentativa em 1 min.
 * - O Next-Gen pausa/retoma sozinho com a visibilidade; aqui só se destrói ao sair da composição.
 * Posicione abaixo do conteúdo e acima da barra de navegação, nunca sobre controles.
 */
@Composable
fun BannerAncorado(anuncios: Anuncios, prontos: Boolean, modifier: Modifier = Modifier) {
    if (!anuncios.config.habilitado || !prontos) return
    // Na bottomBar do Scaffold: fica acima da barra de gestos/navegação.
    BoxWithConstraints(modifier.fillMaxWidth().navigationBarsPadding().animateContentSize()) {
        val largura = maxWidth.value.toInt()
        val contexto = LocalContext.current
        val baixa = LocalConfiguration.current.screenHeightDp < ALTURA_BANNER_GRANDE_DP
        val tamanho = remember(largura, baixa) {
            if (baixa) AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(contexto, largura)
            else AdSize.getLargeAnchoredAdaptiveBannerAdSize(contexto, largura)
        }
        var falhou by remember(largura) { mutableStateOf(false) }
        var tentativa by remember(largura) { mutableIntStateOf(0) }
        if (falhou) {
            LaunchedEffect(tentativa) { delay(60_000); falhou = false; tentativa++ }
            return@BoxWithConstraints
        }
        val adView = remember(largura, tentativa) {
            AdView(contexto).apply {
                // Callbacks chegam fora da main thread; escrever em estado do Compose é seguro.
                loadAd(BannerAdRequest.Builder(anuncios.config.banner, tamanho).build(), object : AdLoadCallback<BannerAd> {
                    override fun onAdLoaded(ad: BannerAd) {
                        ad.adEventCallback = object : BannerAdEventCallback {
                            override fun onAdPaid(value: AdValue) = anuncios.registrarPagamento("banner", "banner", value)
                        }
                    }
                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        Log.w("CurriculoAds", "banner: ${adError.message}")
                        falhou = true
                    }
                })
            }
        }
        DisposableEffect(adView) { onDispose { adView.destroy() } }
        AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth().height(tamanho.height.dp))
    }
}

/** Abaixo desta altura de janela (dp), o banner usa o tamanho adaptativo padrão em vez do "large". */
private const val ALTURA_BANNER_GRANDE_DP = 750
