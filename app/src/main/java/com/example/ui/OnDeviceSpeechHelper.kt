package com.example.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

sealed interface LocalVoiceState {
    data object Idle : LocalVoiceState
    data class Listening(val partialText: String = "") : LocalVoiceState
    data class Error(val message: String, val showSettingsAction: Boolean = false) : LocalVoiceState
}

/**
 * Strictly on-device speech-to-text helper.
 * Never falls back to cloud-based SpeechRecognizer so voice audio stays on the device.
 */
class OnDeviceSpeechHelper(
    private val context: Context,
    private val onStateChange: (LocalVoiceState) -> Unit,
    private val onFinalText: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    fun isStrictlyOnDeviceAvailable(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    }

    fun startListening(languageTag: String = "pt-BR") {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            onStateChange(
                LocalVoiceState.Error(
                    message = "Transcrição 100% local exige Android 12 ou superior. Para sua privacidade, o app não envia áudio para a nuvem.",
                    showSettingsAction = false
                )
            )
            return
        }

        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            onStateChange(
                LocalVoiceState.Error(
                    message = "Este aparelho não oferece reconhecimento de voz offline nativo. Nenhum áudio foi enviado para fora.",
                    showSettingsAction = true
                )
            )
            return
        }

        stopAndRelease()

        try {
            val onDevice = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            recognizer = onDevice
            onDevice.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onStateChange(LocalVoiceState.Listening(""))
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        onStateChange(LocalVoiceState.Listening(partial))
                    }
                }

                override fun onResults(results: Bundle?) {
                    val finalText = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    stopAndRelease()
                    if (finalText.isNotEmpty()) {
                        onFinalText(finalText)
                    }
                    onStateChange(LocalVoiceState.Idle)
                }

                override fun onError(error: Int) {
                    val (msg, openSettings) = mapError(error)
                    stopAndRelease()
                    if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        onStateChange(LocalVoiceState.Error(msg, showSettingsAction = false))
                    } else {
                        onStateChange(LocalVoiceState.Error(msg, showSettingsAction = openSettings))
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            onStateChange(LocalVoiceState.Listening(""))
            onDevice.startListening(intent)
        } catch (e: Exception) {
            stopAndRelease()
            onStateChange(
                LocalVoiceState.Error(
                    message = "Não foi possível iniciar o ditado offline: ${e.localizedMessage ?: "erro interno"}.",
                    showSettingsAction = true
                )
            )
        }
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
            stopAndRelease()
            onStateChange(LocalVoiceState.Idle)
        }
    }

    fun stopAndRelease() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
            // Safe teardown
        } finally {
            recognizer = null
        }
    }

    private fun mapError(code: Int): Pair<String, Boolean> {
        return when (code) {
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                "Pacote offline de Português (BR) não está instalado. Baixe-o nas configurações de voz do sistema para transcrever sem enviar áudio." to true
            }
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> {
                "Reconhecimento offline indisponível sem o pacote local instalado. Nenhum áudio foi enviado para a nuvem." to true
            }
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                "Permissão de microfone necessária para ditar notas localmente." to false
            }
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                "Nenhuma fala detectada. Toque no microfone e tente novamente." to false
            }
            SpeechRecognizer.ERROR_AUDIO -> {
                "Erro ao capturar áudio do microfone." to false
            }
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                "O reconhecedor de voz está ocupado. Aguarde um instante." to false
            }
            else -> {
                "Falha no reconhecimento offline (código $code). Verifique se o pacote PT-BR está baixado." to true
            }
        }
    }

    companion object {
        fun openVoiceSettings(context: Context) {
            val candidates = listOf(
                Intent("com.android.settings.TTS_SETTINGS"),
                Intent(Settings.ACTION_LOCALE_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            for (intent in candidates) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return
                }
            }
        }
    }
}
