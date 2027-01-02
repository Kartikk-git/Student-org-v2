package com.kartik.studentorganizer.core.remote

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Shared JSON configuration for the Organization portal data layer. Responses
 * come from PostgREST / the `portal-api` Edge Function (jsonb), so unknown keys
 * are ignored and missing optional fields fall back to their DTO defaults.
 */
internal val PortalJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

/** Converts a mixed Kotlin value into JSON for a `portal-api` payload. */
internal fun portalJsonValue(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is JsonElement -> value
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    is String -> JsonPrimitive(value)
    is Enum<*> -> JsonPrimitive(value.name)
    is LocalDate -> JsonPrimitive(value.toString())
    is LocalTime -> JsonPrimitive(value.toString())
    is LocalDateTime -> JsonPrimitive(value.toString())
    is Instant -> JsonPrimitive(value.toString())
    is Map<*, *> -> buildJsonObject {
        value.forEach { (key, item) -> if (key != null) put(key.toString(), portalJsonValue(item)) }
    }
    is Iterable<*> -> buildJsonArray { value.forEach { add(portalJsonValue(it)) } }
    is Array<*> -> buildJsonArray { value.forEach { add(portalJsonValue(it)) } }
    else -> JsonPrimitive(value.toString())
}

internal fun JsonObject.string(key: String): String? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    return (element as? JsonPrimitive)?.content
}

internal fun JsonObject.stringOrNull(key: String): String? =
    string(key)?.let { if (it == "null") null else it }

internal fun JsonObject.bool(key: String): Boolean? {
    val element = this[key] as? JsonPrimitive ?: return null
    if (element is JsonNull) return null
    return element.booleanOrNull
}

internal fun JsonObject.int(key: String): Int? {
    val element = this[key] as? JsonPrimitive ?: return null
    if (element is JsonNull) return null
    return element.intOrNull
}

internal fun JsonObject.long(key: String): Long? {
    val element = this[key] as? JsonPrimitive ?: return null
    if (element is JsonNull) return null
    return element.longOrNull
}

internal fun JsonObject.double(key: String): Double? {
    val element = this[key] as? JsonPrimitive ?: return null
    if (element is JsonNull) return null
    return element.doubleOrNull
}

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

internal fun JsonObject.objects(key: String): List<JsonObject> =
    arr(key)?.mapNotNull { it as? JsonObject }.orEmpty()

/** Decodes a nested JSON field into a serializable DTO, or `null` when absent. */
internal inline fun <reified T> JsonObject.field(key: String): T? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    return runCatching { PortalJson.decodeFromJsonElement<T>(element) }.getOrNull()
}

/** Decodes a JSON array field into DTOs, skipping rows that do not fit the shape. */
internal inline fun <reified T> JsonObject.fieldList(key: String): List<T> =
    (this[key] as? JsonArray)
        ?.mapNotNull { runCatching { PortalJson.decodeFromJsonElement<T>(it) }.getOrNull() }
        .orEmpty()

/** Reads a JSON array of strings (e.g. selected option ids, attachment paths). */
internal fun JsonElement.stringList(): List<String> =
    (this as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()

/** Reads an object array field as raw maps for form rendering. */
internal fun JsonElement.objects(): List<JsonObject> =
    (this as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

/** Decodes a raw JSON array (already extracted from an envelope) into DTOs. */
internal inline fun <reified T> decodeJsonList(element: JsonElement): List<T> =
    (element as? JsonArray)
        ?.mapNotNull { runCatching { PortalJson.decodeFromJsonElement<T>(it) }.getOrNull() }
        .orEmpty()
