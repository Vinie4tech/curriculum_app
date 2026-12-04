package com.vinie.curriculo.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.os.ConfigurationCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vinie.curriculo.core.ads.Anuncios
import com.vinie.curriculo.core.data.Aparencia
import com.vinie.curriculo.core.data.BaseCompartilhada
import com.vinie.curriculo.core.data.Preferencias
import com.vinie.curriculo.core.data.RepositorioCurriculos
import com.vinie.curriculo.core.designsystem.CurriculoTema
import com.vinie.curriculo.core.model.Idiomas
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** AppCompatActivity só pelo idioma por app no Android 12 e anteriores (AppLocalesMetadataHolderService). */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var base: BaseCompartilhada
    @Inject lateinit var preferencias: Preferencias
    @Inject lateinit var repositorio: RepositorioCurriculos
    @Inject lateinit var anuncios: Anuncios

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        anuncios.consentirEInicializar(this)
        val sistema = ConfigurationCompat.getLocales(resources.configuration)[0]
        val idiomaSistema = Idiomas.resolver(sistema?.language ?: "en", sistema?.country ?: "")
        setContent {
            val escolhido by preferencias.idiomaApp.collectAsStateWithLifecycle(null)
            val aparencia by preferencias.aparencia.collectAsStateWithLifecycle(Aparencia.SISTEMA)
            // Espera a preferência para não piscar no idioma do sistema.
            val tag = escolhido ?: return@setContent
            val textos = remember(tag) { base.textos(tag.ifEmpty { idiomaSistema }) }
            val escuro = when (aparencia) { Aparencia.SISTEMA -> null; Aparencia.CLARA -> false; Aparencia.ESCURA -> true }
            CurriculoTema(textos, escuro) { Navegacao() }
        }
    }

    override fun onStart() {
        super.onStart()
        anuncios.voltouAoPrimeiroPlano(this)
    }

    override fun onStop() {
        super.onStop()
        repositorio.gravarPendentes()
        // Rotação e troca de tema recriam a Activity: não é saída do app.
        if (!isChangingConfigurations) anuncios.foiParaSegundoPlano()
    }
}
