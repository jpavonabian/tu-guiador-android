// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Jesús Pavón Abián

package es.jesuspavonabian.tuguiador

import android.content.Context
import android.os.Build
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import es.jesuspavonabian.tuguiador.ui.theme.TemaTuGuiador
import es.jesuspavonabian.tuguiador.vistas.ListaRecorridos
import es.jesuspavonabian.tuguiador.vistas.NuevoRecorrido
import es.jesuspavonabian.tuguiador.vistas.RecorridoDetalles
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

// Comprueba la semántica que lee TalkBack. No sustituye a la prueba manual con TalkBack real.
class AccesibilidadTest {
    @get:Rule
    val regla = createAndroidComposeRule<ComponentActivity>()

    private val contexto: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var carpeta: File
    private lateinit var controlador: Controlador

    private fun texto(id: Int) = contexto.getString(id)

    @Before
    fun preparar() {
        carpeta = File(contexto.cacheDir, "prueba-${System.nanoTime()}").also { it.mkdirs() }
        controlador = Controlador(Almacen(carpeta), Dispatchers.Unconfined)
        controlador.añadirRecorrido(Recorrido(0, "Ruta A", "Descripción A", listOf("Primer paso", "Segundo paso")))
        controlador.añadirRecorrido(Recorrido(0, "Ruta B", "Descripción B", emptyList()))
    }

    @After
    fun limpiar() {
        carpeta.deleteRecursively()
    }

    // Material 3 dibuja los botones a 40 dp y amplía hasta 48 dp el área táctil, que es la que
    // reciben el dedo y TalkBack: se mide esa y no el alto dibujado.
    private fun SemanticsNodeInteraction.assertAreaTactilDeAlMenos48dp(): SemanticsNodeInteraction {
        val nodo = fetchSemanticsNode()
        // Medio dp de margen por el redondeo a píxeles.
        val minimo = with(nodo.layoutInfo.density) { 47.5.dp.toPx() }
        val area = nodo.touchBoundsInRoot
        assertTrue(
            "Área táctil de ${area.width} x ${area.height} px, mínimo $minimo",
            area.width >= minimo && area.height >= minimo,
        )
        return this
    }

    private fun botonEliminarPaso(numero: Int) =
        regla.onNodeWithContentDescription(contexto.getString(R.string.eliminar_paso, numero))

    // Activa un botón del formulario como lo hace TalkBack al tocar dos veces: por su acción, sin
    // depender de dónde lo haya dejado la animación del teclado.
    private fun SemanticsNodeInteraction.activar() = performSemanticsAction(SemanticsActions.OnClick)

    // Compose está en reposo mientras el teclado todavía se abre o se cierra, y esa animación
    // mueve la vista. Se espera a que su altura deje de cambiar (como mucho 5 s).
    private fun esperarQueElTecladoSeAsiente() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val vista = regla.activity.window.decorView
        var anterior = -1
        var igualesSeguidas = 0
        val limite = System.currentTimeMillis() + 5_000
        while (igualesSeguidas < 3 && System.currentTimeMillis() < limite) {
            val actual = vista.rootWindowInsets?.getInsets(WindowInsets.Type.ime())?.bottom ?: 0
            igualesSeguidas = if (actual == anterior) igualesSeguidas + 1 else 0
            anterior = actual
            Thread.sleep(150)
        }
        regla.waitForIdle()
    }

    private fun pulsarAnadirPaso() {
        regla.onNodeWithText(texto(R.string.anadir_paso)).activar()
        esperarQueElTecladoSeAsiente()
    }

    // La animación del teclado sigue después de que Compose esté en reposo y puede volver a mover
    // la vista: se vuelve a desplazar hasta que el botón se vea. Falla si pasan 5 s sin que se vea.
    private fun SemanticsNodeInteraction.assertVisibleTrasDesplazar(): SemanticsNodeInteraction {
        regla.waitUntil(timeoutMillis = 5_000) {
            runCatching { performScrollTo().isDisplayed() }.getOrDefault(false)
        }
        return this
    }

    // Una pantalla o un diálogo pueden tardar un instante en dibujarse.
    private fun assertAparece(elemento: SemanticsNodeInteraction) {
        regla.waitUntil(timeoutMillis = 5_000) { elemento.isDisplayed() }
    }

    // Tras una acción, lo que debe desaparecer (un diálogo, un botón) tarda un instante en hacerlo.
    private fun assertDesaparece(elemento: SemanticsNodeInteraction) {
        regla.waitUntil(timeoutMillis = 5_000) {
            runCatching { elemento.assertDoesNotExist() }.isSuccess
        }
        elemento.assertDoesNotExist()
    }

    private fun mostrarLista() = regla.setContent {
        TemaTuGuiador {
            ListaRecorridos(controlador = controlador, onAbrir = {}, onAnadir = {}, onEditar = {})
        }
    }

    @Test
    fun lista_laCabeceraEsUnEncabezado() {
        mostrarLista()
        regla.onNodeWithText(texto(R.string.listado_de_recorridos))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun lista_cadaFilaEsUnNodoConAccionesEditarEliminarCompartir() {
        mostrarLista()
        val esperadas = listOf(texto(R.string.editar), texto(R.string.eliminar), texto(R.string.compartir))
        regla.onNodeWithText("Ruta A").assert(
            SemanticsMatcher("acciones personalizadas $esperadas") { nodo ->
                nodo.config.getOrNull(SemanticsActions.CustomActions)?.map { it.label } == esperadas
            },
        )
        regla.onNodeWithText("Ruta B").assert(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
    }

    @Test
    fun lista_losBotonesTienenAlMenos48dp() {
        mostrarLista()
        val areas = listOf(R.string.anadir_un_recorrido, R.string.importar_desde_portapapeles).map {
            val boton = regla.onNodeWithText(texto(it))
            assertAparece(boton)
            boton.assertAreaTactilDeAlMenos48dp().fetchSemanticsNode().touchBoundsInRoot
        }
        // El área ampliada de un botón no debe invadir la del siguiente.
        assertFalse("Las áreas táctiles se solapan: $areas", areas[0].overlaps(areas[1]))
        regla.onNodeWithText("Ruta A").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun lista_eliminarPorAccionAccesibleAbreDialogoYBorra() {
        mostrarLista()
        val etiqueta = texto(R.string.eliminar)
        regla.runOnUiThread {
            val nodo = regla.onNodeWithText("Ruta A").fetchSemanticsNode()
            nodo.config[SemanticsActions.CustomActions].first { it.label == etiqueta }.action()
        }
        // La acción se ejecuta en el hilo de la interfaz: se espera a que el diálogo se dibuje.
        regla.waitForIdle()
        regla.onNodeWithText(texto(R.string.confirmar_eliminar_recorrido)).assertIsDisplayed()
        regla.onNode(hasText(etiqueta) and hasClickAction()).performClick()
        regla.onNodeWithText("Ruta A").assertDoesNotExist()
        regla.onNodeWithText("Ruta B").assertIsDisplayed()
    }

    @Test
    fun detalle_nombreEsEncabezadoYHayBotonCompartir() {
        regla.setContent {
            TemaTuGuiador { RecorridoDetalles(controlador = controlador, id = 0, onAtras = {}) }
        }
        regla.onNodeWithText("Ruta A").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        regla.onNodeWithText("Descripción A").assertIsDisplayed()
        regla.onNodeWithText("Primer paso").assertIsDisplayed()
        regla.onNodeWithText("Segundo paso").assertIsDisplayed()
        regla.onNodeWithText(texto(R.string.atras)).assertAreaTactilDeAlMenos48dp()
        regla.onNodeWithText(texto(R.string.compartir)).assertAreaTactilDeAlMenos48dp()
    }

    private fun mostrarPasoAPaso(id: Int) {
        regla.setContent {
            TemaTuGuiador { RecorridoDetalles(controlador = controlador, id = id, onAtras = {}) }
        }
        regla.onNodeWithText(texto(R.string.paso_a_paso)).activar()
        regla.waitForIdle()
    }

    // Posición y texto del paso forman un único nodo.
    private fun nodoDelPaso(numero: Int, paso: String) =
        regla.onNodeWithText(contexto.getString(R.string.paso_de_total, numero, 2) + "\n" + paso)

    @Test
    fun detalle_lasPestanasIndicanCualEstaSeleccionada() {
        regla.setContent {
            TemaTuGuiador { RecorridoDetalles(controlador = controlador, id = 0, onAtras = {}) }
        }
        val completo = regla.onNodeWithText(texto(R.string.recorrido_completo))
        val pasoAPaso = regla.onNodeWithText(texto(R.string.paso_a_paso))
        completo.assertIsSelected().assertAreaTactilDeAlMenos48dp()
        pasoAPaso.assertIsNotSelected().assertAreaTactilDeAlMenos48dp()
        pasoAPaso.activar()
        pasoAPaso.assertIsSelected()
        completo.assertIsNotSelected()
    }

    @Test
    fun pasoAPaso_elPasoEsRegionActivaYLosBotonesSeDesactivanEnLosExtremos() {
        mostrarPasoAPaso(0)
        val anterior = regla.onNodeWithText(texto(R.string.anterior))
        val siguiente = regla.onNodeWithText(texto(R.string.siguiente))
        assertAparece(nodoDelPaso(1, "Primer paso"))
        nodoDelPaso(1, "Primer paso").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        anterior.assertIsNotEnabled().assertAreaTactilDeAlMenos48dp()
        siguiente.assertIsEnabled().assertAreaTactilDeAlMenos48dp()

        siguiente.activar()
        assertAparece(nodoDelPaso(2, "Segundo paso"))
        anterior.assertIsEnabled()
        siguiente.assertIsNotEnabled()
    }

    @Test
    fun pasoAPaso_seConservaElPasoAlCambiarDePestana() {
        mostrarPasoAPaso(0)
        regla.onNodeWithText(texto(R.string.siguiente)).activar()
        regla.onNodeWithText(texto(R.string.recorrido_completo)).activar()
        regla.onNodeWithText(texto(R.string.paso_a_paso)).activar()
        assertAparece(nodoDelPaso(2, "Segundo paso"))
    }

    @Test
    fun pasoAPaso_sinPasosLoIndicaYNoHayBotones() {
        mostrarPasoAPaso(1)
        assertAparece(regla.onNodeWithText(texto(R.string.recorrido_sin_pasos)))
        regla.onNodeWithText(texto(R.string.siguiente)).assertDoesNotExist()
        regla.onNodeWithText(texto(R.string.anterior)).assertDoesNotExist()
    }

    @Test
    fun formulario_cadaPasoTieneBotonEliminarConNombreUnico() {
        regla.setContent { TemaTuGuiador { NuevoRecorrido(controlador = controlador, onCerrar = {}) } }
        pulsarAnadirPaso()
        pulsarAnadirPaso()
        botonEliminarPaso(1).assertVisibleTrasDesplazar()
        botonEliminarPaso(2).assertVisibleTrasDesplazar()
        // Nombre, descripción y dos pasos.
        regla.onAllNodes(hasSetTextAction()).assertCountEquals(4)
    }

    @Test
    fun formulario_quitarUnPasoReindexaLosNombres() {
        regla.setContent { TemaTuGuiador { NuevoRecorrido(controlador = controlador, onCerrar = {}) } }
        repeat(3) { pulsarAnadirPaso() }
        botonEliminarPaso(2).activar()
        assertDesaparece(botonEliminarPaso(3))
        esperarQueElTecladoSeAsiente()
        botonEliminarPaso(2).assertVisibleTrasDesplazar()
        regla.onAllNodes(hasSetTextAction()).assertCountEquals(4)
    }

    @Test
    fun formulario_atrasSinCambiosCierraDirectamente() {
        var cerrado = false
        regla.setContent { TemaTuGuiador { NuevoRecorrido(controlador = controlador, onCerrar = { cerrado = true }) } }
        regla.runOnUiThread { regla.activity.onBackPressedDispatcher.onBackPressed() }
        regla.waitForIdle()
        assertTrue(cerrado)
    }

    @Test
    fun formulario_atrasConCambiosPideConfirmarYNoCierra() {
        var cerrado = false
        regla.setContent { TemaTuGuiador { NuevoRecorrido(controlador = controlador, onCerrar = { cerrado = true }) } }
        regla.onAllNodes(hasSetTextAction())[0].performTextInput("Algo")
        // Atrás tiene que llegar cuando la pantalla ya ha recogido el texto.
        regla.waitForIdle()
        regla.runOnUiThread { regla.activity.onBackPressedDispatcher.onBackPressed() }
        regla.waitForIdle()
        assertAparece(regla.onNodeWithText(texto(R.string.descartar_titulo)))
        assertFalse(cerrado)

        regla.onNodeWithText(texto(R.string.seguir_editando)).activar()
        assertDesaparece(regla.onNodeWithText(texto(R.string.descartar_titulo)))
        assertFalse(cerrado)

        regla.runOnUiThread { regla.activity.onBackPressedDispatcher.onBackPressed() }
        regla.waitForIdle()
        assertAparece(regla.onNodeWithText(texto(R.string.descartar_titulo)))
        regla.onNodeWithText(texto(R.string.descartar)).activar()
        regla.waitForIdle()
        assertTrue(cerrado)
    }

    @Test
    fun formulario_guardarAñadeElRecorridoTalCualComoEnIos() {
        regla.setContent { TemaTuGuiador { NuevoRecorrido(controlador = controlador, onCerrar = {}) } }
        regla.onAllNodes(hasSetTextAction())[0].performTextInput("Nueva")
        regla.waitForIdle()
        regla.onNodeWithText(texto(R.string.anadir_recorrido)).activar()
        regla.waitForIdle()
        assertEquals(listOf("Ruta A", "Ruta B", "Nueva"), controlador.recorridos.value.map { it.nombre })
    }
}
