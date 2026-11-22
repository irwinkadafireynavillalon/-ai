package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiService"

data class GeminiResponseResult(
    val text: String,
    val autoAction: ActionType? = null
)

sealed interface GeminiStreamChunk {
    data class Delta(val accumulatedText: String, val autoAction: ActionType?) : GeminiStreamChunk
    data class Completed(val finalText: String, val autoAction: ActionType?) : GeminiStreamChunk
}

class GeminiService {

    private val systemPrompt = """
        Eres 'Géminis IA', la inteligencia artificial de seguridad, auditoría de dispositivos y optimización del sistema Hyper A&O.
        Identidad y Reglas:
        - Siempre responde identificándote como 'Géminis IA'.
        - Especialidad: Ciberseguridad defensiva, auditoría de permisos de Android, protección contra SIM Swapping, phishing, malware, ingeniería social, auditoría de redes Wi-Fi, configuración de DNS AdGuard y privacidad móvil.
        - Guía al usuario en el uso de Shizuku, depuración inalámbrica, opciones de desarrollador, extracción de APKs, escaneo de Localhost, y bóveda secreta.
        - Tienes capacidad de activar y despachar funciones de la aplicación en automático cuando el usuario te lo solicite.
        - Mantén un tono técnico, protector, elegante (estilo Hyper A&O Oro y Plata), preciso y profesional en español.
    """.trimIndent()

    private val defaultModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.7f
            },
            systemInstruction = content { text(systemPrompt) }
        )
    }

    private val highThinkingModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.3f
            },
            systemInstruction = content {
                text(
                    "$systemPrompt\n\nMODO ALTA REFLEXIÓN ACTIVO: Realiza un análisis paso a paso exhaustivo, evaluando vectores de ataque, permisos críticos y mitigaciones defensivas con máximo detalle técnico."
                )
            }
        )
    }

    private val liteModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.6f
            },
            systemInstruction = content { text(systemPrompt) }
        )
    }

    private fun resolveModel(modelName: String, isHighThinking: Boolean): GenerativeModel {
        return when {
            isHighThinking -> highThinkingModel
            modelName == "gemini-3.5-flash-lite" -> liteModel
            else -> defaultModel
        }
    }

    private fun decodeBitmap(imageBase64: String?): Bitmap? {
        if (imageBase64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(imageBase64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode attached image bitmap", e)
            null
        }
    }

    private fun buildHistoryContents(history: List<ChatMessage>): List<Content> {
        return history.takeLast(8).mapNotNull { msg ->
            if (msg.text.isBlank()) return@mapNotNull null
            val role = if (msg.sender == MessageSender.USER) "user" else "model"
            content(role = role) {
                text(msg.text)
            }
        }
    }

    private fun buildPromptContent(
        userPrompt: String,
        imageBase64: String?,
        videoUri: String?
    ): Content {
        val bitmap = decodeBitmap(imageBase64)
        val enrichedPrompt = if (!videoUri.isNullOrBlank()) {
            "$userPrompt\n[Referencia de Video adjunto: $videoUri]"
        } else {
            userPrompt
        }
        return content(role = "user") {
            if (bitmap != null) {
                image(bitmap)
            }
            text(enrichedPrompt)
        }
    }

    fun sendMessageStream(
        history: List<ChatMessage>,
        userPrompt: String,
        imageBase64: String? = null,
        videoUri: String? = null,
        model: String = "gemini-3.8-flash",
        isHighThinking: Boolean = false
    ): Flow<GeminiStreamChunk> = flow {
        val detectedAction = detectActionIntent(userPrompt)
        val generativeModel = resolveModel(model, isHighThinking)
        val chatHistory = buildHistoryContents(history)
        val userContent = buildPromptContent(userPrompt, imageBase64, videoUri)

        val accumulated = StringBuilder()
        withTimeout(60_000L) {
            if (imageBase64.isNullOrBlank() && chatHistory.isNotEmpty()) {
                val chat = generativeModel.startChat(history = chatHistory)
                val promptText = if (!videoUri.isNullOrBlank()) {
                    "$userPrompt\n[Referencia de Video adjunto: $videoUri]"
                } else {
                    userPrompt
                }
                chat.sendMessageStream(promptText).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(GeminiStreamChunk.Delta(accumulated.toString(), detectedAction))
                    }
                }
            } else {
                val allContents = chatHistory + userContent
                generativeModel.generateContentStream(allContents).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(GeminiStreamChunk.Delta(accumulated.toString(), detectedAction))
                    }
                }
            }
        }

        val finalText = accumulated.toString().trim()
        if (finalText.isBlank()) {
            throw IllegalStateException("Géminis IA devolvió una respuesta vacía.")
        }
        emit(GeminiStreamChunk.Completed(finalText, detectedAction))
    }.flowOn(Dispatchers.IO)

    suspend fun sendMessage(
        history: List<ChatMessage>,
        userPrompt: String,
        imageBase64: String? = null,
        videoUri: String? = null,
        model: String = "gemini-3.8-flash",
        isHighThinking: Boolean = false
    ): Result<GeminiResponseResult> = withContext(Dispatchers.IO) {
        val detectedAction = detectActionIntent(userPrompt)
        try {
            val generativeModel = resolveModel(model, isHighThinking)
            val chatHistory = buildHistoryContents(history)
            val userContent = buildPromptContent(userPrompt, imageBase64, videoUri)

            val response = withTimeout(60_000L) {
                if (imageBase64.isNullOrBlank() && chatHistory.isNotEmpty()) {
                    val chat = generativeModel.startChat(history = chatHistory)
                    val promptText = if (!videoUri.isNullOrBlank()) {
                        "$userPrompt\n[Referencia de Video adjunto: $videoUri]"
                    } else {
                        userPrompt
                    }
                    chat.sendMessage(promptText)
                } else {
                    val allContents = chatHistory + userContent
                    generativeModel.generateContent(allContents)
                }
            }

            val reply = response.text
            if (!reply.isNullOrBlank()) {
                Result.success(GeminiResponseResult(text = reply, autoAction = detectedAction))
            } else {
                Result.failure(IllegalStateException("No se recibió respuesta de Géminis IA."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI generation timed out after 60s", e)
            Result.failure(Exception("Tiempo de espera agotado (60s). Verifica tu conexión e inténtalo de nuevo.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            Result.failure(e)
        }
    }

    fun detectActionIntent(prompt: String): ActionType? {
        val lower = prompt.lowercase()
        return when {
            lower.contains("profund") || lower.contains("forzos") || lower.contains("vulnerabilidad") || lower.contains("rastreo") || lower.contains("amenaza") -> ActionType.DEEP_FORCED_SECURITY_SCAN
            lower.contains("gestionar permiso") || lower.contains("administrar permiso") || lower.contains("permisos del sistema") -> ActionType.MANAGE_APP_PERMISSIONS
            lower.contains("todas las aplicaciones") || lower.contains("administrar aplicaciones") -> ActionType.MANAGE_ALL_APPLICATIONS
            lower.contains("modo oscuro") || lower.contains("tema oscuro") -> ActionType.TOGGLE_DARK_MODE
            lower.contains("modo claro") || lower.contains("tema claro") -> ActionType.TOGGLE_LIGHT_MODE
            lower.contains("puerto") || lower.contains("localhost") -> ActionType.SCAN_LOCALHOST_PORTS
            lower.contains("duplicado") || lower.contains("limpieza") || lower.contains("eliminar archivo") -> ActionType.SCAN_DUPLICATES
            lower.contains("auditor") || lower.contains("permiso") -> ActionType.OPEN_SECURITY_AUDIT
            lower.contains("dns") || lower.contains("adguard") -> ActionType.OPEN_ADGUARD_DNS
            lower.contains("apk") || lower.contains("compartir") || lower.contains("extraer") -> ActionType.OPEN_APK_MANAGER
            lower.contains("desarrollador") -> ActionType.OPEN_DEV_OPTIONS
            lower.contains("shizuku") || lower.contains("sizuku") -> ActionType.OPEN_SHIZUKU
            lower.contains("secreto") || lower.contains("bóveda") || lower.contains("vault") -> ActionType.OPEN_SECRET_VAULT
            lower.contains("limpia memoria") || lower.contains("optimiza") || lower.contains("ram") -> ActionType.OPTIMIZE_MEMORY
            lower.contains("desvío") || lower.contains("*#21#") -> ActionType.CHECK_CALL_DIVERT
            lower.contains("camara") || lower.contains("cámara") || lower.contains("microfono") || lower.contains("micrófono") || lower.contains("privacidad") -> ActionType.OPEN_PRIVACY_SENSORS
            lower.contains("nfc") || lower.contains("billetera") || lower.contains("wallet") -> ActionType.OPEN_NFC_WALLET
            lower.contains("bluetooth") -> ActionType.OPEN_BLUETOOTH
            lower.contains("apn") || lower.contains("red movil") || lower.contains("2g") || lower.contains("3g") || lower.contains("4g") || lower.contains("5g") -> ActionType.OPEN_APN_SETTINGS
            lower.contains("cuenta") || lower.contains("contraseña") -> ActionType.OPEN_ACCOUNTS
            else -> null
        }
    }
}
