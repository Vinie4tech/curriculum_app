package com.vinie.curriculo.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class Aparencia { SISTEMA, CLARA, ESCURA }

private val Context.loja by preferencesDataStore("preferencias")

@Singleton
class Preferencias @Inject constructor(@ApplicationContext private val contexto: Context) {
    private val chaveAparencia = stringPreferencesKey("aparencia")
    private val chaveIdioma = stringPreferencesKey("idioma_app")

    val aparencia: Flow<Aparencia> = contexto.loja.data.map { p -> Aparencia.entries.firstOrNull { it.name == p[chaveAparencia] } ?: Aparencia.SISTEMA }
    /** Tag de shared/i18n escolhida no app; vazio = idioma do sistema. */
    val idiomaApp: Flow<String> = contexto.loja.data.map { it[chaveIdioma].orEmpty() }

    suspend fun definirAparencia(a: Aparencia) { contexto.loja.edit { it[chaveAparencia] = a.name } }
    suspend fun definirIdioma(tag: String) { contexto.loja.edit { it[chaveIdioma] = tag } }
}
