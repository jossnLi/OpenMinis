package com.openminis.app

import org.json.JSONArray
import org.json.JSONObject

/**
 * Key-order-insensitive JSON text, standing in for `JSONObject.similar`.
 *
 * [T-glass-selectbar] Kotlin 2.2 resolves `org.json.JSONObject` to the android.jar
 * stub on the unit-test classpath, and that stub declares neither `similar()` nor
 * `keySet()` — the two calls the old assertions used. Canonicalising to sorted-key
 * JSON keeps exactly what those assertions were checking (same structure, same
 * values, key order ignored) without depending on which `JSONObject` the compiler
 * happened to pick.
 */
fun canonicalJson(value: Any?): String = when (value) {
    is JSONObject -> value.keys()
        .asSequence()
        .toList()
        .sorted()
        .joinToString(separator = ",", prefix = "{", postfix = "}") { key ->
            JSONObject.quote(key) + ":" + canonicalJson(value.get(key))
        }
    is JSONArray -> (0 until value.length())
        .joinToString(separator = ",", prefix = "[", postfix = "]") { canonicalJson(value.get(it)) }
    // Numbers are rendered by their own toString so 1 and 1.0 stay distinguishable,
    // the way similar() compared the boxed objects.
    is Number -> value.toString()
    else -> JSONObject.quote(value.toString())
}
