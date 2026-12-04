package com.vinie.curriculo.feature.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vinie.curriculo.core.data.BaseCompartilhada
import com.vinie.curriculo.core.designsystem.Aviso
import com.vinie.curriculo.core.designsystem.t
import com.vinie.curriculo.core.model.CampoSpec
import com.vinie.curriculo.core.model.EstadoCampo
import com.vinie.curriculo.core.model.Perfil
import com.vinie.curriculo.core.model.Preset
import com.vinie.curriculo.core.model.Textos
import com.vinie.curriculo.core.model.booleano
import com.vinie.curriculo.core.model.json
import com.vinie.curriculo.core.model.texto
import com.vinie.curriculo.core.model.textos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.ByteArrayOutputStream
import kotlin.math.max

/** O que um campo precisa saber além do próprio valor. */
class ContextoCampo(
    val base: BaseCompartilhada,
    val perfil: Perfil,
    val preset: Preset,
    /** Textos no idioma do currículo: exemplos, verbos, competências comportamentais. */
    val textosCurriculo: Textos,
    val nomePais: String,
    val item: JsonObject? = null,
)

/** Desenha um campo de shared/editor.json. [chave] identifica o campo (o estado local recomeça se mudar). */
@Composable
fun CampoEditor(spec: CampoSpec, valor: JsonElement?, ctx: ContextoCampo, chave: String, aoMudar: (JsonElement?) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        when (spec.type) {
            "multiline" -> CampoTexto(spec, valor, chave, aoMudar, linhas = 5)
            "month" -> CampoData(spec, valor, chave, aoMudar, mes = true)
            "date" -> CampoData(spec, valor, chave, aoMudar, mes = false)
            "bool" -> CampoBool(spec, valor, aoMudar)
            "tristate" -> CampoTres(spec, valor, aoMudar)
            "choice" -> CampoEscolha(spec, valor, aoMudar, spec.options.map { it to t((spec.optionLabel ?: "") + it) })
            "language" -> CampoEscolha(spec, valor, aoMudar,
                ctx.base.editor.languageCodes.map { it to ctx.base.nomeIdioma(it, ctx.textosCurriculo.idioma) }.sortedBy { it.second })
            "photo" -> CampoFoto(spec, valor, aoMudar)
            "bullets" -> CampoTopicos(spec, valor, ctx, chave, aoMudar)
            "tags" -> CampoEtiquetas(spec, valor, ctx, chave, aoMudar)
            else -> CampoTexto(spec, valor, chave, aoMudar)
        }
        if (spec.type == "text" && spec.suggestionsFrom == "presetCertificates" && valor == null && ctx.preset.certificates.isNotEmpty()) {
            Sugestoes(ctx.preset.certificates) { aoMudar(it.json()) }
        }
        when (spec.profileField?.let { ctx.perfil.campo(it) }) {
            EstadoCampo.DISCOURAGED -> Aviso(t("personal.discouraged", "country" to ctx.nomePais), forte = true)
            EstadoCampo.RECOMMENDED -> if (valor == null || valor.texto == "") Aviso(t("personal.recommended", "country" to ctx.nomePais))
            else -> Unit
        }
    }
}

@Composable
private fun CampoTexto(spec: CampoSpec, valor: JsonElement?, chave: String, aoMudar: (JsonElement?) -> Unit, linhas: Int = 1) {
    var texto by remember(chave) { mutableStateOf(valor.texto.orEmpty()) }
    val teclado = when (spec.type) {
        "email" -> KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
        "phone" -> KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next)
        "url" -> KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)
        else -> KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (linhas > 1) ImeAction.Default else ImeAction.Next)
    }
    OutlinedTextField(
        value = texto,
        onValueChange = { texto = it; aoMudar(it.json()) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(t(spec.label) + if (spec.required) " *" else "") },
        supportingText = spec.hint?.let { h -> { Text(t(h)) } },
        singleLine = linhas == 1,
        minLines = linhas,
        keyboardOptions = teclado,
    )
}

/** Mês (MM/AAAA → "AAAA-MM") ou data (DD/MM/AAAA → "AAAA-MM-DD"). Grava só quando completo ou vazio. */
@Composable
private fun CampoData(spec: CampoSpec, valor: JsonElement?, chave: String, aoMudar: (JsonElement?) -> Unit, mes: Boolean) {
    fun exibir(v: String?): String {
        val p = v?.split('-') ?: return ""
        return if (mes) listOfNotNull(p.getOrNull(1), p.getOrNull(0)).joinToString("/") else listOfNotNull(p.getOrNull(2), p.getOrNull(1), p.getOrNull(0)).joinToString("/")
    }
    var texto by remember(chave) { mutableStateOf(exibir(valor.texto)) }
    val mascara = if (mes) "MM/AAAA" else "DD/MM/AAAA"
    OutlinedTextField(
        value = texto,
        onValueChange = { novo ->
            val d = novo.filter(Char::isDigit).take(if (mes) 6 else 8)
            texto = when {
                mes -> if (d.length > 2) d.take(2) + "/" + d.drop(2) else d
                d.length > 4 -> d.take(2) + "/" + d.substring(2, 4) + "/" + d.drop(4)
                d.length > 2 -> d.take(2) + "/" + d.drop(2)
                else -> d
            }
            when {
                d.isEmpty() -> aoMudar(null)
                mes && d.length == 6 && d.take(2).toInt() in 1..12 -> aoMudar("${d.drop(2)}-${d.take(2)}".json())
                !mes && d.length == 8 && d.substring(2, 4).toInt() in 1..12 && d.take(2).toInt() in 1..31 -> aoMudar("${d.drop(4)}-${d.substring(2, 4)}-${d.take(2)}".json())
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(t(spec.label)) },
        placeholder = { Text(mascara) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
    )
}

@Composable
private fun CampoBool(spec: CampoSpec, valor: JsonElement?, aoMudar: (JsonElement?) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(t(spec.label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = valor.booleano == true, onCheckedChange = { aoMudar(if (it) true.json() else null) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampoTres(spec: CampoSpec, valor: JsonElement?, aoMudar: (JsonElement?) -> Unit) {
    Text(t(spec.label), style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(4.dp))
    val opcoes = listOf(null to t("common.notSet"), true to t("common.yes"), false to t("common.no"))
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        opcoes.forEachIndexed { i, (v, rotulo) ->
            SegmentedButton(selected = valor.booleano == v, onClick = { aoMudar(v.json()) }, shape = SegmentedButtonDefaults.itemShape(i, opcoes.size)) { Text(rotulo) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampoEscolha(spec: CampoSpec, valor: JsonElement?, aoMudar: (JsonElement?) -> Unit, opcoes: List<Pair<String, String>>) {
    var aberto by remember { mutableStateOf(false) }
    val atual = opcoes.firstOrNull { it.first == valor.texto }?.second ?: valor.texto.orEmpty()
    ExposedDropdownMenuBox(expanded = aberto, onExpandedChange = { aberto = it }) {
        OutlinedTextField(
            value = atual, onValueChange = {}, readOnly = true,
            label = { Text(t(spec.label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = aberto) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            if (!spec.required) DropdownMenuItem(text = { Text(t("common.notSet")) }, onClick = { aoMudar(null); aberto = false })
            opcoes.forEach { (v, rotulo) -> DropdownMenuItem(text = { Text(rotulo) }, onClick = { aoMudar(v.json()); aberto = false }) }
        }
    }
}

/** Foto reduzida para 600 px (JPEG 85) e guardada no próprio JSON como data URL: o backup leva tudo junto. */
@Composable
private fun CampoFoto(spec: CampoSpec, valor: JsonElement?, aoMudar: (JsonElement?) -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val dataUrl = valor.texto
    val imagem = remember(dataUrl) {
        dataUrl?.substringAfter("base64,", "")?.takeIf { it.isNotEmpty() }?.let { b ->
            runCatching { Base64.decode(b, Base64.DEFAULT).let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap() }.getOrNull()
        }
    }
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        escopo.launch {
            val url = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
                    val escala = 600f / max(bmp.width, bmp.height)
                    val final = if (escala < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * escala).toInt(), (bmp.height * escala).toInt(), true) else bmp
                    val saida = ByteArrayOutputStream()
                    final.compress(Bitmap.CompressFormat.JPEG, 85, saida)
                    "data:image/jpeg;base64," + Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)
                }.getOrNull()
            }
            url?.let { aoMudar(it.json()) }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (imagem != null) {
            Image(imagem, null, Modifier.size(72.dp, 92.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(12.dp))
        }
        Column {
            Text(t(spec.label), style = MaterialTheme.typography.bodyLarge)
            Row {
                OutlinedButton(onClick = { escolher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(t("field.photo.choose")) }
                if (imagem != null) TextButton(onClick = { aoMudar(null) }) { Text(t("field.photo.remove")) }
            }
        }
    }
}

/** Tópicos de conquistas: um campo por linha, mais os exemplos do idioma do currículo para tocar e começar. */
@Composable
private fun CampoTopicos(spec: CampoSpec, valor: JsonElement?, ctx: ContextoCampo, chave: String, aoMudar: (JsonElement?) -> Unit) {
    val linhas = remember(chave) { mutableStateListOf<String>().apply { addAll(valor.textos) } }
    fun publicar() = aoMudar(linhas.filter { it.isNotBlank() }.json())
    Text(t(spec.label), style = MaterialTheme.typography.titleSmall)
    spec.hint?.let { Text(t(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    linhas.forEachIndexed { i, l ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(l, { linhas[i] = it; publicar() }, Modifier.weight(1f).padding(vertical = 4.dp), minLines = 2,
                leadingIcon = { Text("•") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            IconButton(onClick = { linhas.removeAt(i); publicar() }) { Icon(Icons.Outlined.Delete, t("common.remove")) }
        }
    }
    TextButton(onClick = { linhas.add("") }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text(t("field.highlight.add")) }
    Sugestoes(ctx.textosCurriculo.lista("examples")) { linhas.add(it); publicar() }
}

/** Etiquetas (competências, tecnologias) com sugestões do preset da área. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CampoEtiquetas(spec: CampoSpec, valor: JsonElement?, ctx: ContextoCampo, chave: String, aoMudar: (JsonElement?) -> Unit) {
    val itens = remember(chave) { mutableStateListOf<String>().apply { addAll(valor.textos) } }
    var novo by remember(chave) { mutableStateOf("") }
    fun publicar() = aoMudar(itens.toList().json())
    fun adicionar(texto: String) {
        texto.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() && itens.none { x -> x.equals(it, ignoreCase = true) } }.forEach { itens.add(it) }
        novo = ""
        publicar()
    }
    Text(t(spec.label), style = MaterialTheme.typography.titleSmall)
    // Toque no chip remove a etiqueta.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        itens.toList().forEach { s ->
            InputChip(selected = false, onClick = { itens.remove(s); publicar() }, label = { Text(s) },
                trailingIcon = { Icon(Icons.Outlined.Close, t("common.remove"), Modifier.size(18.dp)) })
        }
    }
    OutlinedTextField(
        value = novo, onValueChange = { if (it.endsWith(",")) adicionar(it) else novo = it },
        modifier = Modifier.fillMaxWidth(), placeholder = { Text(t("field.skill.add")) }, singleLine = true,
        trailingIcon = { IconButton(onClick = { adicionar(novo) }) { Icon(Icons.Outlined.Add, t("common.add")) } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { adicionar(novo) }),
    )
    if (spec.suggestionsFrom == "preset") {
        val grupo = ctx.item?.get("key").texto
        val fonte = when (grupo) {
            "soft" -> ctx.textosCurriculo.lista("softSkills")
            null -> ctx.preset.skillGroups.flatMap { it.suggestions }
            else -> ctx.preset.skillGroups.firstOrNull { it.key == grupo }?.suggestions.orEmpty()
        }
        val restantes = fonte.filter { s -> itens.none { it.equals(s, ignoreCase = true) } }
        if (restantes.isNotEmpty()) {
            Text(t("field.skill.suggestions"), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
            Sugestoes(restantes.take(24)) { adicionar(it) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Sugestoes(lista: List<String>, aoEscolher: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        lista.forEach { s -> SuggestionChip(onClick = { aoEscolher(s) }, label = { Text(s, maxLines = 2) }) }
    }
}
