package com.carlosalbertoxw.ejemplos_jwt_android.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.carlosalbertoxw.ejemplos_jwt_android.auth.FakeSessionStorage
import com.carlosalbertoxw.ejemplos_jwt_android.auth.Session
import com.carlosalbertoxw.ejemplos_jwt_android.products.Product
import com.carlosalbertoxw.ejemplos_jwt_android.ui.ApiTestServer.Companion.json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Alta de productos: validación del formulario, el 403 que devuelve la API a un
 * usuario sin rol Admin y el aviso cuando el producto se crea.
 */
@RunWith(RobolectricTestRunner::class)
class CreateProductScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var api: ApiTestServer
    private var created: Product? = null

    @Before
    fun setUp() {
        api = ApiTestServer(FakeSessionStorage(Session("access", "refresh", "s1")))
    }

    @After
    fun tearDown() {
        api.shutdown()
    }

    @Test
    fun `el boton exige nombre y un precio entre 0 y 1 000 000 000`() {
        showCreate()

        compose.onNodeWithText("Nombre").performTextInput("Webcam")
        compose.onNodeWithText("Precio").performTextInput("2000000000")
        compose.onNodeWithText("Crear producto").assertIsNotEnabled()

        compose.onNodeWithText("Precio").performTextClearance()
        compose.onNodeWithText("Precio").performTextInput("75,5")
        compose.onNodeWithText("Crear producto").assertIsEnabled()
    }

    @Test
    fun `sin el rol Admin la API responde 403 y se muestra su mensaje`() {
        api.on("POST /api/products") { json("""{"error":"Se requiere el rol Admin"}""", code = 403) }
        showCreate()

        fillAndSubmit()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Se requiere el rol Admin").fetchSemanticsNodes().isNotEmpty()
        }
        assertNull(created)
    }

    @Test
    fun `al crearse el producto se avisa a la pantalla anterior`() {
        api.on("POST /api/products") {
            json("""{"id":7,"name":"Webcam","description":"1080p","price":75.5}""", code = 201)
        }
        showCreate()

        fillAndSubmit()

        // runOnIdle deja correr las tareas pendientes del hilo principal (ahí
        // continúa la corrutina del ViewModel) antes de mirar la variable.
        compose.waitUntil(timeoutMillis = 5_000) { compose.runOnIdle { created != null } }
        assertEquals(7, created?.id)
    }

    private fun fillAndSubmit() {
        compose.onNodeWithText("Nombre").performTextInput("Webcam")
        compose.onNodeWithText("Precio").performTextInput("75.5")
        compose.onNodeWithText("Crear producto").performClick()
    }

    private fun showCreate() {
        val vm = CreateProductViewModel(api.productsRepository)
        compose.setContent { CreateProductScreen(vm, onClose = {}, onCreated = { created = it }) }
    }
}
