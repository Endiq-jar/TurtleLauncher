package app.endiq.turtlelauncher.feature.download.platform.github

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import app.endiq.turtlelauncher.feature.log.Logging
import app.endiq.turtlelauncher.utils.path.UrlManager
import okhttp3.HttpUrl
import okhttp3.Request
import java.io.IOException

/** Small unauthenticated client for public GitHub repository search and release assets. */
internal object GitHubApiClient {
    private val client by lazy { UrlManager.createOkHttpClient() }

    class ApiException(val statusCode: Int, message: String) : IOException(message)

    fun searchRepositories(query: String, page: Int, sort: String?): JsonElement {
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("api.github.com")
            .addPathSegment("search")
            .addPathSegment("repositories")
            .addQueryParameter("q", query)
            .addQueryParameter("page", page.toString())
            .addQueryParameter("per_page", "20")
            .apply { sort?.let { addQueryParameter("sort", it) } }
            .addQueryParameter("order", "desc")
            .build()
        return get(url)
    }

    fun releases(repository: String, page: Int): JsonElement {
        val parts = repository.split('/')
        require(parts.size == 2 && parts.all { it.isNotBlank() && it != "." && it != ".." }) {
            "Invalid GitHub repository name."
        }
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("api.github.com")
            .addPathSegment("repos")
            .addPathSegment(parts[0])
            .addPathSegment(parts[1])
            .addPathSegment("releases")
            .addQueryParameter("per_page", "100")
            .addQueryParameter("page", page.toString())
            .build()
        return get(url)
    }

    private fun get(url: HttpUrl): JsonElement {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "TurtleLauncher")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val remaining = response.header("X-RateLimit-Remaining")
                val message = if ((response.code == 403 || response.code == 429) && remaining == "0") {
                    "GitHub's public API rate limit was reached. Wait a little and search again."
                } else {
                    "GitHub returned HTTP ${response.code} while loading downloads."
                }
                Logging.w("GitHubApiClient", "GET ${url.encodedPath} -> HTTP ${response.code}")
                throw ApiException(response.code, message)
            }
            return runCatching { JsonParser.parseString(body) }
                .getOrElse { throw ApiException(response.code, "GitHub returned invalid JSON.") }
        }
    }
}
