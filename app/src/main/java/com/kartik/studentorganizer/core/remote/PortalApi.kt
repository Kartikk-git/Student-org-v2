package com.kartik.studentorganizer.core.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Logical portal-api modules. The wire name is what the Edge Function maps to an RPC. */
enum class PortalModule(val wire: String) {
    ACADEMICS("academics"),
    NOTES("notes"),
    STUDY("study"),
    PEOPLE("people"),
    ATTENDANCE("attendance"),
    STAFF("staff"),
    FEES("fees"),
    COMMUNICATIONS("communications"),
}

/**
 * A portal failure whose [userMessage] is safe to show in the UI. The optional
 * [code] mirrors the server's machine code (e.g. `QR_EXPIRED`, `FORBIDDEN`).
 */
class PortalException(
    val userMessage: String,
    val code: String? = null,
) : Exception(userMessage)

internal fun restExceptionText(error: RestException?): String = buildString {
    append(error?.message.orEmpty())
    append(' ')
    append(error?.error.orEmpty())
    append(' ')
    append(error?.description.orEmpty())
}

internal fun Throwable.looksLikePortalNetworkFailure(): Boolean =
    this is HttpRequestTimeoutException ||
        this is ConnectTimeoutException ||
        this is IOException ||
        cause is IOException ||
        message.orEmpty().contains("failed to connect", ignoreCase = true) ||
        message.orEmpty().contains("unknown host", ignoreCase = true) ||
        message.orEmpty().contains("timeout", ignoreCase = true)

/**
 * Converts a transport / PostgREST / Edge Function error into a [PortalException]
 * with a friendly message. Server-provided `message` values from `portal-api`
 * are already written for people and are passed through unchanged.
 */
internal fun Throwable.toPortalException(): PortalException {
    if (this is PortalException) return this
    if (looksLikePortalNetworkFailure()) {
        return PortalException(
            "Can't reach ClassNest right now. Check your connection and try again.",
            "NETWORK",
        )
    }

    val raw = if (this is RestException) restExceptionText(this) else message.orEmpty()
    val body = runCatching { PortalJson.parseToJsonElement(raw.trim()) as? JsonObject }.getOrNull()
    val serverMessage = body?.string("message")?.takeIf { it.isNotBlank() }
    val serverCode = body?.string("error")?.takeIf { it.isNotBlank() }
    if (serverMessage != null) return PortalException(serverMessage, serverCode)

    val lower = raw.lowercase()
    return when {
        "pgrst301" in lower || "jwt" in lower || "unauthorized" in lower || "401" in lower ->
            PortalException("Your session has ended. Please sign in again.", "UNAUTHENTICATED")

        "pgrst205" in lower || "pgrst202" in lower || "pgrst204" in lower ||
            "could not find the table" in lower || "could not find the function" in lower ||
            "schema cache" in lower || "does not exist" in lower || "database_not_initialized" in lower ->
            PortalException(
                "ClassNest's database isn't initialized yet. Contact the administrator.",
                "DATABASE_NOT_INITIALIZED",
            )

        "permission denied" in lower || "row-level security" in lower || "42501" in lower ->
            PortalException("Your account isn't allowed to do that.", "FORBIDDEN")

        "invalid input syntax for type uuid" in lower || "22p02" in lower ->
            PortalException("That record is no longer available. Refresh and try again.", "INVALID_RECORD")

        serverCode != null ->
            PortalException("That request couldn't be completed. Please try again.", serverCode)

        else -> PortalException("Something went wrong. Please try again.", "PORTAL_ERROR")
    }
}

/**
 * Calls the single write gateway: `POST /functions/v1/portal-api` with the
 * signed-in user's access token (attached by supabase-kt) and a body of
 * `{ module, payload: { op, ...params } }`.
 *
 * Every authoritative mutation goes through here; validation, permissions and
 * audit live in the security-definer RPC behind the function.
 */
internal suspend fun SupabaseClient.invokePortalGateway(
    module: PortalModule,
    op: String,
    params: Map<String, Any?> = emptyMap(),
): JsonObject {
    return invokePortalFunction("portal-api", buildPortalRequestBody(module, buildPortalPayload(op, params)))
}

/** Builds `{ op, ...params }` for a module RPC, converting typed values to JSON. */
internal fun buildPortalPayload(op: String, params: Map<String, Any?>): JsonObject = buildJsonObject {
    put("op", op)
    params.forEach { (key, value) -> put(key, portalJsonValue(value)) }
}

/** Builds the `portal-api` request body `{ module, payload }`. */
internal fun buildPortalRequestBody(module: PortalModule, payload: JsonObject): JsonObject = buildJsonObject {
    put("module", module.wire)
    put("payload", payload)
}

/**
 * Calls any ClassNest Edge Function with the signed-in user's access token.
 * Used by the single gateway plus the dedicated approval and admission
 * enquiry functions, which validate admin role server-side.
 */
internal suspend fun SupabaseClient.invokePortalFunction(
    function: String,
    body: JsonObject,
): JsonObject {
    val response = try {
        functions.invoke(function) {
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        throw error.toPortalException()
    }

    val text = try {
        response.bodyAsText()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        throw error.toPortalException()
    }

    val parsed = runCatching { PortalJson.parseToJsonElement(text) as? JsonObject }.getOrNull()
        ?: throw PortalException("ClassNest sent an unexpected response. Please try again.")

    // Functions return non-2xx for failures (which supabase-kt throws on),
    // but check defensively in case a proxy rewrites the status.
    val status = response.status.value
    if (status !in 200..299) {
        val message = parsed.string("message") ?: "Something went wrong. Please try again."
        throw PortalException(message, parsed.string("error"))
    }
    return parsed
}

/**
 * RLS-scoped read through PostgREST. The signed-in user's JWT decides which
 * rows are visible; the client never passes a user id to widen the scope.
 */
internal suspend inline fun <reified T : Any> SupabaseClient.portalSelect(
    table: String,
    columns: String = "*",
): List<T> {
    return try {
        from(table)
            .select(columns = Columns.raw(columns))
            .decodeList<T>()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        throw error.toPortalException()
    }
}

/** Calls a narrow security-definer read RPC exposed to authenticated users. */
internal suspend inline fun <reified T : Any> SupabaseClient.portalRpcList(
    function: String,
    parameters: JsonObject,
): List<T> {
    return try {
        postgrest.rpc(function, parameters).decodeList<T>()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        throw error.toPortalException()
    }
}
