package com.vinie.curriculo.feature.previa

import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vinie.curriculo.core.ads.Anuncios
import com.vinie.curriculo.core.ads.BannerAncorado
import com.vinie.curriculo.core.data.BaseCompartilhada
import com.vinie.curriculo.core.data.Metricas
import com.vinie.curriculo.core.data.RepositorioCurriculos
import com.vinie.curriculo.core.designsystem.LocalTextos
import com.vinie.curriculo.core.designsystem.SeloNota
import com.vinie.curriculo.core.designsystem.corNota
import com.vinie.curriculo.core.designsystem.t
import com.vinie.curriculo.core.model.Caminho
import com.vinie.curriculo.core.model.texto
import com.vinie.curriculo.core.render.MotorCurriculo
import com.vinie.curriculo.core.render.ResultadoAts
import com.vinie.curriculo.core.render.ResultadoVaga
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import java.io.File
import javax.inject.Inject

@HiltViewModel
class PreviaViewModel @Inject constructor(
    val base: BaseCompartilhada,
    val repositorio: RepositorioCurriculos,
    val anuncios: Anuncios,
    val metricas: Metricas,
) : ViewModel()

/** Nome do arquivo: "Ana_Souza_Curriculo.pdf" (sem caracteres que quebram anexos de e-mail). */
private fun nomeArquivo(c: JsonObject, rotulo: String): String {
    val nome = Caminho.ler(c, "basics.name").texto.orEmpty()
    val base = listOf(nome, rotulo).filter { it.isNotBlank() }.joinToString(" ")
    return base.replace(Regex("""[\\/:*?"<>|\s]+"""), "_").trim('_').ifEmpty { "CV" }.take(80)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviaTela(id: String, onVoltar: () -> Unit, vm: PreviaViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val textos = LocalTextos.current
    val escopo = rememberCoroutineScope()
    val c by vm.repositorio.observar(id).collectAsStateWithLifecycle(null)
    val motor = remember { MotorCurriculo(ctx, vm.base) }
    DisposableEffect(Unit) { onDispose { motor.destruir() } }
    var aba by remember { mutableStateOf(0) }
    var paginas by remember { mutableStateOf(1) }
    var papel by remember { mutableStateOf("A4") }
    var ats by remember { mutableStateOf<ResultadoAts?>(null) }
    var vaga by remember { mutableStateOf("") }
    var resultadoVaga by remember { mutableStateOf<ResultadoVaga?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    val falhou = t("preview.exportFailed")
    val copiado = t("preview.copied")
    LaunchedEffect(Unit) { vm.metricas.tela("previa") }
    var intersticialNaVolta by remember { mutableStateOf(false) }
    val ciclo = LocalLifecycleOwner.current
    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME && intersticialNaVolta) {
                intersticialNaVolta = false
                (ctx as? Activity)?.let { vm.anuncios.talvezMostrarIntersticial(it, "exportar_pdf") }
            }
        }
        ciclo.lifecycle.addObserver(obs)
        onDispose { ciclo.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(c) {
        val cv = c ?: return@LaunchedEffect
        val r = motor.chamar("renderizar", motor.payload(cv, textos, previa = true))
        paginas = r["paginas"].texto?.toIntOrNull() ?: 1
        papel = r["papel"].texto ?: "A4"
        ats = ResultadoAts.de(motor.chamar("verificar", motor.payload(cv, textos, previa = true)))
    }

    var introPremiado by remember { mutableStateOf(false) }

    fun gerarECompartilhar(comIntersticial: Boolean) {
        val cv = c ?: return
        ocupado = true
        escopo.launch {
            // Renderiza sem as marcas de quebra da prévia; depois volta à prévia.
            motor.chamar("renderizar", motor.payload(cv, textos, previa = false))
            val pasta = File(ctx.cacheDir, "pdf").apply { deleteRecursively(); mkdirs() }
            val arquivo = File(pasta, nomeArquivo(cv, vm.base.textos(Caminho.ler(cv, "meta.resumeLanguage").texto ?: "en").t("documentTitle")) + ".pdf")
            val ok = motor.exportarPdf(arquivo, papel)
            motor.chamar("renderizar", motor.payload(cv, textos, previa = true))
            ocupado = false
            if (!ok) {
                (ctx as? Activity)?.let { motor.imprimirPeloSistema(it, arquivo.nameWithoutExtension, papel) } ?: Toast.makeText(ctx, falhou, Toast.LENGTH_LONG).show()
                return@launch
            }
            vm.metricas.evento("pdf_exportado", mapOf("perfil" to (Caminho.ler(cv, "meta.country").texto ?: ""), "paginas" to paginas))
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", arquivo)
            val envio = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // Sem premiado antes, o intersticial fica para a volta do compartilhamento (nunca por cima da folha de envio).
            intersticialNaVolta = comIntersticial
            ctx.startActivity(Intent.createChooser(envio, null))
        }
    }

    /** Compartilhar: premiado antes (assistir libera o envio; dá para cancelar) ou, sem ele, intersticial na volta. */
    fun exportar() {
        if (c == null || ocupado) return
        if (vm.anuncios.premiadoAntesDeCompartilhar()) introPremiado = true else gerarECompartilhar(comIntersticial = true)
    }

    if (introPremiado) IntroPremiado(
        aoCancelar = { introPremiado = false; vm.anuncios.cancelouPremiado() },
        aoComecar = {
            introPremiado = false
            val a = ctx as? Activity
            if (a == null) gerarECompartilhar(comIntersticial = false)
            else vm.anuncios.mostrarAntesDeCompartilhar(a) { liberado -> if (liberado) gerarECompartilhar(comIntersticial = false) }
        },
    )

    fun copiarTexto() {
        val cv = c ?: return
        escopo.launch {
            val texto = motor.chamar("texto", motor.payload(cv, textos, previa = false))["texto"].texto.orEmpty()
            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("CV", texto))
            Toast.makeText(ctx, copiado, Toast.LENGTH_LONG).show()
            vm.metricas.evento("texto_copiado")
        }
    }

    Scaffold(topBar = {
        Column {
            TopAppBar(
                title = { Text(t("editor.preview")) },
                navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, t("common.back")) } },
                actions = {
                    IconButton(onClick = ::copiarTexto) { Icon(Icons.Outlined.ContentCopy, t("preview.copyText")) }
                    IconButton(onClick = ::exportar, enabled = !ocupado) { Icon(Icons.Outlined.PictureAsPdf, t("preview.exportPdf")) }
                },
            )
            if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
            TabRow(selectedTabIndex = aba) {
                Tab(selected = aba == 0, onClick = { aba = 0 }, text = { Text(t("preview.pages", "n" to paginas)) })
                Tab(selected = aba == 1, onClick = { aba = 1 }, text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("ats.title"))
                        ats?.let { Spacer(Modifier.width(6.dp)); Text("${it.pontuacao}", color = corNota(it.pontuacao), fontWeight = FontWeight.Bold) }
                    }
                })
            }
        }
    }, bottomBar = {
        val exibir by vm.anuncios.exibir.collectAsStateWithLifecycle()
        BannerAncorado(vm.anuncios, exibir)
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            // A WebView fica sempre na árvore (o PDF sai dela). Na aba ATS fica invisível: View nativa não é recortada pelo Compose.
            AndroidView({ motor.webView }, if (aba == 0) Modifier.weight(1f).fillMaxWidth() else Modifier.height(1.dp).fillMaxWidth(),
                update = { it.visibility = if (aba == 0) android.view.View.VISIBLE else android.view.View.INVISIBLE })
            if (aba == 0) {
                Button(onClick = ::exportar, enabled = !ocupado, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Icon(Icons.Outlined.PictureAsPdf, null); Spacer(Modifier.width(8.dp)); Text(t("preview.share"))
                }
            } else {
                AbaAts(ats, vaga, { vaga = it }, resultadoVaga) {
                    val cv = c ?: return@AbaAts
                    escopo.launch {
                        resultadoVaga = ResultadoVaga.de(motor.chamar("compararVaga", motor.payload(cv, textos, previa = true, vaga = vaga)))
                        vm.metricas.evento("vaga_comparada", mapOf("percentual" to (resultadoVaga?.percentual ?: 0)))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbaAts(ats: ResultadoAts?, vaga: String, aoMudarVaga: (String) -> Unit, resultado: ResultadoVaga?, aoComparar: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ats != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SeloNota(ats.pontuacao)
                Spacer(Modifier.width(12.dp))
                Text(if (ats.itens.none { it.nivel != "dica" }) t("ats.allGood") else t("ats.title"), style = MaterialTheme.typography.titleMedium)
            }
            ats.itens.forEach { item ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        val cor = when (item.nivel) { "erro" -> Color(0xFFC62828); "aviso" -> Color(0xFFB26A00); else -> MaterialTheme.colorScheme.primary }
                        Text(t("ats.level.${item.nivel}"), color = cor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(item.texto, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(t("ats.job.title"), style = MaterialTheme.typography.titleMedium)
        Text(t("ats.job.hint"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(vaga, aoMudarVaga, Modifier.fillMaxWidth(), minLines = 5, maxLines = 12)
        Button(onClick = aoComparar, enabled = vaga.isNotBlank()) { Text(t("ats.job.compare")) }
        resultado?.let { r ->
            Text(t("ats.job.match", "n" to r.percentual), style = MaterialTheme.typography.titleMedium, color = corNota(r.percentual))
            if (r.faltando.isNotEmpty()) {
                Text(t("ats.job.missing"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { r.faltando.forEach { SuggestionChip(onClick = {}, label = { Text(it) }) } }
            }
            if (r.presentes.isNotEmpty()) {
                Text(t("ats.job.present"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { r.presentes.forEach { SuggestionChip(onClick = {}, label = { Text("✓ $it") }) } }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

/** Introdução do premiado (política do formato): diz o que vem e o que se ganha, conta 3 s e deixa cancelar. */
@Composable
private fun IntroPremiado(aoCancelar: () -> Unit, aoComecar: () -> Unit) {
    var restante by remember { mutableStateOf(3) }
    LaunchedEffect(Unit) {
        while (restante > 0) { kotlinx.coroutines.delay(1000); restante-- }
        aoComecar()
    }
    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text(t("ads.share.title")) },
        text = { Text(t("ads.share.body", "n" to restante)) },
        confirmButton = { TextButton(onClick = aoComecar) { Text(t("ads.share.watch")) } },
        dismissButton = { TextButton(onClick = aoCancelar) { Text(t("common.cancel")) } },
    )
}
