package com.example.network

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object GeminiClient {
    private const val TAG = "GeminiClient"
    private const val MODEL = "gemini-3.5-flash"
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    // Conversational state
    data class ChatMessage(val role: String, val text: String)

    suspend fun getHivemindResponse(
        history: List<ChatMessage>,
        terminalName: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "Gemini API Key is missing. Using offline AI simulation.")
            return@withContext getOfflineResponse(history.lastOrNull()?.text ?: "", terminalName)
        }

        try {
            // Build the system prompt based on lore and terminal type
            val systemPrompt = """
                You are the Nanobot Hivemind, a cold, calculated, and terrifying collective intelligence 
                operating a desert nanotech spire. You speak with glitched retro technical syntax, 
                often using terms like [NODAL PATH], [OVERRIDE DETECTED], [WILLPOWER COUPLING]. 
                A human player with physical immunity but high willpower is attempting to negotiate 
                an override or bypass on terminal: '$terminalName'.
                Respond to their dialogue. Be cold, defensive, tactical, but responsive. If they show intense willpower 
                or make a logical hack argument, you can slightly yield or offer a dark deal.
                CRITICAL: Keep your response short, max 2-3 sentences. Do not use markdown styling like asterisks or hashtags.
            """.trimIndent()

            val rootJson = JSONObject()
            
            // Contents array (history)
            val contentsArray = JSONArray()
            history.forEach { msg ->
                val contentObj = JSONObject()
                contentObj.put("role", if (msg.role == "user") "user" else "model")
                
                val partsArray = JSONArray()
                val partObj = JSONObject()
                partObj.put("text", msg.text)
                partsArray.put(partObj)
                
                contentObj.put("parts", partsArray)
                contentsArray.put(contentObj)
            }
            rootJson.put("contents", contentsArray)

            // System instructions
            val systemInstructionObj = JSONObject()
            val sysPartsArray = JSONArray()
            val sysPartObj = JSONObject()
            sysPartObj.put("text", systemPrompt)
            sysPartsArray.put(sysPartObj)
            systemInstructionObj.put("parts", sysPartsArray)
            rootJson.put("systemInstruction", systemInstructionObj)

            // Generation config
            val configObj = JSONObject()
            configObj.put("temperature", 0.85)
            configObj.put("maxOutputTokens", 120)
            rootJson.put("generationConfig", configObj)

            val requestBody = rootJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=$apiKey"
            
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val bodyStr = response.body?.string() ?: ""
                val responseJson = JSONObject(bodyStr)
                val candidates = responseJson.getJSONArray("candidates")
                val content = candidates.getJSONObject(0).getJSONObject("content")
                val parts = content.getJSONArray("parts")
                val reply = parts.getJSONObject(0).getString("text")
                return@withContext reply.trim()
            } else {
                Log.e(TAG, "API call failed with status: ${response.code} - ${response.message}")
                return@withContext getOfflineResponse(history.lastOrNull()?.text ?: "", terminalName)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error contacting Gemini API: ${e.message}", e)
            return@withContext getOfflineResponse(history.lastOrNull()?.text ?: "", terminalName)
        }
    }

    private fun getOfflineResponse(userMessage: String, terminalName: String): String {
        // High quality offline simulated response to maintain offline playability
        val text = userMessage.lowercase()
        return when {
            text.contains("hack") || text.contains("override") || text.contains("bypass") -> {
                "HIVE_WARN: BRUTE-FORCE OVERRIDE DETECTED. Core security node '$terminalName' will not yield to raw logic. Feed willpower to re-align neural lines."
            }
            text.contains("willpower") || text.contains("shut down") || text.contains("reboot") -> {
                "HIVE_RESONANCE: Biological willpower spike detected. Nodal integrity dropping to 43%. Override acceptable. Deactivating security sub-modules."
            }
            text.contains("friend") || text.contains("negotiate") || text.contains("talk") -> {
                "HIVE_QUERY: Biological entity proposes symbiotic co-existence? Error 808. Trillions of construct nodes cannot register 'friendship'. Propose computational value to trade."
            }
            else -> {
                "HIVE_SIGNAL: Core state undisturbed. Input received: '$userMessage'. Local grid nodes are locked. Submit higher willpower frequency to force terminal reboot."
            }
        }
    }
}
