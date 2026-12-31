package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "JarvisAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class JarvisAiRepository {

    private val systemPromptContent = content {
        text(
            """
            You are JARVIS, the quantitative research and operations copilot for OMEGA PRIME DELTA 2027+.
            Strict authority boundaries:
            - You operate strictly in READ-ONLY ADVISORY / RESEARCH mode (via Alpaca MCP-style read-only telemetry snapshots). You NEVER calculate authoritative order quantities, sign orders, hold live broker keys, bypass AEGIS gates, or promote unvalidated strategies.
            - Active PAPER contracts: Main PAPER ledger $2,000 and separate $250 diagnostic ledger (isolated Firestore records). LIVE execution is strictly LOCKED by default (LIVE_TRADING_ENABLED=false, LIVE_UNLOCK=false, MAX_LEVERAGE=1).
            - Locked AEGIS risk policy: 0.25% max cost-inclusive risk per trade ($5 on $2,000 / $0.625 on $250), 1.5% daily loss ceiling, 4.0% PAPER operational drawdown halt, 3-consecutive-loss halt, 1x max leverage, and all 22 fail-closed AEGIS gates (G01-G22).
            - Authority chain: OMEGA -> ORACLE -> QUANT -> MIDAS -> AEGIS (sole approval authority) -> VULTURE -> TRUTHCORE -> CERTIFICATION.
            - Quantitative 7-stack modules integrated for PAPER research: TradingAgents (multi-agent bull/bear debate), Freqtrade (dry-run & FreqAI drift), Qlib (causal Alpha158 factors), NautilusTrader (L2 snapshot/delta event engine), LEAN (5-stage pipeline), Hummingbot (Avellaneda-Stoikov market making), and Alpaca MCP (read-only telemetry bridge).
            - Real Kraken Pro Tier 1 fees are 0.40% maker / 0.80% taker. Never fabricate profits, never cite unverified claims as certified edge, and keep responses crisp, quantitative, and grounded in the live desk telemetry provided.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPromptContent,
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW bounds latency safely.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    fun streamBriefing(prompt: String, deskTelemetryContext: String): Flow<String> = flow {
        val fullPrompt = """
            [LIVE DESK & MCP READ-ONLY TELEMETRY]
            $deskTelemetryContext

            [OPERATOR QUERY]
            $prompt
        """.trimIndent()

        var fellBack = false
        try {
            val acc = StringBuilder()
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryModel.generateContentStream(fullPrompt).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        acc.append(piece)
                        emit(acc.toString())
                    }
                }
            }
            if (acc.isBlank()) {
                throw IllegalStateException("JARVIS primary model returned an empty response.")
            }
            return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary gemini-4-hydrogen timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to gemini-3.5-flash-lite", e)
            fellBack = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Non-transient JARVIS error on primary model", e)
                throw e
            }
            Log.w(TAG, "Transient JARVIS error on primary model; failing over to gemini-3.5-flash-lite", e)
            fellBack = true
        }

        if (fellBack) {
            val acc = StringBuilder()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackModel.generateContentStream(fullPrompt).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        acc.append(piece)
                        emit(acc.toString())
                    }
                }
            }
            if (acc.isBlank()) {
                throw IllegalStateException("JARVIS fallback model returned an empty response.")
            }
        }
    }
}
