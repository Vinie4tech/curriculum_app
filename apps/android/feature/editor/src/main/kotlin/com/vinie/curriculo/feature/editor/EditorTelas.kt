package com.vinie.curriculo.feature.editor

import com.vinie.curriculo.core.ads.BannerAncorado
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vinie.curriculo.core.data.Pais
import com.vinie.curriculo.core.designsystem.LocalTextos
import com.vinie.curriculo.core.designsystem.icone
import com.vinie.curriculo.core.designsystem.t
import com.vinie.curriculo.core.model.Caminho
import com.vinie.curriculo.core.model.Idiomas
import com.vinie.curriculo.core.model.SecaoSpec
import com.vinie.curriculo.core.model.json
import com.vinie.curriculo.core.model.texto
import kotlinx.serialization.json.JsonObject

/** Banner ancorado no rodapé do editor. O teclado o cobre (a tela não redimensiona), então nunca fica colado aos campos. */
@Composable
private fun Rodape(vm: EditorViewModel) {
    val exibir by vm.anuncios.exibir.collectAsStateWithLifecycle()
    BannerAncorado(vm.anuncios, exibir)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Barra(titulo: String, onVoltar: () -> Unit, acoes: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(titulo, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, t("common.back")) } },
        actions = { acoes() },
    )
}

/** Visão geral: cartões das seções na ordem do PDF, dicas do país e o botão da prévia. Sem anúncios. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorTela(id: String, onVoltar: () -> Unit, onSecao: (String) -> Unit, onConfig: () -> Unit, onPrevia: () -> Unit, vm: EditorViewModel = hiltViewModel()) {
    val c by vm.observar(id).collectAsStateWithLifecycle(null)
    val textos = LocalTextos.current
    var adicionando by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.metricas.tela("editor") }
    val cv = c ?: return
    val perfil = vm.perfil(cv)
    Scaffold(
        topBar = {
            Barra(Caminho.ler(cv, "meta.title").texto ?: t("home.untitled"), onVoltar) {
                IconButton(onClick = onConfig) { Icon(Icons.Outlined.Tune, t("editor.settings")) }
            }
        },
        bottomBar = { Rodape(vm) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = onPrevia, icon = { Icon(Icons.Outlined.Visibility, null) }, text = { Text(t("editor.preview")) }) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth().clickable(onClick = onConfig), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        val pais = vm.base.pais(Caminho.ler(cv, "meta.countryCode").texto)
                        Text("${perfil.bandeira} ${vm.nomePais(cv, textos)} · ${vm.base.nomeIdioma(vm.idiomaCurriculo(cv), textos.idioma)} · ${t("template." + (Caminho.ler(cv, "meta.template").texto ?: perfil.modelo))}",
                            style = MaterialTheme.typography.titleSmall)
                        perfil.dicas.take(3).forEach { d ->
                            Row(Modifier.padding(top = 6.dp)) {
                                Icon(Icons.Outlined.Lightbulb, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(t("tip.$d"), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        // Só quando a lista do perfil ainda não traz essa dica (o perfil Internacional já traz).
                        if ((pais.internacional || perfil.dicas.isEmpty()) && "intl.english" !in perfil.dicas.take(3)) Text(t("tip.intl.english"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            items(vm.secoes(cv), key = { it.id }) { s ->
                ElevatedCard(Modifier.fillMaxWidth().clickable { onSecao(s.id) }) {
                    ListItem(
                        headlineContent = { Text(t(s.title), fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(vm.resumo(cv, s, textos), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Icon(icone(s.icon["android"]), null, tint = MaterialTheme.colorScheme.primary) },
                    )
                }
            }
            val faltam = vm.secoesParaAdicionar(cv)
            if (faltam.isNotEmpty()) item {
                Box {
                    OutlinedButton(onClick = { adicionando = true }, Modifier.fillMaxWidth()) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.size(6.dp)); Text(t("common.add")) }
                    DropdownMenu(expanded = adicionando, onDismissRequest = { adicionando = false }) {
                        faltam.forEach { s -> DropdownMenuItem(text = { Text(t(s.title)) }, leadingIcon = { Icon(icone(s.icon["android"]), null) },
                            onClick = { adicionando = false; vm.adicionarSecao(id, s.id); onSecao(s.id) }) }
                    }
                }
            }
        }
    }
}

/** Seção de formulário (contato, resumo, dados pessoais…) ou de lista (experiência, formação…). */
@Composable
fun SecaoTela(id: String, secaoId: String, onVoltar: () -> Unit, onItem: (Int) -> Unit, vm: EditorViewModel = hiltViewModel()) {
    val c by vm.observar(id).collectAsStateWithLifecycle(null)
    val textos = LocalTextos.current
    val s = vm.secao(secaoId) ?: return
    val cv = c ?: return
    LaunchedEffect(Unit) { vm.metricas.tela("secao_$secaoId") }
    val ctx = ContextoCampo(vm.base, vm.perfil(cv), vm.preset(cv), vm.textosCurriculo(cv), vm.nomePais(cv, textos))
    if (!s.lista) {
        Scaffold(topBar = { Barra(t(s.title), onVoltar) }, bottomBar = { Rodape(vm) }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
                s.fields.filter { vm.campoVisivel(it, cv) }.forEach { f ->
                    CampoEditor(f, Caminho.ler(cv, f.path), ctx, "$id/${f.path}") { v -> vm.gravar(id, f.path, v) }
                }
                Spacer(Modifier.height(48.dp))
            }
        }
        return
    }
    val itens = vm.itens(cv, s)
    Scaffold(
        topBar = { Barra(t(s.title), onVoltar) },
        bottomBar = { Rodape(vm) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { onItem(vm.novoItem(id, cv, s)) }, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text(t("common.add")) }) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(itens) { i, item ->
                ElevatedCard(Modifier.fillMaxWidth().clickable { onItem(i) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ListItem(
                            headlineContent = { Text(vm.tituloItem(item, s, textos).ifBlank { "—" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(vm.subtituloItem(item, s, textos), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.weight(1f),
                        )
                        Column {
                            if (i > 0) IconButton(onClick = { vm.moverItem(id, s, i, i - 1) }) { Icon(Icons.Outlined.ArrowUpward, null) }
                            if (i < itens.lastIndex) IconButton(onClick = { vm.moverItem(id, s, i, i + 1) }) { Icon(Icons.Outlined.ArrowDownward, null) }
                        }
                    }
                }
            }
        }
    }
}

/** Um item da lista (uma experiência, uma formação…). Item vazio é descartado ao voltar. */
@Composable
fun ItemTela(id: String, secaoId: String, indice: Int, onVoltar: () -> Unit, vm: EditorViewModel = hiltViewModel()) {
    val c by vm.observar(id).collectAsStateWithLifecycle(null)
    val textos = LocalTextos.current
    val s = vm.secao(secaoId) ?: return
    var excluindo by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { vm.limparVazios(id, s) } }
    val cv = c ?: return
    val item = vm.itens(cv, s).getOrNull(indice) ?: return
    val ctx = ContextoCampo(vm.base, vm.perfil(cv), vm.preset(cv), vm.textosCurriculo(cv), vm.nomePais(cv, textos), item)
    Scaffold(topBar = {
        Barra(t(s.title), onVoltar) { IconButton(onClick = { excluindo = true }) { Icon(Icons.Outlined.Delete, t("common.delete")) } }
    }, bottomBar = { Rodape(vm) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
            s.fields.filter { vm.campoVisivel(it, cv, item) }.forEach { f ->
                CampoEditor(f, Caminho.ler(item, f.path), ctx, "$id/$secaoId/$indice/${f.path}") { v -> vm.gravarItem(id, s, indice, f.path, v) }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = onVoltar, Modifier.fillMaxWidth()) { Text(t("common.done")) }
            Spacer(Modifier.height(48.dp))
        }
    }
    if (excluindo) AlertDialog(
        onDismissRequest = { excluindo = false },
        text = { Text(t("common.delete") + "?") },
        confirmButton = { TextButton(onClick = { excluindo = false; vm.removerItem(id, s, indice); onVoltar() }) { Text(t("common.delete")) } },
        dismissButton = { TextButton(onClick = { excluindo = false }) { Text(t("common.cancel")) } },
    )
}

private val CORES = listOf("#1f4e79", "#0f766e", "#7c2d12", "#5b21b6", "#be123c", "#111827")

/** País, idioma do currículo, modelo, papel e cor. Trocar o país muda as regras do perfil na hora. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfigTela(id: String, onVoltar: () -> Unit, vm: EditorViewModel = hiltViewModel()) {
    val c by vm.observar(id).collectAsStateWithLifecycle(null)
    val textos = LocalTextos.current
    var escolhendoPais by remember { mutableStateOf(false) }
    val cv = c ?: return
    val perfil = vm.perfil(cv)
    val idioma = vm.idiomaCurriculo(cv)
    Scaffold(topBar = { Barra(t("editor.settings"), onVoltar) }, bottomBar = { Rodape(vm) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            var titulo by remember { mutableStateOf(Caminho.ler(cv, "meta.title").texto.orEmpty()) }
            OutlinedTextField(titulo, { titulo = it; vm.gravar(id, "meta.title", it.json()) }, Modifier.fillMaxWidth(), label = { Text(t("settings.title")) }, singleLine = true)

            Text(t("settings.country"), style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = { escolhendoPais = true }, Modifier.fillMaxWidth()) { Text("${perfil.bandeira}  ${vm.nomePais(cv, textos)}") }

            Text(t("settings.resumeLanguage"), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (perfil.idiomas + Idiomas.suportados.filterNot { it in perfil.idiomas }).forEach { tag ->
                    FilterChip(selected = tag == idioma, onClick = { vm.gravar(id, "meta.resumeLanguage", tag.json()) },
                        label = { Text(vm.base.nomeIdioma(tag, tag), fontWeight = if (tag in perfil.idiomas) FontWeight.Bold else null) })
                }
            }

            Text(t("settings.template"), style = MaterialTheme.typography.titleSmall)
            val modelo = Caminho.ler(cv, "meta.template").texto ?: perfil.modelo
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("classic", "modern", "compact", "tabular", "executive").forEach { m ->
                    FilterChip(selected = m == modelo, onClick = { vm.gravar(id, "meta.template", m.json()) }, label = { Text(t("template.$m")) })
                }
            }
            Text("✓ " + t("template.atsSafe"), style = MaterialTheme.typography.bodySmall, color = Color(0xFF2E7D32))

            Text(t("settings.paper"), style = MaterialTheme.typography.titleSmall)
            val papel = Caminho.ler(cv, "meta.paper").texto
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = papel == null, onClick = { vm.gravar(id, "meta.paper", null) }, label = { Text(t("settings.paper.auto", "paper" to perfil.papel)) })
                listOf("A4", "Letter").forEach { p -> FilterChip(selected = papel == p, onClick = { vm.gravar(id, "meta.paper", p.json()) }, label = { Text(p) }) }
            }

            if (modelo == "modern") {
                Text(t("settings.accent"), style = MaterialTheme.typography.titleSmall)
                val acento = Caminho.ler(cv, "meta.accent").texto ?: CORES.first()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CORES.forEach { hex ->
                        Surface(Modifier.size(36.dp).clickable { vm.gravar(id, "meta.accent", hex.json()) }, shape = CircleShape,
                            color = Color(android.graphics.Color.parseColor(hex)), border = if (hex == acento) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null) {}
                    }
                }
            }
        }
    }
    if (escolhendoPais) {
        var busca by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { escolhendoPais = false },
            title = { OutlinedTextField(busca, { busca = it }, placeholder = { Text(t("common.search")) }, singleLine = true) },
            text = {
                val lista = vm.base.paises.map { it to vm.base.nomePais(it.codigo, textos) }.filter { busca.isBlank() || it.second.contains(busca.trim(), ignoreCase = true) }.sortedBy { if (it.first.internacional) "" else it.second }
                LazyColumn(Modifier.height(420.dp)) {
                    items(lista, key = { it.first.codigo }) { (p, nome) ->
                        ListItem(headlineContent = { Text(nome) }, leadingContent = { Text(p.perfil.bandeira) }, modifier = Modifier.clickable {
                            vm.editar(id) { atual -> mudarPais(atual, p) }
                            escolhendoPais = false
                        })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { escolhendoPais = false }) { Text(t("common.cancel")) } },
        )
    }
}

/** Troca de país: perfil, código e modelo padrão do novo perfil; o idioma muda só se o atual não é usual lá. */
private fun mudarPais(c: JsonObject, p: Pais): JsonObject {
    var r = Caminho.gravar(c, "meta.country", p.perfil.id.json())
    r = Caminho.gravar(r, "meta.countryCode", p.codigo.json())
    r = Caminho.gravar(r, "meta.template", p.perfil.modelo.json())
    if (Caminho.ler(r, "meta.resumeLanguage").texto !in p.perfil.idiomas) r = Caminho.gravar(r, "meta.resumeLanguage", p.perfil.idiomas.first().json())
    if (!p.internacional) r = Caminho.gravar(r, "basics.location.countryCode", p.codigo.json())
    return r
}

@Suppress("unused")
private fun SecaoSpec.chaveIcone() = icon["android"]
