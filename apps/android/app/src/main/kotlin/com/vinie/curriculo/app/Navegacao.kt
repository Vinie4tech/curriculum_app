package com.vinie.curriculo.app

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.vinie.curriculo.feature.criar.CriarTela
import com.vinie.curriculo.feature.editor.ConfigTela
import com.vinie.curriculo.feature.editor.EditorTela
import com.vinie.curriculo.feature.editor.ItemTela
import com.vinie.curriculo.feature.editor.SecaoTela
import com.vinie.curriculo.feature.inicio.AjustesTela
import com.vinie.curriculo.feature.inicio.InicioTela
import com.vinie.curriculo.feature.previa.PreviaTela
import kotlinx.serialization.Serializable

@Serializable object Inicio
@Serializable object Ajustes
@Serializable object Criar
@Serializable data class Editor(val id: String)
@Serializable data class Secao(val id: String, val secao: String)
@Serializable data class Item(val id: String, val secao: String, val indice: Int)
@Serializable data class Config(val id: String)
@Serializable data class Previa(val id: String)

@Composable
fun Navegacao() {
    val nav = rememberNavController()
    val voltar: () -> Unit = { nav.popBackStack() }
    NavHost(nav, startDestination = Inicio) {
        composable<Inicio> {
            InicioTela(onNovo = { nav.navigate(Criar) }, onAbrir = { nav.navigate(Editor(it)) }, onAjustes = { nav.navigate(Ajustes) })
        }
        composable<Ajustes> { AjustesTela(versao = BuildConfig.VERSION_NAME, onVoltar = voltar) }
        composable<Criar> {
            CriarTela(onCancelar = voltar, onCriado = { id -> nav.navigate(Editor(id)) { popUpTo(Inicio) } })
        }
        composable<Editor> { e ->
            val id = e.toRoute<Editor>().id
            EditorTela(id, onVoltar = voltar, onSecao = { nav.navigate(Secao(id, it)) }, onConfig = { nav.navigate(Config(id)) }, onPrevia = { nav.navigate(Previa(id)) })
        }
        composable<Secao> { e ->
            val r = e.toRoute<Secao>()
            SecaoTela(r.id, r.secao, onVoltar = voltar, onItem = { nav.navigate(Item(r.id, r.secao, it)) })
        }
        composable<Item> { e -> val r = e.toRoute<Item>(); ItemTela(r.id, r.secao, r.indice, onVoltar = voltar) }
        composable<Config> { e -> ConfigTela(e.toRoute<Config>().id, onVoltar = voltar) }
        composable<Previa> { e -> PreviaTela(e.toRoute<Previa>().id, onVoltar = voltar) }
    }
}
