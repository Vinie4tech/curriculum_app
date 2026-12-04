package com.vinie.curriculo.feature.inicio

import android.app.Activity
import android.app.LocaleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vinie.curriculo.core.ads.Anuncios
import com.vinie.curriculo.core.ads.BannerAncorado
import com.vinie.curriculo.core.data.Aparencia
import com.vinie.curriculo.core.data.BaseCompartilhada
import com.vinie.curriculo.core.data.Metricas
import com.vinie.curriculo.core.data.Preferencias
import com.vinie.curriculo.core.data.RepositorioCurriculos
import com.vinie.curriculo.core.designsystem.t
import com.vinie.curriculo.core.model.Idiomas
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class AjustesViewModel @Inject constructor(
    val preferencias: Preferencias,
    val repositorio: RepositorioCurriculos,
    val base: BaseCompartilhada,
    val anuncios: Anuncios,
    val metricas: Metricas,
) : ViewModel() {
    fun aparencia(a: Aparencia) = viewModelScope.launch { preferencias.definirAparencia(a) }
    fun idioma(tag: String) = viewModelScope.launch { preferencias.definirIdioma(tag) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesTela(versao: String, onVoltar: () -> Unit, vm: AjustesViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val aparencia by vm.preferencias.aparencia.collectAsStateWithLifecycle(Aparencia.SISTEMA)
    val idioma by vm.preferencias.idiomaApp.collectAsStateWithLifecycle("")
    val privacidade by vm.anuncios.exigeOpcoesPrivacidade.collectAsStateWithLifecycle()
    val exibir by vm.anuncios.exibir.collectAsStateWithLifecycle()
    val livreAte by vm.anuncios.livreAte.collectAsStateWithLifecycle()
    val textoSemVideo = t("ads.free.unavailable")
    val textoPronto = t("ads.free.done")
    var escolhendoIdioma by remember { mutableStateOf(false) }
    var escolhendoAparencia by remember { mutableStateOf(false) }
    val textoImportados = t("settings.backup.done", "n" to "%d")
    val textoFalha = t("settings.backup.failed")
    LaunchedEffect(Unit) { vm.metricas.tela("ajustes") }

    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        escopo.launch(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri)?.use { it.write(vm.repositorio.backup().toByteArray()) } }
    }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        escopo.launch {
            val texto = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull() }
            val n = texto?.let { vm.repositorio.importar(it) } ?: 0
            Toast.makeText(ctx, if (n > 0) textoImportados.replace("%d", "$n") else textoFalha, Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(t("settings.app")) }, navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, t("common.back")) } }) },
        bottomBar = { BannerAncorado(vm.anuncios, exibir) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            item {
                ListItem(
                    headlineContent = { Text(t("settings.appLanguage")) },
                    supportingContent = { Text(if (idioma.isEmpty()) t("settings.appLanguage.system") else vm.base.nomeIdioma(idioma, idioma)) },
                    leadingContent = { Icon(Icons.Outlined.Language, null) },
                    modifier = Modifier.clickable { escolhendoIdioma = true },
                )
                ListItem(
                    headlineContent = { Text(t("settings.appearance")) },
                    supportingContent = { Text(t("appearance.${aparencia.chave}")) },
                    leadingContent = { Icon(Icons.Outlined.DarkMode, null) },
                    modifier = Modifier.clickable { escolhendoAparencia = true },
                )
                HorizontalDivider()
                ListItem(headlineContent = { Text(t("settings.backup.export")) }, leadingContent = { Icon(Icons.Outlined.Upload, null) },
                    modifier = Modifier.clickable { exportar.launch("curriculos-backup.json") })
                ListItem(headlineContent = { Text(t("settings.backup.import")) }, leadingContent = { Icon(Icons.Outlined.Download, null) },
                    modifier = Modifier.clickable { importar.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
                HorizontalDivider()
                if (vm.anuncios.ofereceSemAnuncios) {
                    if (livreAte > System.currentTimeMillis()) ListItem(
                        headlineContent = { Text(t("ads.free.title")) },
                        supportingContent = { Text(t("ads.free.active", "time" to DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(livreAte)))) },
                        leadingContent = { Icon(Icons.Outlined.Block, null) },
                    ) else ListItem(
                        headlineContent = { Text(t("ads.free.title")) },
                        supportingContent = { Text(t("ads.free.body")) },
                        leadingContent = { Icon(Icons.Outlined.Block, null) },
                        trailingContent = { TextButton(onClick = {
                            (ctx as? Activity)?.let { a -> vm.anuncios.assistirParaFicarSemAnuncios(a) { ok ->
                                Toast.makeText(ctx, if (ok) textoPronto else textoSemVideo, Toast.LENGTH_LONG).show()
                            } }
                        }) { Text(t("ads.free.watch")) } },
                    )
                    HorizontalDivider()
                }
                if (privacidade) ListItem(headlineContent = { Text(t("settings.privacy")) }, leadingContent = { Icon(Icons.Outlined.PrivacyTip, null) },
                    modifier = Modifier.clickable { (ctx as? Activity)?.let { vm.anuncios.mostrarOpcoesPrivacidade(it) } })
                ListItem(headlineContent = { Text(t("settings.rate")) }, leadingContent = { Icon(Icons.Outlined.StarRate, null) },
                    modifier = Modifier.clickable {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${ctx.packageName}"))) }
                    })
                ListItem(headlineContent = { Text(t("settings.dataLocal")) }, supportingContent = { Text(t("settings.version", "v" to versao)) },
                    leadingContent = { Icon(Icons.Outlined.Lock, null) })
            }
        }
    }

    if (escolhendoIdioma) {
        val opcoes = listOf("") + Idiomas.suportados
        AlertDialog(
            onDismissRequest = { escolhendoIdioma = false },
            title = { Text(t("settings.appLanguage")) },
            text = {
                LazyColumn {
                    items(opcoes) { tag ->
                        ListItem(
                            headlineContent = { Text(if (tag.isEmpty()) t("settings.appLanguage.system") else vm.base.nomeIdioma(tag, tag)) },
                            leadingContent = { RadioButton(selected = tag == idioma, onClick = null) },
                            modifier = Modifier.clickable {
                                vm.idioma(tag)
                                // Android 13+: idioma por app também nas configurações do sistema (nome do app, diálogos do sistema).
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    ctx.getSystemService(LocaleManager::class.java).applicationLocales =
                                        if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
                                }
                                escolhendoIdioma = false
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { escolhendoIdioma = false }) { Text(t("common.cancel")) } },
        )
    }
    if (escolhendoAparencia) {
        AlertDialog(
            onDismissRequest = { escolhendoAparencia = false },
            title = { Text(t("settings.appearance")) },
            text = {
                androidx.compose.foundation.layout.Column {
                    Aparencia.entries.forEach { a ->
                        ListItem(headlineContent = { Text(t("appearance.${a.chave}")) }, leadingContent = { RadioButton(selected = a == aparencia, onClick = null) },
                            modifier = Modifier.clickable { vm.aparencia(a); escolhendoAparencia = false })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { escolhendoAparencia = false }) { Text(t("common.cancel")) } },
        )
    }
}

private val Aparencia.chave: String get() = when (this) { Aparencia.SISTEMA -> "system"; Aparencia.CLARA -> "light"; Aparencia.ESCURA -> "dark" }
