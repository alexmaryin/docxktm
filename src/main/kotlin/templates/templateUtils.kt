package io.github.alexmaryin.docxktm.templates

import kotlinx.serialization.json.*
import java.lang.reflect.InvocationTargetException
import java.math.BigDecimal

/**
 * Converts a JSON element into plain Kotlin values for MVEL templating.
 * Integer values become [Long], decimal values become [BigDecimal], strings and
 * booleans are preserved, and JSON null becomes the configured [filler].
 */
internal fun JsonElement.toPlainValue(filler: String): Any {
    if (this === JsonNull) return filler
    return when (this) {
        is JsonObject -> mapValues { (_, v) -> v.toPlainValue(filler) }
        is JsonArray -> map { it.toPlainValue(filler) }
        is JsonPrimitive -> when {
            isString -> content
            booleanOrNull != null -> boolean
            doubleOrNull != null -> parseJsonNumber(content)
            else -> content
        }

        JsonNull -> filler
    }
}

private fun parseJsonNumber(content: String): Any =
    content.toBigDecimalOrNull() ?: BigDecimal.ZERO

/**
 * Converts a top-level JSON object into a plain map. Rejects arrays, scalars,
 * and null with an explicit error instead of silently producing an empty/invalid
 * template context.
 */
internal fun JsonElement.toPlainMap(filler: String = ""): Map<String, Any> {
    require(this is JsonObject) {
        "Top-level JSON template input must be an object, but was ${this::class.simpleName}"
    }
    return mapValues { (_, value) -> value.toPlainValue(filler) }
}

/**
 * Follows a dot-separated path through nested maps and readable object properties
 * and returns the value only when the final value is a collection/list/array.
 */
@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.listAtPath(path: String): List<*>? {
    val value = resolvePath(this, path) ?: return null
    return when (value) {
        is List<*> -> value
        is Collection<*> -> value.toList()
        is Array<*> -> value.toList()
        else -> null
    }
}

internal fun resolveCollectionPath(context: Map<String, Any?>, path: String): Collection<*>? {
    val value = resolvePath(context, path) ?: return null
    return when (value) {
        is Collection<*> -> value
        is Array<*> -> value.toList()
        is Iterable<*> -> value.toList()
        else -> null
    }
}

internal fun resolvePath(context: Map<String, Any?>, path: String): Any? {
    val segments = path.split('.')
    var current: Any? = context
    for (segment in segments) {
        if (segment.isEmpty()) return null
        current = when (val value = current) {
            is Map<*, *> -> if (value.containsKey(segment)) value[segment] else return null
            null -> return null
            else -> readProperty(value, segment) ?: return null
        }
    }
    return current
}

private fun readProperty(target: Any, name: String): Any? {
    val capitalized = name.replaceFirstChar { it.uppercaseChar() }
    val candidateNames = listOf(name, "get$capitalized", "is$capitalized")
    val method = target::class.java.methods.firstOrNull { method ->
        method.parameterCount == 0 &&
            method.name in candidateNames &&
            method.declaringClass != Any::class.java
    } ?: return null
    return try {
        method.invoke(target)
    } catch (_: IllegalAccessException) {
        null
    } catch (_: InvocationTargetException) {
        null
    }
}
