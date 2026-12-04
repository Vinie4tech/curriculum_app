package com.vinie.curriculo.core.ads

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import kotlin.math.roundToInt

/**
 * Anúncio nativo em cartão (tela de horários, entre as fileiras): cabeçalho com ícone, selo "Anúncio", título e
 * anunciante; mídia 16:9 (vídeo sem som ou imagem, pedida em paisagem) e botão de ação. Sem o texto longo, para caber
 * na tela junto com as próximas partidas; em telas largas, limitado a [LARGURA_MAXIMA_DP].
 * Mesma linguagem visual do cartão "Próxima partida" (cantos grandes, container tonal). O SDK trata o clique e o AdChoices.
 */
@Composable
fun NativoCartao(anuncio: NativeAd, rotulo: String, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    val corTexto = cores.onSurface.toArgb()
    val corSecundaria = cores.onSurfaceVariant.toArgb()
    val corBorda = cores.outlineVariant.toArgb()
    val corMidia = cores.surfaceContainerHighest.toArgb()
    val corBotao = cores.primary.toArgb()
    val corBotaoTexto = cores.onPrimary.toArgb()
    Surface(modifier = modifier.widthIn(max = LARGURA_MAXIMA_DP.dp).fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cores.surfaceContainer) {
        AndroidView(
            factory = { ctx -> VisualCartao(ctx) },
            update = { v ->
                v.aplicarCores(corTexto, corSecundaria, corBorda, corMidia, corBotao, corBotaoTexto)
                v.mostrar(anuncio, rotulo)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val LARGURA_MAXIMA_DP = 480

/** FrameLayout com altura = largura × 9/16 (o MediaView precisa de tamanho definido). */
private class Proporcao16x9(context: Context) : FrameLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val largura = MeasureSpec.getSize(widthMeasureSpec)
        val altura = largura * 9 / 16
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(altura, MeasureSpec.EXACTLY))
    }
}

internal class VisualCartao(context: Context) : FrameLayout(context) {
    private val nativeView = NativeAdView(context)
    private val icone = ImageView(context)
    private val selo = TextView(context)
    private val titulo = TextView(context)
    private val anunciante = TextView(context)
    private val molduraMidia = Proporcao16x9(context)
    private val midia = MediaView(context)
    private val acao = TextView(context)
    private val bordaSelo = GradientDrawable()
    private val fundoIcone = GradientDrawable()
    private val fundoMidia = GradientDrawable()
    private val fundoBotao = GradientDrawable()
    private var anuncioAtual: NativeAd? = null

    private fun dp(valor: Float): Int = (valor * resources.displayMetrics.density).roundToInt()

    init {
        fundoIcone.cornerRadius = dp(10f).toFloat()
        icone.background = fundoIcone
        icone.scaleType = ImageView.ScaleType.CENTER_CROP
        icone.clipToOutline = true

        selo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        bordaSelo.cornerRadius = dp(4f).toFloat()
        selo.background = bordaSelo
        selo.setPadding(dp(4f), dp(1f), dp(4f), dp(1f))
        selo.maxLines = 1

        titulo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        titulo.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        titulo.maxLines = 2
        titulo.ellipsize = TextUtils.TruncateAt.END

        anunciante.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        anunciante.maxLines = 1
        anunciante.ellipsize = TextUtils.TruncateAt.END

        fundoMidia.cornerRadius = dp(16f).toFloat()
        molduraMidia.background = fundoMidia
        molduraMidia.clipToOutline = true
        midia.imageScaleType = ImageView.ScaleType.CENTER_CROP
        molduraMidia.addView(midia, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        acao.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        acao.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        acao.gravity = Gravity.CENTER
        acao.maxLines = 1
        acao.minHeight = dp(44f)
        acao.setPadding(dp(16f), dp(10f), dp(16f), dp(10f))
        fundoBotao.cornerRadius = dp(999f).toFloat()
        acao.background = fundoBotao

        val linhaTitulo = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(selo, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6f) })
            addView(titulo, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        val textosCabecalho = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(linhaTitulo)
            addView(anunciante, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2f) })
        }
        val cabecalho = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(icone, LinearLayout.LayoutParams(dp(40f), dp(40f)).apply { marginEnd = dp(12f) })
            addView(textosCabecalho, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        val coluna = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            // 12 dp de margem; 28 dp à direita no cabeçalho para o ícone AdChoices (canto superior direito).
            setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
            addView(cabecalho, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(16f) })
            addView(molduraMidia, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12f) })
            addView(acao, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12f) })
        }

        nativeView.addView(coluna, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        nativeView.headlineView = titulo
        nativeView.advertiserView = anunciante
        nativeView.iconView = icone
        nativeView.callToActionView = acao
        addView(nativeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun aplicarCores(texto: Int, secundaria: Int, borda: Int, midia: Int, botao: Int, botaoTexto: Int) {
        titulo.setTextColor(texto)
        anunciante.setTextColor(secundaria)
        selo.setTextColor(secundaria)
        bordaSelo.setStroke(dp(1f), borda)
        fundoIcone.setColor(midia)
        fundoMidia.setColor(midia)
        fundoBotao.setColor(botao)
        acao.setTextColor(botaoTexto)
    }

    fun mostrar(anuncio: NativeAd, rotulo: String) {
        selo.text = rotulo
        if (anuncioAtual === anuncio) return
        anuncioAtual = anuncio
        titulo.text = anuncio.headline
        anunciante.text = anuncio.advertiser
        anunciante.visibility = if (anuncio.advertiser.isNullOrEmpty()) View.GONE else View.VISIBLE
        val img = anuncio.icon?.drawable
        icone.setImageDrawable(img)
        icone.visibility = if (img == null) View.GONE else View.VISIBLE
        val temMidia = anuncio.mediaContent != null
        molduraMidia.visibility = if (temMidia) View.VISIBLE else View.GONE
        val cta = anuncio.callToAction
        acao.text = cta
        acao.visibility = if (cta.isNullOrEmpty()) View.GONE else View.VISIBLE
        nativeView.registerNativeAd(anuncio, if (temMidia) midia else null)
        nativeView.contentDescription = listOfNotNull(rotulo, anuncio.headline, anuncio.body).joinToString(", ")
    }
}
