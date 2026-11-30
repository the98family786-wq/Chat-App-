package com.example.data.repository

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

class AiTranslationRepository {
    private val model by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    suspend fun translateMessage(text: String, targetLanguage: String): Result<String> {
        if (text.isBlank()) return Result.failure(IllegalArgumentException("Message text is empty."))
        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(
                    "Translate the following chat message naturally into $targetLanguage. Return ONLY the translated text without quotes or commentary:\n\n$text"
                )
            }
            val translated = response.text?.trim()
            if (!translated.isNullOrBlank()) {
                Result.success(translated)
            } else {
                Result.failure(IllegalStateException("Translation returned empty output."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            Result.failure(IllegalStateException("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI translation failed", e)
            Result.failure(e)
        }
    }

    suspend fun suggestSmartReplies(recentContext: String): Result<List<String>> {
        if (recentContext.isBlank()) return Result.success(emptyList())
        return try {
            val response = withTimeout(45_000L) {
                model.generateContent(
                    "Given this recent chat snippet, suggest 3 concise, natural quick-reply options (each under 6 words), separated by newlines only:\n\n$recentContext"
                )
            }
            val lines = response.text.orEmpty()
                .lines()
                .map { it.trim().trimStart('-', '*', '•', '1', '2', '3', '.', ' ') }
                .filter { it.isNotBlank() }
                .take(3)
            Result.success(lines)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Smart reply timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Smart reply failed", e)
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "AiTranslationRepo"
    }
}
