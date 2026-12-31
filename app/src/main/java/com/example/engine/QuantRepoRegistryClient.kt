package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class QuantRepoId(
    val displayName: String,
    val owner: String,
    val repo: String,
    val roleTag: String,
    val paperRoleSummary: String,
    val defaultLanguage: String,
) {
    TRADING_AGENTS(
        displayName = "TradingAgents",
        owner = "TauricResearch",
        repo = "TradingAgents",
        roleTag = "MULTI-AGENT",
        paperRoleSummary = "Analysts -> Bull vs Bear debate -> Trader -> AEGIS risk manager",
        defaultLanguage = "Python",
    ),
    FREQTRADE(
        displayName = "Freqtrade",
        owner = "freqtrade",
        repo = "freqtrade",
        roleTag = "DRY-RUN BOT",
        paperRoleSummary = "Closed-bar PAPER strategy backtester, ROI / trailing stop & FreqAI drift",
        defaultLanguage = "Python",
    ),
    QLIB(
        displayName = "Qlib",
        owner = "microsoft",
        repo = "qlib",
        roleTag = "ALPHA AI",
        paperRoleSummary = "Causal Alpha158 factor engine & point-in-time RankIC evaluation",
        defaultLanguage = "Python",
    ),
    NAUTILUS_TRADER(
        displayName = "NautilusTrader",
        owner = "nautechsystems",
        repo = "nautilus_trader",
        roleTag = "HFT L2 ENGINE",
        paperRoleSummary = "Event-driven L2 order-book delta reconstruction & depth-VWAP matching",
        defaultLanguage = "Rust / Python",
    ),
    LEAN(
        displayName = "LEAN",
        owner = "QuantConnect",
        repo = "Lean",
        roleTag = "5-STAGE PIPE",
        paperRoleSummary = "Universe -> Alpha -> Portfolio -> Execution -> Risk institutional flow",
        defaultLanguage = "C# / Python",
    ),
    HUMMINGBOT(
        displayName = "Hummingbot",
        owner = "hummingbot",
        repo = "hummingbot",
        roleTag = "MARKET MAKER",
        paperRoleSummary = "Avellaneda-Stoikov reservation price & inventory-skewed quoting",
        defaultLanguage = "Python / Cython",
    ),
    ALPACA_MCP(
        displayName = "Alpaca MCP",
        owner = "alpacahq",
        repo = "alpaca-mcp-server",
        roleTag = "MCP BRIDGE",
        paperRoleSummary = "Read-only Model Context Protocol JSON-RPC tools for Jarvis AI",
        defaultLanguage = "Python",
    );

    val fullSlug: String get() = "$owner/$repo"
    val htmlUrl: String get() = "https://github.com/$owner/$repo"
    val apiUrl: String get() = "https://api.github.com/repos/$owner/$repo"
}

data class QuantRepoMetadata(
    val id: QuantRepoId,
    val fullSlug: String = id.fullSlug,
    val htmlUrl: String = id.htmlUrl,
    val stars: Int? = null,
    val forks: Int? = null,
    val language: String = id.defaultLanguage,
    val defaultBranch: String = "main",
    val licenseSpdx: String = "OSS",
    val updatedDateIso: String = "",
    val description: String = id.paperRoleSummary,
    val liveSynced: Boolean = false,
    val syncError: String? = null,
)

/**
 * Fetches live repository metadata from the public GitHub REST API for all 7 open-source
 * quantitative trading repositories showcased in the PAPER testing stack.
 */
class QuantRepoRegistryClient {

    fun baselineRegistry(): List<QuantRepoMetadata> =
        QuantRepoId.entries.map { QuantRepoMetadata(id = it) }

    suspend fun syncAllRepos(): List<QuantRepoMetadata> = withContext(Dispatchers.IO) {
        coroutineScope {
            QuantRepoId.entries.map { repoId ->
                async { fetchRepoMetadata(repoId) }
            }.awaitAll()
        }
    }

    suspend fun fetchRepoMetadata(repoId: QuantRepoId): QuantRepoMetadata = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(repoId.apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "OmegaPrime-QuantDesk-Android/2027")
            }
            val body = try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
                if (code !in 200..299) {
                    error("GitHub HTTP $code")
                }
                text
            } finally {
                conn.disconnect()
            }
            parseGitHubRepoJson(repoId, body)
        }.getOrElse { err ->
            QuantRepoMetadata(
                id = repoId,
                liveSynced = false,
                syncError = err.message ?: "Offline",
            )
        }
    }

    fun parseGitHubRepoJson(repoId: QuantRepoId, rawJson: String): QuantRepoMetadata {
        val obj = JSONObject(rawJson)
        val stars = if (obj.has("stargazers_count")) obj.optInt("stargazers_count", 0) else null
        val forks = if (obj.has("forks_count")) obj.optInt("forks_count", 0) else null
        val lang = obj.optString("language", "").takeIf { it.isNotBlank() && it != "null" } ?: repoId.defaultLanguage
        val branch = obj.optString("default_branch", "main").ifBlank { "main" }
        val pushed = obj.optString("pushed_at", "").take(10)
        val desc = obj.optString("description", "").takeIf { it.isNotBlank() && it != "null" } ?: repoId.paperRoleSummary
        val licenseObj = obj.optJSONObject("license")
        val spdx = licenseObj?.optString("spdx_id", "")?.takeIf { it.isNotBlank() && it != "null" && it != "NOASSERTION" } ?: "OSS"
        val htmlUrl = obj.optString("html_url", repoId.htmlUrl).ifBlank { repoId.htmlUrl }
        return QuantRepoMetadata(
            id = repoId,
            fullSlug = obj.optString("full_name", repoId.fullSlug).ifBlank { repoId.fullSlug },
            htmlUrl = htmlUrl,
            stars = stars,
            forks = forks,
            language = lang,
            defaultBranch = branch,
            licenseSpdx = spdx,
            updatedDateIso = pushed,
            description = desc,
            liveSynced = true,
            syncError = null,
        )
    }
}
