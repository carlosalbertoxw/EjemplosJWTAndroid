package com.carlosalbertoxw.ejemplos_jwt_android.auth

import java.io.IOException
import retrofit2.HttpException

/** Resultado de intentar renovar el par de tokens. */
sealed interface RefreshOutcome {
    /** Hay un access token vigente (recién emitido o renovado por otro hilo). */
    data class Refreshed(val accessToken: String) : RefreshOutcome

    /** El servidor rechazó el refresh token (400 o 401: inválido, expirado o revocado): la sesión murió. */
    data object SessionExpired : RefreshOutcome

    /**
     * Fallo pasajero: sin respuesta (red caída), límite de intentos (429) o error
     * del servidor (5xx). El refresh token puede seguir siendo válido, así que la
     * sesión se conserva para reintentar.
     */
    data class TemporaryFailure(val cause: Exception) : RefreshOutcome
}

/**
 * Único punto donde se canjea el refresh token. Lo usan tanto la renovación
 * automática ante un 401 (TokenAuthenticator) como el botón "Renovar tokens".
 *
 * Todas las renovaciones pasan por el mismo lock: con rotación de refresh
 * tokens, dos canjes simultáneos del mismo token harían que el servidor
 * detectara un "reuso" y revocara todas las sesiones del usuario.
 */
class TokenRefresher(private val storage: SessionStorage, private val authApi: AuthApi) {

    /**
     * Renueva el par de tokens de forma síncrona (bloqueante: llamar fuera del
     * hilo principal).
     *
     * @param staleAccessToken el access token que falló. Si mientras se esperaba
     *   el lock otro hilo ya lo renovó, no se vuelve a canjear: basta con usar el
     *   token actual. Con null se fuerza la renovación (botón manual).
     */
    @Synchronized
    fun refresh(staleAccessToken: String?): RefreshOutcome {
        val session = storage.current() ?: return RefreshOutcome.SessionExpired

        if (staleAccessToken != null && staleAccessToken != session.accessToken) {
            return RefreshOutcome.Refreshed(session.accessToken)
        }

        val response = try {
            authApi.refresh(RefreshRequest(session.refreshToken)).execute()
        } catch (e: IOException) {
            return RefreshOutcome.TemporaryFailure(e)
        }

        if (response.code() == 400 || response.code() == 401) {
            // Refresh token inválido, expirado o revocado: la sesión murió.
            storage.clearBlocking()
            return RefreshOutcome.SessionExpired
        }
        val newTokens = response.body()
        if (!response.isSuccessful) return RefreshOutcome.TemporaryFailure(HttpException(response))
        if (newTokens == null) return RefreshOutcome.TemporaryFailure(IOException("Respuesta vacía al renovar"))

        storage.updateBlocking(newTokens)
        return RefreshOutcome.Refreshed(newTokens.accessToken)
    }
}
