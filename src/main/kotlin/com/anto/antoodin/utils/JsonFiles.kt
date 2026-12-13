package com.anto.antoodin.utils

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.odtheking.odin.OdinMod
import com.odtheking.odin.utils.modMessage
import java.io.File

/** AntoOdin's own JSON files in `config/odin/addons/`, pretty-printed with one shared Gson. */
object JsonFiles {
    @PublishedApi internal val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    @PublishedApi internal fun file(name: String) = File(OdinMod.configFile, "addons/$name")

    /** The file parsed as [T], or null if it's missing, empty or unreadable. */
    inline fun <reified T> read(name: String): T? =
        runCatching { gson.fromJson<T>(file(name).readText(), object : TypeToken<T>() {}.type) }.getOrNull()

    /** Writes [value]; a failure is reported in chat as "Couldn't save [what]". */
    inline fun <reified T> write(name: String, value: T, what: String) {
        runCatching {
            val file = file(name)
            file.parentFile.mkdirs()
            file.writeText(gson.toJson(value, object : TypeToken<T>() {}.type))
        }.onFailure { modMessage("§cCouldn't save $what: ${it.message}") }
    }
}
