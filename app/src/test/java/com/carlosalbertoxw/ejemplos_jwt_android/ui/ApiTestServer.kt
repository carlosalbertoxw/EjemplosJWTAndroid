package com.carlosalbertoxw.ejemplos_jwt_android.ui

import com.carlosalbertoxw.ejemplos_jwt_android.auth.AuthApi
import com.carlosalbertoxw.ejemplos_jwt_android.auth.AuthInterceptor
import com.carlosalbertoxw.ejemplos_jwt_android.auth.AuthRepository
import com.carlosalbertoxw.ejemplos_jwt_android.auth.FakeSessionStorage
import com.carlosalbertoxw.ejemplos_jwt_android.auth.SessionApi
import com.carlosalbertoxw.ejemplos_jwt_android.auth.TokenAuthenticator
import com.carlosalbertoxw.ejemplos_jwt_android.auth.TokenRefresher
import com.carlosalbertoxw.ejemplos_jwt_android.core.MoshiProvider
import com.carlosalbertoxw.ejemplos_jwt_android.products.ProductsApi
import com.carlosalbertoxw.ejemplos_jwt_android.products.ProductsRepository
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

/**
 * API falsa (MockWebServer) con el mismo cableado que AppContainer: cliente plano
 * para login/refresh/logout y cliente autenticado con interceptor y authenticator
 * reales. Cada prueba decide qué responde cada ruta.
 */
class ApiTestServer(storage: FakeSessionStorage) {

    private val server = MockWebServer()
    private val routes = mutableMapOf<String, () -> MockResponse>()

    init {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val key = "${request.method} ${request.path}"
                return routes[key]?.invoke() ?: MockResponse().setResponseCode(404)
            }
        }
        server.start()
    }

    /** Respuesta de una ruta, p. ej. on("GET /api/auth/me") { me("User") }. */
    fun on(route: String, response: () -> MockResponse) {
        routes[route] = response
    }

    fun shutdown() = server.shutdown()

    private fun retrofit(client: OkHttpClient) = Retrofit.Builder()
        .baseUrl(server.url("/"))
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(MoshiProvider.moshi))
        .build()

    private val plainClient = OkHttpClient()
    private val authApi = retrofit(plainClient).create(AuthApi::class.java)
    private val refresher = TokenRefresher(storage, authApi)
    private val apiClient = plainClient.newBuilder()
        .addInterceptor(AuthInterceptor(storage))
        .authenticator(TokenAuthenticator(refresher))
        .build()

    val authRepository = AuthRepository(
        authApi,
        retrofit(apiClient).create(SessionApi::class.java),
        storage,
        refresher,
    )
    val productsRepository = ProductsRepository(retrofit(apiClient).create(ProductsApi::class.java))

    companion object {
        fun json(body: String, code: Int = 200): MockResponse =
            MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

        fun me(role: String) = json("""{"id":"2","username":"prueba","role":"$role","token_expires_at":1767225600}""")

        const val PRODUCTS = """[{"id":1,"name":"Teclado","description":"Rojo","price":89.99}]"""
    }
}
