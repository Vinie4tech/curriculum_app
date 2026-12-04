package com.vinie.curriculo.feature.inicio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vinie.curriculo.core.ads.Anuncios
import com.vinie.curriculo.core.ads.BannerAncorado
import com.vinie.curriculo.core.ads.NativoCartao
import com.vinie.curriculo.core.data.BaseCompartilhada
import com.vinie.curriculo.core.data.Metricas
import com.vinie.curriculo.core.data.RepositorioCurriculos
import com.vinie.curriculo.core.data.atualizadoEm
import com.vinie.curriculo.core.data.id
import com.vinie.curriculo.core.designsystem.EstadoVazio
import com.vinie.curriculo.core.designsystem.LocalTextos
import com.vinie.curriculo.core.designsystem.t
import com.vinie.curriculo.core.model.Caminho
import com.vinie.curriculo.core.model.Textos
import com.vinie.curriculo.core.model.texto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class InicioViewModel @Inject constructor(
    val repositorio: RepositorioCurriculos,
    val base: BaseCompartilhada,
    val anuncios: Anuncios,
    private val metricas: Metricas,
) : ViewModel() {
    val curriculos = repositorio.todos

    init { viewModelScope.launch { repositorio.carregar() } }

    fun aberta() { metricas.tela("inicio"); anuncios.entrarNaLista() }
    fun duplicar(id: String, sufixo: String) = viewModelScope.launch { repositorio.duplicar(id, sufixo) }
    fun excluir(id: String) = viewModelScope.launch { repositorio.excluir(id) }

    /** "🇩🇪 Alemanha · Deutsch · Tabular" */
    fun descricao(c: JsonObject, textos: Textos): String {
        val pais = base.pais(Caminho.ler(c, "meta.countryCode").texto ?: Caminho.ler(c, "meta.country").texto)
        val idioma = Caminho.ler(c, "meta.resumeLanguage").texto ?: "en"
        val modelo = Caminho.ler(c, "meta.template").texto ?: pais.perfil.modelo
        return "${pais.perfil.bandeira} ${base.nomePais(pais.codigo, textos)} · ${base.nomeIdioma(idioma, idioma)} · ${textos.t("template.$modelo")}"
    }
}

fun tituloCurriculo(c: JsonObject, textos: Textos): String =
    Caminho.ler(c, "meta.title").texto?.takeIf { it.isNotBlank() } ?: Caminho.ler(c, "basics.name").texto?.takeIf { it.isNotBlank() } ?: textos.t("home.untitled")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InicioTela(onNovo: () -> Unit, onAbrir: (String) -> Unit, onAjustes: () -> Unit, vm: InicioViewModel = hiltViewModel()) {
    val lista by vm.curriculos.collectAsStateWithLifecycle()
    val exibir by vm.anuncios.exibir.collectAsStateWithLifecycle()
    val nativo by vm.anuncios.nativo.collectAsStateWithLifecycle()
    val textos = LocalTextos.current
    var excluindo by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.aberta() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t("home.title")) },
                actions = { IconButton(onClick = onAjustes) { Icon(Icons.Outlined.Settings, t("settings.app")) } },
            )
        },
        floatingActionButton = {
            if (lista.isNotEmpty()) ExtendedFloatingActionButton(onClick = onNovo, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text(t("home.new")) })
        },
        // Sem nativo na tela (lista vazia, ainda carregando ou sem preenchimento), o banner cobre o rodapé.
        bottomBar = { if (!vm.anuncios.usaNativo || lista.isEmpty() || nativo == null) BannerAncorado(vm.anuncios, exibir) },
    ) { pad ->
        if (lista.isEmpty()) {
            EstadoVazio(Icons.Outlined.Description, t("home.empty.title"), t("home.empty.body"), Modifier.padding(pad)) {
                ExtendedFloatingActionButton(onClick = onNovo, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text(t("home.new")) })
            }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(lista, key = { _, c -> c.id }) { i, c ->
                CartaoCurriculo(
                    titulo = tituloCurriculo(c, textos),
                    descricao = vm.descricao(c, textos),
                    editado = t("home.edited", "date" to DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag(textos.idioma)).format(Date(c.atualizadoEm))),
                    onAbrir = { onAbrir(c.id) },
                    onDuplicar = { vm.duplicar(c.id, textos.t("home.duplicate")) },
                    onExcluir = { excluindo = c.id },
                )
                // Um nativo depois do primeiro currículo (ou do único).
                if (i == 0 && exibir) nativo?.let { NativoCartao(it, t("ad.label"), Modifier.padding(top = 12.dp)) }
            }
        }
    }

    excluindo?.let { id ->
        AlertDialog(
            onDismissRequest = { excluindo = null },
            text = { Text(t("home.delete.confirm")) },
            confirmButton = { TextButton(onClick = { vm.excluir(id); excluindo = null }) { Text(t("common.delete")) } },
            dismissButton = { TextButton(onClick = { excluindo = null }) { Text(t("common.cancel")) } },
        )
    }
}

@Composable
private fun CartaoCurriculo(titulo: String, descricao: String, editado: String, onAbrir: () -> Unit, onDuplicar: () -> Unit, onExcluir: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    ElevatedCard(Modifier.fillMaxWidth().clickable(onClick = onAbrir)) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                Text(descricao, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(editado, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, null) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(t("home.duplicate")) }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) }, onClick = { menu = false; onDuplicar() })
                    DropdownMenuItem(text = { Text(t("common.delete")) }, leadingIcon = { Icon(Icons.Outlined.Delete, null) }, onClick = { menu = false; onExcluir() })
                }
            }
        }
    }
}
