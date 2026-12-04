package com.vinie.curriculo.core.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadCallback
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo
import com.google.android.libraries.ads.mobile.sdk.common.VideoOptions
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdPreloader
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdPreloader
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.vinie.curriculo.core.data.Metricas
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/** Unidades de config/app.json. Em debug o build troca pelos IDs oficiais de teste do Google. */
data class ConfigAnuncios(
    val habilitado: Boolean,
    val appId: String,
    val banner: String,
    val intersticial: String,
    val nativo: String = "",
    /** Volta ao app depois de 1 min fora. Vazia = desligado. */
    val appOpen: String = "",
    /** Intersticial premiado: só quando a pessoa pede ("24 h sem anúncios"). Vazia = sem a oferta. */
    val premiado: String = "",
)

/**
 * Google Mobile Ads Next-Gen SDK + UMP, no mesmo desenho do Busão:
 * 1. UMP (requestConsentInfoUpdate → loadAndShowConsentFormIfRequired); 2. MobileAds.initialize fora da main thread,
 * só se canRequestAds(); 3. "Privacidade e anúncios" nos ajustes quando o UMP exigir.
 * Posições: banner na lista de currículos e nos ajustes; nunca no editor (a pessoa está escrevendo).
 * Nativo (com unidade): um cartão na lista de currículos. Intersticial: depois de exportar o PDF ou copiar o texto,
 * com as regras de [RegrasTelaCheia]. App Open: na volta ao app depois de 1 min fora (mesmas regras).
 * Intersticial premiado: só quando a pessoa pede; a recompensa são 24 h sem nenhum anúncio ([exibir] fica falso).
 * Callbacks do SDK chegam fora da main thread: aqui só se atualizam StateFlows.
 */
@Singleton
class Anuncios @Inject constructor(
    @ApplicationContext private val contexto: Context,
    val config: ConfigAnuncios,
    private val metricas: Metricas,
) {
    private val consentimento: ConsentInformation = UserMessagingPlatform.getConsentInformation(contexto)
    private val inicializado = AtomicBoolean(false)
    private val _prontos = MutableStateFlow(false)
    val prontos: StateFlow<Boolean> = _prontos.asStateFlow()
    private val _opcoesPrivacidade = MutableStateFlow(false)
    val exigeOpcoesPrivacidade: StateFlow<Boolean> = _opcoesPrivacidade.asStateFlow()
    private val _nativo = MutableStateFlow<NativeAd?>(null)
    val nativo: StateFlow<NativeAd?> = _nativo.asStateFlow()

    val usaNativo: Boolean get() = config.habilitado && config.nativo.isNotBlank()

    private val preferencias = contexto.getSharedPreferences("anuncios", Context.MODE_PRIVATE)
    /** Fim das 24 h sem anúncios (relógio de parede, sobrevive a reinícios). 0 = sem pausa. */
    private val _livreAte = MutableStateFlow(preferencias.getLong("livreAte", 0L).takeIf { it > System.currentTimeMillis() } ?: 0L)
    val livreAte: StateFlow<Long> = _livreAte.asStateFlow()
    private fun livre() = _livreAte.value > System.currentTimeMillis()
    /** Banner e nativo: SDK pronto e fora das 24 h sem anúncios. */
    private val _exibir = MutableStateFlow(false)
    val exibir: StateFlow<Boolean> = _exibir.asStateFlow()
    private fun atualizarExibir() {
        if (_livreAte.value != 0L && !livre()) _livreAte.value = 0L
        _exibir.value = _prontos.value && !livre()
    }
    private val _premiadoDisponivel = MutableStateFlow(false)
    /** Há vídeo carregado para a oferta "24 h sem anúncios". */
    val premiadoDisponivel: StateFlow<Boolean> = _premiadoDisponivel.asStateFlow()
    val ofereceSemAnuncios: Boolean get() = config.habilitado && config.premiado.isNotBlank()

    fun consentirEInicializar(activity: Activity) {
        if (!config.habilitado) { metricas.consentimento(false); return }
        metricas.consentimento(consentimento.canRequestAds())
        consentimento.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { erro ->
                if (erro != null) Log.w(TAG, "formulário de consentimento: ${erro.message}")
                atualizarPrivacidade()
                metricas.consentimento(consentimento.canRequestAds())
                if (consentimento.canRequestAds()) inicializar()
            }
        }, { erro ->
            Log.w(TAG, "consentimento: ${erro.message}")
            if (consentimento.canRequestAds()) inicializar()
        })
        if (consentimento.canRequestAds()) inicializar()
    }

    fun mostrarOpcoesPrivacidade(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { erro ->
            if (erro != null) Log.w(TAG, "opções de privacidade: ${erro.message}")
            atualizarPrivacidade()
            metricas.consentimento(consentimento.canRequestAds())
            _prontos.value = inicializado.get() && consentimento.canRequestAds()
            atualizarExibir()
        }
    }

    private fun atualizarPrivacidade() {
        _opcoesPrivacidade.value = consentimento.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private fun inicializar() {
        if (!inicializado.compareAndSet(false, true)) return
        Executors.newSingleThreadExecutor().execute {
            MobileAds.initialize(contexto, InitializationConfig.Builder(config.appId).build()) {
                val pode = consentimento.canRequestAds()
                if (pode) InterstitialAdPreloader.start(config.intersticial, PreloadConfiguration(AdRequest.Builder(config.intersticial).build(), 1), object : PreloadCallback {
                    override fun onAdPreloaded(preloadId: String, responseInfo: ResponseInfo) { Log.d(TAG, "intersticial pré-carregado") }
                    override fun onAdFailedToPreload(preloadId: String, adError: LoadAdError) { Log.w(TAG, "intersticial: ${adError.message}") }
                })
                if (pode && config.appOpen.isNotBlank()) AppOpenAdPreloader.start(config.appOpen, PreloadConfiguration(AdRequest.Builder(config.appOpen).build(), 1), registro("app open"))
                if (pode && config.premiado.isNotBlank()) RewardedInterstitialAdPreloader.start(config.premiado, PreloadConfiguration(AdRequest.Builder(config.premiado).build(), 1), object : PreloadCallback {
                    override fun onAdPreloaded(preloadId: String, responseInfo: ResponseInfo) { _premiadoDisponivel.value = true }
                    override fun onAdFailedToPreload(preloadId: String, adError: LoadAdError) { Log.w(TAG, "premiado: ${adError.message}") }
                })
                _prontos.value = pode
                atualizarExibir()
                if (pode) carregarNativo()
            }
        }
    }

    private fun registro(nome: String) = object : PreloadCallback {
        override fun onAdPreloaded(preloadId: String, responseInfo: ResponseInfo) { Log.d(TAG, "$nome pré-carregado") }
        override fun onAdFailedToPreload(preloadId: String, adError: LoadAdError) { Log.w(TAG, "$nome: ${adError.message}") }
    }

    // --- Nativo na lista ---

    private val carregandoNativo = AtomicBoolean(false)
    private var nativoCarregadoEm = 0L
    private var nativoImpressoEm = 0L

    /** Lista aberta: troca o nativo se já teve impressão há 60 s ou foi carregado há mais de 1 h. */
    fun entrarNaLista() {
        atualizarExibir()
        val agora = SystemClock.elapsedRealtime()
        val gasto = (nativoImpressoEm != 0L && agora - nativoImpressoEm >= 60_000) || (nativoCarregadoEm != 0L && agora - nativoCarregadoEm > 3_600_000)
        if (_nativo.value == null || gasto) carregarNativo()
    }

    private fun carregarNativo() {
        if (!usaNativo || !_prontos.value || !carregandoNativo.compareAndSet(false, true)) return
        val req = NativeAdRequest.Builder(config.nativo, listOf(NativeAd.NativeAdType.NATIVE))
            .setMediaAspectRatio(NativeAd.NativeMediaAspectRatio.LANDSCAPE)
            .setVideoOptions(VideoOptions.Builder().setStartMuted(true).build()).build()
        NativeAdLoader.load(req, object : NativeAdLoaderCallback {
            override fun onNativeAdLoaded(nativeAd: NativeAd) {
                nativeAd.adEventCallback = object : NativeAdEventCallback {
                    override fun onAdImpression() { nativoImpressoEm = SystemClock.elapsedRealtime(); evento("impressao", "native", "lista") }
                    override fun onAdClicked() = evento("clique", "native", "lista")
                    override fun onAdPaid(value: AdValue) = registrarPagamento("native", "lista", value)
                }
                val antigo = _nativo.value
                nativoCarregadoEm = SystemClock.elapsedRealtime()
                nativoImpressoEm = 0L
                _nativo.value = nativeAd
                antigo?.destroy()
                carregandoNativo.set(false)
            }
            override fun onAdFailedToLoad(adError: LoadAdError) {
                Log.w(TAG, "nativo: ${adError.message}")
                carregandoNativo.set(false)
            }
        })
    }

    // --- Intersticial depois de exportar ---

    private var ultimaExibicao = 0L
    private var exibidosNaSessao = 0
    private val sessao: Int by lazy {
        (preferencias.getInt("sessoes", 0) + 1).also { preferencias.edit().putInt("sessoes", it).apply() }
    }
    /** Quem veio do app antigo (Cordova) não é pessoa nova. */
    private val atualizado: Boolean by lazy {
        runCatching { contexto.packageManager.getPackageInfo(contexto.packageName, 0).let { it.lastUpdateTime > it.firstInstallTime } }.getOrDefault(false)
    }

    /** Ponto natural de transição: o PDF já foi gerado/compartilhado. */
    fun talvezMostrarIntersticial(activity: Activity, posicao: String) {
        val agora = SystemClock.elapsedRealtime()
        val motivo = RegrasTelaCheia.bloqueio(
            pronto = _prontos.value && !telaCheia, pessoaNova = sessao <= 1 && !atualizado, livre = livre(),
            desdeUltima = if (ultimaExibicao == 0L) null else agora - ultimaExibicao, exibidosNaSessao = exibidosNaSessao,
        )
        if (motivo != null) { evento("oportunidade", "interstitial", posicao, mapOf("resultado" to motivo)); return }
        val ad = InterstitialAdPreloader.pollAd(config.intersticial) ?: run { evento("oportunidade", "interstitial", posicao, mapOf("resultado" to "sem_anuncio")); return }
        evento("oportunidade", "interstitial", posicao, mapOf("resultado" to "exibido"))
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdImpression() = evento("impressao", "interstitial", posicao)
            override fun onAdClicked() = evento("clique", "interstitial", posicao)
            override fun onAdPaid(value: AdValue) = registrarPagamento("interstitial", posicao, value)
            override fun onAdDismissedFullScreenContent() { telaCheia = false }
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) { telaCheia = false; Log.w(TAG, "intersticial: ${fullScreenContentError.message}") }
        }
        ultimaExibicao = agora
        exibidosNaSessao++
        telaCheia = true
        ad.show(activity)
    }

    // --- App Open na volta ao app ---

    @Volatile private var telaCheia = false
    private var foraDesde = 0L
    /** Clique num anúncio: a volta do navegador não é "voltar ao app". */
    @Volatile private var ignorarProximaVolta = false

    /** onStop da Activity principal (não chame em troca de configuração). */
    fun foiParaSegundoPlano() {
        if (!telaCheia) foraDesde = SystemClock.elapsedRealtime()
    }

    /** onStart da Activity principal. */
    fun voltouAoPrimeiroPlano(activity: Activity) {
        val desde = foraDesde
        foraDesde = 0L
        atualizarExibir()
        val voltaDeAnuncio = ignorarProximaVolta
        ignorarProximaVolta = false
        if (desde == 0L || telaCheia || config.appOpen.isBlank()) return
        val agora = SystemClock.elapsedRealtime()
        // Ausência curta (compartilhar o PDF, notificação) não é oportunidade.
        if (agora - desde < RegrasTelaCheia.AUSENCIA_MINIMA_MS) return
        val motivo = RegrasTelaCheia.bloqueio(
            pronto = _prontos.value && !voltaDeAnuncio, pessoaNova = sessao <= 1 && !atualizado, livre = livre(),
            desdeUltima = if (ultimaExibicao == 0L) null else agora - ultimaExibicao, exibidosNaSessao = exibidosNaSessao,
        )
        if (motivo != null) { evento("oportunidade", "app_open", "volta_ao_app", mapOf("resultado" to motivo)); return }
        val ad = AppOpenAdPreloader.pollAd(config.appOpen) ?: run { evento("oportunidade", "app_open", "volta_ao_app", mapOf("resultado" to "sem_anuncio")); return }
        evento("oportunidade", "app_open", "volta_ao_app", mapOf("resultado" to "exibido"))
        ad.adEventCallback = object : AppOpenAdEventCallback {
            override fun onAdImpression() = evento("impressao", "app_open", "volta_ao_app")
            override fun onAdClicked() { ignorarProximaVolta = true; evento("clique", "app_open", "volta_ao_app") }
            override fun onAdPaid(value: AdValue) = registrarPagamento("app_open", "volta_ao_app", value)
            override fun onAdDismissedFullScreenContent() { telaCheia = false }
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) { telaCheia = false; Log.w(TAG, "app open: ${fullScreenContentError.message}") }
        }
        ultimaExibicao = agora
        exibidosNaSessao++
        telaCheia = true
        ad.show(activity)
    }

    // --- 24 h sem anúncios (intersticial premiado, só a pedido) ---

    /** Mostra o vídeo; [aoTerminar] recebe true se a pessoa ganhou a recompensa. Na main thread. */
    fun assistirParaFicarSemAnuncios(activity: Activity, aoTerminar: (Boolean) -> Unit) {
        val ad = if (_prontos.value && config.premiado.isNotBlank()) RewardedInterstitialAdPreloader.pollAd(config.premiado) else null
        atualizarPremiadoDisponivel()
        if (ad == null) { evento("oportunidade", "rewarded_interstitial", "sem_anuncios_24h", mapOf("resultado" to "sem_anuncio")); aoTerminar(false); return }
        mostrarPremiado(activity, ad, "sem_anuncios_24h", aoTerminar) {
            val ate = System.currentTimeMillis() + RegrasTelaCheia.LIVRE_MS
            preferencias.edit().putLong("livreAte", ate).apply()
            _livreAte.value = ate
            atualizarExibir()
        }
    }

    // --- Intersticial premiado antes de compartilhar o PDF (a recompensa é o próprio envio) ---

    /**
     * Se há premiado pronto e as regras de frequência deixam, devolve true: a tela mostra a introdução
     * (exigida pela política do formato, com opção de pular) e depois chama [mostrarAntesDeCompartilhar].
     * Sem premiado, quem chama segue com o intersticial na volta do compartilhamento.
     */
    fun premiadoAntesDeCompartilhar(): Boolean {
        if (!config.habilitado || config.premiado.isBlank()) return false
        val agora = SystemClock.elapsedRealtime()
        val motivo = RegrasTelaCheia.bloqueio(
            pronto = _prontos.value && !telaCheia, pessoaNova = sessao <= 1 && !atualizado, livre = livre(),
            desdeUltima = if (ultimaExibicao == 0L) null else agora - ultimaExibicao, exibidosNaSessao = exibidosNaSessao,
        ) ?: if (RewardedInterstitialAdPreloader.isAdAvailable(config.premiado)) null else "sem_anuncio"
        if (motivo != null) evento("oportunidade", "rewarded_interstitial", POSICAO_ENVIO, mapOf("resultado" to motivo))
        return motivo == null
    }

    /** A pessoa cancelou na introdução: sem vídeo, sem envio (a recompensa é o compartilhamento). */
    fun cancelouPremiado() = evento("oportunidade", "rewarded_interstitial", POSICAO_ENVIO, mapOf("resultado" to "cancelado"))

    /**
     * A recompensa é o compartilhamento: [aoTerminar] recebe true se a pessoa ganhou a recompensa, ou se não houve
     * anúncio para mostrar (falta de anúncio nunca trava o envio). Fechou o vídeo antes: false, e o PDF não sai.
     */
    fun mostrarAntesDeCompartilhar(activity: Activity, aoTerminar: (Boolean) -> Unit) {
        val ad = RewardedInterstitialAdPreloader.pollAd(config.premiado)
        atualizarPremiadoDisponivel()
        if (ad == null) { evento("oportunidade", "rewarded_interstitial", POSICAO_ENVIO, mapOf("resultado" to "sem_anuncio")); aoTerminar(true); return }
        evento("oportunidade", "rewarded_interstitial", POSICAO_ENVIO, mapOf("resultado" to "exibido"))
        ultimaExibicao = SystemClock.elapsedRealtime()
        exibidosNaSessao++
        mostrarPremiado(activity, ad, POSICAO_ENVIO, aoTerminar, liberaSeFalhar = true) {}
    }

    private fun atualizarPremiadoDisponivel() {
        _premiadoDisponivel.value = config.premiado.isNotBlank() && RewardedInterstitialAdPreloader.isAdAvailable(config.premiado)
    }

    private fun mostrarPremiado(activity: Activity, ad: RewardedInterstitialAd, posicao: String, aoTerminar: (Boolean) -> Unit, liberaSeFalhar: Boolean = false, aoGanhar: () -> Unit) {
        var ganhou = false
        ad.adEventCallback = object : RewardedInterstitialAdEventCallback {
            override fun onAdImpression() = evento("impressao", "rewarded_interstitial", posicao)
            override fun onAdClicked() { ignorarProximaVolta = true; evento("clique", "rewarded_interstitial", posicao) }
            override fun onAdPaid(value: AdValue) = registrarPagamento("rewarded_interstitial", posicao, value)
            override fun onAdDismissedFullScreenContent() {
                telaCheia = false
                activity.runOnUiThread { aoTerminar(ganhou) }
            }
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                telaCheia = false
                Log.w(TAG, "premiado: ${fullScreenContentError.message}")
                activity.runOnUiThread { aoTerminar(liberaSeFalhar) }
            }
        }
        telaCheia = true
        ad.show(activity) {
            ganhou = true
            aoGanhar()
            evento("recompensa", "rewarded_interstitial", posicao)
        }
    }

    private fun evento(nome: String, formato: String, posicao: String, extras: Map<String, Any> = emptyMap()) =
        metricas.evento("anuncio_$nome", mapOf("formato" to formato, "posicao" to posicao) + extras)

    internal fun registrarPagamento(formato: String, posicao: String, valor: AdValue) = evento("receita", formato, posicao, mapOf(
        "valor_estimado" to valor.valueMicros / 1_000_000.0, "moeda" to valor.currencyCode, "precisao" to valor.precisionType.name,
    ))

    private companion object {
        const val TAG = "CurriculoAds"
        const val POSICAO_ENVIO = "compartilhar_pdf"
    }
}

/** Frequência do intersticial (regras puras, iguais às do iOS). Devolve o motivo de não exibir, ou null. */
internal object RegrasTelaCheia {
    const val INTERVALO_MS = 3 * 60_000L
    const val MAXIMO_POR_SESSAO = 2
    const val AUSENCIA_MINIMA_MS = 60_000L
    const val LIVRE_MS = 24 * 3_600_000L

    fun bloqueio(pronto: Boolean, pessoaNova: Boolean, livre: Boolean, desdeUltima: Long?, exibidosNaSessao: Int): String? = when {
        livre -> "sem_anuncios_24h"
        !pronto -> "nao_pronto"
        pessoaNova -> "pessoa_nova"
        exibidosNaSessao >= MAXIMO_POR_SESSAO -> "limite_sessao"
        desdeUltima != null && desdeUltima < INTERVALO_MS -> "intervalo"
        else -> null
    }
}
