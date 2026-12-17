package com.unciv.logic.automation.civilization

import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** A private backend holds the OpenAI credential. No key is embedded in the APK. */
internal object GptStrategyClient {
    @Volatile var endpoint: String = ""
    @Volatile var accessToken: String = ""
    @Volatile var lastStatus: String = "GPT non configuré"

    data class DialogueResult(val reply: String, val order: String = "NONE")

    fun chat(civilization: String, cities: Int, history: List<String>): DialogueResult {
        val target = endpoint.trim()
        val token = accessToken
        if (target.isEmpty() || token.isBlank()) return DialogueResult("GPT non connecté. Configurez la connexion dans le menu.")
        var connection: HttpsURLConnection? = null
        return try {
            val url = URL(target)
            require(url.protocol == "https" && url.userInfo == null)
            val conn = url.openConnection() as HttpsURLConnection
            connection = conn
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 4000
            conn.readTimeout = 25000
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer " + token)
            val body = JsonValue(JsonValue.ValueType.`object`)
            body.addChild("mode", JsonValue("chat"))
            body.addChild("civilization", JsonValue(civilization))
            body.addChild("cities", JsonValue(cities.toLong()))
            val messages = JsonValue(JsonValue.ValueType.array)
            history.takeLast(8).forEach { messages.addChild(JsonValue(it.take(500))) }
            body.addChild("history", messages)
            conn.outputStream.use { it.write(body.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json).toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != 200) return DialogueResult("Connexion GPT indisponible : HTTP " + conn.responseCode)
            conn.inputStream.bufferedReader().use {
                val result = JsonReader().parse(it.readText())
                DialogueResult(result.getString("reply", "Réponse vide"), result.getString("order", "NONE"))
            }
        } catch (_: Exception) {
            DialogueResult("Connexion GPT indisponible.")
        } finally {
            connection?.disconnect()
        }
    }

    fun choose(civilization: String, cities: Int, candidates: List<String>): String? {
        val target = endpoint.trim()
        if (target.isEmpty() || accessToken.isBlank() || candidates.isEmpty()) return null
        var connection: HttpsURLConnection? = null
        return try {
            val url = URL(target)
            require(url.protocol == "https" && url.userInfo == null)
            val conn = url.openConnection() as HttpsURLConnection
            connection = conn
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 4000
            conn.readTimeout = 8000
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer " + accessToken)
            val body = JsonValue(JsonValue.ValueType.`object`)
            body.addChild("civilization", JsonValue(civilization))
            body.addChild("cities", JsonValue(cities.toLong()))
            val choices = JsonValue(JsonValue.ValueType.array)
            candidates.forEach { choices.addChild(JsonValue(it)) }
            body.addChild("candidates", choices)
            conn.outputStream.use { it.write(body.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json).toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != 200) {
                lastStatus = "GPT indisponible : HTTP " + conn.responseCode
                return null
            }
            val result = conn.inputStream.bufferedReader().use { JsonReader().parse(it.readText()) }
            val choice = result.getString("technology", "")
            if (choice in candidates) {
                lastStatus = "GPT : recherche " + choice
                choice
            } else {
                lastStatus = "GPT : décision invalide"
                null
            }
        } catch (_: Exception) {
            lastStatus = "GPT indisponible — stratégie locale"
            null
        } finally {
            connection?.disconnect()
        }
    }
}
