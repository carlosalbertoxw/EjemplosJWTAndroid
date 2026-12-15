package com.carlosalbertoxw.ejemplos_jwt_android.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.carlosalbertoxw.ejemplos_jwt_android.auth.FakeSessionStorage
import com.carlosalbertoxw.ejemplos_jwt_android.auth.Session
import com.carlosalbertoxw.ejemplos_jwt_android.ui.ApiTestServer.Companion.PRODUCTS
import com.carlosalbertoxw.ejemplos_jwt_android.ui.ApiTestServer.Companion.json
import com.carlosalbertoxw.ejemplos_jwt_android.ui.ApiTestServer.Companion.me
import okhttp3.mockwebserver.MockResponse
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Pantalla principal con sesión iniciada: renovación manual de tokens (cuándo
 * se cierra la sesión y cuándo no) y lo que ve cada rol en la pestaña de
 * productos. Corre en la JVM con Robolectric contra una API falsa.
 */
@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val storage = FakeSessionStorage(Session("access", "refresh", "s1"))
    private lateinit var api: ApiTestServer

    @Before
    fun setUp() {
        api = ApiTestServer(storage)
        api.on("GET /api/products") { json(PRODUCTS) }
    }

    @After
    fun tearDown() {
        api.shutdown()
    }

    @Test
    fun `si el servidor rechaza el refresh la sesion se cierra`() {
        api.on("GET /api/auth/me") { me("User") }
        api.on("POST /api/auth/refresh") { MockResponse().setResponseCode(401) }
        showHome()

        compose.onNodeWithText("Renovar tokens").performScrollTo().performClick()

        compose.waitUntil(timeoutMillis = 5_000) { storage.current() == null }
    }

    @Test
    fun `si la API limita los intentos al renovar se avisa y la sesion se conserva`() {
        api.on("GET /api/auth/me") { me("User") }
        api.on("POST /api/auth/refresh") {
            json("""{"error":"Demasiados intentos"}""", code = 429).setHeader("Retry-After", "30")
        }
        showHome()

        compose.onNodeWithText("Renovar tokens").performScrollTo().performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Demasiados intentos", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("refresh", storage.current()?.refreshToken)
    }

    @Test
    fun `con el rol User no se ofrece crear productos`() {
        api.on("GET /api/auth/me") { me("User") }
        showHome()

        compose.onNodeWithText("Productos").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Teclado").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("Nuevo producto").assertDoesNotExist()
        compose.onNodeWithText("requiere el rol Admin", substring = true).assertExists()
    }

    @Test
    fun `con el rol Admin se ofrece crear productos`() {
        api.on("GET /api/auth/me") { me("Admin") }
        showHome()

        compose.onNodeWithText("Productos").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Nuevo producto").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun showHome() {
        val vm = HomeViewModel(api.authRepository, api.productsRepository)
        compose.setContent { HomeScreen(vm, onCreateProduct = {}) }
    }
}
