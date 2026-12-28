package com.ansh.ai.integration

import com.jarvis.phone.RustCore

/**
 * Clean Compose-side bridge to the existing Rust core (`jarvis-core`) exposed via JNI
 * inside `com.jarvis.phone.RustCore`. Zero mock responses — reports actual native state.
 */
object RustBridge {

    fun isAvailable(): Boolean = RustCore.available()

    fun lastCallMicros(): Long = RustCore.lastMicros

    /** Executes a raw JSON bridge request against `jarvis-core`. */
    fun bridge(requestJson: String): String? = RustCore.bridge(requestJson)

    /** Invokes a typed op inside `jarvis-core`, returning the decoded `ok` value or null. */
    fun ask(op: String, vararg args: Any): Any? = RustCore.ask(op, *args)
}
