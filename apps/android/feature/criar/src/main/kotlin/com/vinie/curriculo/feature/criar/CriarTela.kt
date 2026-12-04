package com.vinie.curriculo.feature.criar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.vinie.curriculo.core.data.BaseCompartilhada
import com.vinie.curriculo.core.data.FabricaCurriculo
import com.vinie.curriculo.core.data.Metricas
import com.vinie.curriculo.core.data.Pais
import com.vinie.curriculo.core.data.RepositorioCurriculos
import com.vinie.curriculo.core.data.id
import com.vinie.curriculo.core.designsystem.LocalTextos
import com.vinie.curriculo.core.designsystem.icone
import com.vinie.curriculo.core.designsystem.t
import com.vinie.curriculo.core.model.Idiomas
import com.vinie.curriculo.core.model.Textos
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import com.vinie.curriculo.core.ads.Anuncios
import com.vinie.curriculo.core.ads.BannerAncorado
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import javax.inject.Inject

@HiltViewModel
class CriarViewModel @Inject constructor(
    val base: BaseCompartilhada,
    private val repositorio: RepositorioCurriculos,
    private val metricas: Metricas,
    val anuncios: Anuncios,
) : ViewModel() {
    /** Países ordenados pelo nome no idioma do app; o do aparelho e o "Internacional" no topo. */
    fun paises(textos: Textos, busca: String): List<Pais> {
        val local = Locale.getDefault().country
        val col = Collator.getInstance(Locale.forLanguageTag(textos.idioma))
        val todos = base.paises.sortedWith(compareBy<Pais> { if (it.codigo == local) 0 else if (it.internacional) 1 else 2 }.thenBy(col) { base.nomePais(it.codigo, textos) })
        if (busca.isBlank()) return todos
        val b = busca.trim().lowercase()
        return todos.filter { base.nomePais(it.codigo, textos).lowercase().contains(b) || it.codigo.lowercase() == b }
    }

    suspend fun criar(pais: Pais, idioma: String, area: String, nivel: String, textosApp: Textos): String {
        val preset = base.preset(area)
        val titulo = "${textosApp.t("area.$area")} · ${base.nomePais(pais.codigo, textosApp)}"
        val c = repositorio.salvar(FabricaCurriculo.novo(pais, idioma, preset, nivel, base.textos(idioma), titulo))
        metricas.evento("curriculo_criado", mapOf("pais" to pais.codigo, "perfil" to pais.perfil.id, "idioma" to idioma, "area" to area, "nivel" to nivel))
        return c.id
    }
}

/** Bandeira do país pelo código ISO (indicadores regionais). */
fun bandeira(codigo: String): String =
    if (codigo.length != 2) "🌐" else codigo.uppercase().map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CriarTela(onCancelar: () -> Unit, onCriado: (String) -> Unit, vm: CriarViewModel = hiltViewModel()) {
    val textos = LocalTextos.current
    val escopo = rememberCoroutineScope()
    var passo by remember { mutableStateOf(0) }
    var pais by remember { mutableStateOf<Pais?>(null) }
    var idioma by remember { mutableStateOf<String?>(null) }
    var area by remember { mutableStateOf<String?>(null) }
    var nivel by remember { mutableStateOf<String?>(null) }
    var busca by remember { mutableStateOf("") }
    var criando by remember { mutableStateOf(false) }
    val voltar: () -> Unit = { if (passo == 0) onCancelar() else passo -= 1 }
    BackHandler(onBack = voltar)

    val titulos = listOf("new.country.title", "new.language.title", "new.area.title", "new.level.title")
    Scaffold(topBar = {
        Column {
            TopAppBar(title = { Text(t(titulos[passo])) }, navigationIcon = { IconButton(onClick = voltar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, t("common.back")) } })
            LinearProgressIndicator(progress = { (passo + 1) / 4f }, modifier = Modifier.fillMaxWidth())
        }
    }, bottomBar = {
        val exibir by vm.anuncios.exibir.collectAsStateWithLifecycle()
        BannerAncorado(vm.anuncios, exibir)
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            when (passo) {
                0 -> {
                    OutlinedTextField(busca, { busca = it }, Modifier.fillMaxWidth().padding(16.dp), placeholder = { Text(t("common.search")) },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true)
                    LazyColumn(Modifier.weight(1f)) {
                        items(vm.paises(textos, busca), key = { it.codigo }) { p ->
                            ListItem(
                                headlineContent = { Text(vm.base.nomePais(p.codigo, textos)) },
                                leadingContent = { Text(if (p.internacional) "🌐" else bandeira(p.codigo), style = MaterialTheme.typography.headlineSmall) },
                                modifier = Modifier.clickable {
                                    pais = p
                                    idioma = p.perfil.idiomas.first()
                                    passo = 1
                                },
                            )
                        }
                    }
                }
                1 -> {
                    val p = pais!!
                    val recomendados = p.perfil.idiomas
                    Column(Modifier.weight(1f).padding(16.dp)) {
                        Text(t("new.language.hint", "country" to vm.base.nomePais(p.codigo, textos), "languages" to recomendados.joinToString(", ") { vm.base.nomeIdioma(it, textos.idioma) }),
                            style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(16.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (recomendados + Idiomas.suportados.filterNot { it in recomendados }).forEach { tag ->
                                FilterChip(selected = idioma == tag, onClick = { idioma = tag },
                                    label = { Text(vm.base.nomeIdioma(tag, tag), fontWeight = if (tag in recomendados) FontWeight.Bold else null) })
                            }
                        }
                    }
                    Button(onClick = { passo = 2 }, Modifier.fillMaxWidth().padding(16.dp), enabled = idioma != null) { Text(t("common.next")) }
                }
                2 -> LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.weight(1f), contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(vm.base.presets.presets, key = { it.id }) { preset ->
                        OutlinedCard(Modifier.fillMaxWidth().clickable { area = preset.id; passo = 3 }) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(icone(preset.icon["android"]), null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(8.dp))
                                Text(t("area.${preset.id}"), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(Modifier.weight(1f)) {
                        items(vm.base.presets.levels) { n ->
                            ListItem(headlineContent = { Text(t("level.$n")) }, leadingContent = { RadioButton(selected = nivel == n, onClick = null) },
                                modifier = Modifier.clickable { nivel = n })
                            HorizontalDivider()
                        }
                    }
                    Button(
                        onClick = {
                            criando = true
                            escopo.launch { onCriado(vm.criar(pais!!, idioma!!, area!!, nivel!!, textos)) }
                        },
                        modifier = Modifier.fillMaxWidth().padding(16.dp), enabled = nivel != null && !criando,
                    ) { Text(t("new.create")) }
                }
            }
        }
    }
}
