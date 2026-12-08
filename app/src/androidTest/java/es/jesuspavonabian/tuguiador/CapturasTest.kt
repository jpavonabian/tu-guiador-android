// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Jesús Pavón Abián

package es.jesuspavonabian.tuguiador

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import es.jesuspavonabian.tuguiador.ui.theme.TemaTuGuiador
import es.jesuspavonabian.tuguiador.vistas.ListaRecorridos
import es.jesuspavonabian.tuguiador.vistas.NuevoRecorrido
import es.jesuspavonabian.tuguiador.vistas.RecorridoDetalles
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

// Genera las capturas de la ficha de F-Droid con recorridos inventados. Solo se ejecuta desde
// scripts/capturas.sh; en una pasada normal de tests se omite. Usa una carpeta propia en la
// caché, así que no toca los recorridos del dispositivo.
class CapturasTest {
    @get:Rule
    val regla = createAndroidComposeRule<ComponentActivity>()

    private val instrumentacion = InstrumentationRegistry.getInstrumentation()
    private val contexto: Context = instrumentacion.targetContext
    private lateinit var carpeta: File
    private lateinit var foco: FocusManager

    private val enIngles get() = regla.activity.resources.configuration.locales[0].language == "en"

    private fun texto(id: Int) = regla.activity.getString(id)

    @Before
    fun preparar() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("capturas") == "true")
        carpeta = File(contexto.cacheDir, "capturas-${System.nanoTime()}").also { it.mkdirs() }
    }

    @After
    fun limpiar() {
        if (::carpeta.isInitialized) carpeta.deleteRecursively()
    }

    private fun recorridosDeEjemplo() = if (enIngles) {
        listOf(
            Recorrido(
                0,
                "Home to the bus stop",
                "From the front door to the stop on the avenue.",
                listOf(
                    "Leave the building and turn right.",
                    "Follow the wall for about 50 metres to the corner.",
                    "Cross at the pedestrian crossing with sound signals.",
                    "The bus shelter is on your left, about 10 steps away.",
                ),
            ),
            Recorrido(0, "Library entrance", "From the square to the front desk.", emptyList()),
            Recorrido(0, "Office restroom", "From my desk to the restroom.", emptyList()),
            Recorrido(0, "Supermarket checkout", "From the entrance to the tills.", emptyList()),
        )
    } else {
        listOf(
            Recorrido(
                0,
                "De casa a la parada del autobús",
                "Desde el portal hasta la parada de la avenida.",
                listOf(
                    "Sal del portal y gira a la derecha.",
                    "Sigue la pared unos 50 metros hasta la esquina.",
                    "Cruza por el semáforo sonoro.",
                    "La marquesina está a la izquierda, a unos 10 pasos.",
                ),
            ),
            Recorrido(0, "Entrada de la biblioteca", "Desde la plaza hasta el mostrador.", emptyList()),
            Recorrido(0, "Aseo de la oficina", "Desde mi mesa hasta el aseo.", emptyList()),
            Recorrido(0, "Cajas del supermercado", "Desde la entrada hasta las cajas.", emptyList()),
        )
    }

    private fun controlador(recorridos: List<Recorrido>) =
        Controlador(Almacen(carpeta), Dispatchers.Unconfined).also { nuevo ->
            recorridos.forEach { nuevo.añadirRecorrido(it) }
        }

    private fun mostrar(pantalla: @Composable () -> Unit) = regla.setContent {
        foco = LocalFocusManager.current
        TemaTuGuiador {
            Surface(modifier = Modifier.fillMaxSize()) { pantalla() }
        }
    }

    // La actividad de pruebas deja la barra de estado con iconos claros; la app, con oscuros.
    private fun iconosOscurosEnLaBarraDeEstado() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            regla.runOnUiThread {
                regla.activity.window.insetsController?.setSystemBarsAppearance(
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                )
            }
        }
    }

    private fun capturar(nombre: String) {
        iconosOscurosEnLaBarraDeEstado()
        regla.waitForIdle()
        // Margen para que terminen las animaciones del sistema (teclado, ventana).
        Thread.sleep(1500)
        val imagen = instrumentacion.uiAutomation.takeScreenshot()
        val destino = File(contexto.filesDir, "capturas").also { it.mkdirs() }
        File(destino, "$nombre.png").outputStream().use {
            imagen.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun lista() {
        val controlador = controlador(recorridosDeEjemplo())
        mostrar { ListaRecorridos(controlador = controlador, onAbrir = {}, onAnadir = {}, onEditar = {}) }
        capturar("1_lista")
    }

    @Test
    fun detalle() {
        val controlador = controlador(recorridosDeEjemplo())
        mostrar { RecorridoDetalles(controlador = controlador, id = 0, onAtras = {}) }
        capturar("2_detalle")
    }

    @Test
    fun pasoAPaso() {
        val controlador = controlador(recorridosDeEjemplo())
        mostrar { RecorridoDetalles(controlador = controlador, id = 0, onAtras = {}) }
        // Segundo paso, con los dos botones activos.
        regla.onNodeWithText(texto(R.string.paso_a_paso)).performClick()
        regla.onNodeWithText(texto(R.string.siguiente)).performClick()
        capturar("2_paso_a_paso")
    }

    @Test
    fun nuevoRecorrido() {
        val ejemplo = recorridosDeEjemplo().first()
        val controlador = controlador(emptyList())
        mostrar { NuevoRecorrido(controlador = controlador, onCerrar = {}) }
        val pasos = ejemplo.pasos.take(2)
        repeat(pasos.size) { regla.onNodeWithText(texto(R.string.anadir_paso)).performScrollTo().performClick() }
        // Se escribe por semántica para no abrir el teclado.
        (listOf(ejemplo.nombre, ejemplo.descripcion) + pasos).forEachIndexed { indice, valor ->
            regla.onAllNodes(hasSetTextAction())[indice]
                .performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(valor)) }
        }
        regla.runOnUiThread {
            foco.clearFocus()
            val teclado = regla.activity.getSystemService(InputMethodManager::class.java)
            teclado.hideSoftInputFromWindow(regla.activity.window.decorView.windowToken, 0)
        }
        regla.onAllNodes(hasSetTextAction())[0].performScrollTo()
        capturar("3_nuevo")
    }

    @Test
    fun listaVacia() {
        val controlador = controlador(emptyList())
        mostrar { ListaRecorridos(controlador = controlador, onAbrir = {}, onAnadir = {}, onEditar = {}) }
        capturar("4_vacia")
    }
}
