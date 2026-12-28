package com.augusto.cifras.data.sync

import android.accounts.Account
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

/** O Google precisa que a pessoa autorize (primeira vez, ou autorização retirada). */
class NeedsConsentException(val intent: IntentSender?) : Exception("Falta autorizar o Google Drive")

/** Autorização do Google Drive pelo Google Play Services. O app nunca vê a senha nem guarda chaves. */
class DriveAuth(private val context: Context) {
    private val client get() = Identity.getAuthorizationClient(context)

    /** Chave de acesso de curta duração. Bloqueante. Lança [NeedsConsentException] se faltar autorizar. */
    fun token(email: String?): String {
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE)))
        if (email != null) request.setAccount(Account(email, "com.google"))
        val result = await(client.authorize(request.build()))
        if (result.hasResolution()) throw NeedsConsentException(result.pendingIntent?.intentSender)
        return tokenOf(result)
    }

    /** Lê a resposta da tela de autorização do Google; lança erro se a pessoa cancelou. */
    fun finish(data: Intent?): String = tokenOf(client.getAuthorizationResultFromIntent(data))

    fun forget(token: String) {
        runCatching { await(client.clearToken(ClearTokenRequest.builder().setToken(token).build())) }
    }

    private fun tokenOf(result: AuthorizationResult) = result.accessToken ?: throw NeedsConsentException(null)

    private fun <T> await(task: com.google.android.gms.tasks.Task<T>): T = try {
        Tasks.await(task, 30, TimeUnit.SECONDS)
    } catch (e: ExecutionException) {
        throw e.cause ?: e
    }

    private companion object {
        /** Só a pasta reservada do app no Drive; não dá acesso aos outros arquivos. */
        const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    }
}
