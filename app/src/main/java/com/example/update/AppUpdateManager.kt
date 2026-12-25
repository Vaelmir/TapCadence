package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
  val tagName: String,
  val displayVersion: String,
  val title: String,
  val notes: String,
  val publishedAt: String,
  val releasePageUrl: String,
  val directApkUrl: String?,
  val apkFileName: String?,
  val isPreRelease: Boolean = false,
) {
  val downloadUrl: String
    get() = directApkUrl ?: releasePageUrl
}

sealed class UpdateCheckState {
  data object Idle : UpdateCheckState()
  data object NotConfigured : UpdateCheckState()
  data object Checking : UpdateCheckState()
  data class UpToDate(val currentVersion: String, val checkedAtMs: Long) : UpdateCheckState()
  data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckState()
  data class Error(val message: String) : UpdateCheckState()
}

data class UpdatePreferences(
  val repoSlug: String = AppUpdateManager.DEFAULT_REPO_SLUG,
  val autoCheckEnabled: Boolean = true,
)

class AppUpdateManager(private val context: Context) {

  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadPreferences(): UpdatePreferences {
    val slug = prefs.getString(KEY_REPO_SLUG, DEFAULT_REPO_SLUG)?.trim().orEmpty()
      .ifBlank { DEFAULT_REPO_SLUG }
    val autoCheck = prefs.getBoolean(KEY_AUTO_CHECK, true)
    return UpdatePreferences(repoSlug = normalizeRepoSlug(slug), autoCheckEnabled = autoCheck)
  }

  fun savePreferences(repoSlug: String, autoCheckEnabled: Boolean) {
    prefs.edit()
      .putString(KEY_REPO_SLUG, normalizeRepoSlug(repoSlug))
      .putBoolean(KEY_AUTO_CHECK, autoCheckEnabled)
      .apply()
  }

  suspend fun checkForUpdates(rawSlug: String? = null): UpdateCheckState = withContext(Dispatchers.IO) {
    val slug = normalizeRepoSlug(rawSlug ?: loadPreferences().repoSlug)
    if (slug.isBlank()) {
      return@withContext UpdateCheckState.NotConfigured
    }
    if (!REPO_SLUG_REGEX.matches(slug)) {
      return@withContext UpdateCheckState.Error("Use GitHub format: owner/repository")
    }

    try {
      // 1) Try standard /releases/latest first.
      val latestResponse = fetchUrl("https://api.github.com/repos/$slug/releases/latest")
      val releaseJson: JSONObject? = when {
        latestResponse.code in 200..299 && latestResponse.body != null -> {
          JSONObject(latestResponse.body)
        }
        latestResponse.code == HttpURLConnection.HTTP_NOT_FOUND -> {
          // 2) Fallback to /releases list so pre-releases are also detected (GitHub returns 404 on /latest for pre-releases).
          val listResponse = fetchUrl("https://api.github.com/repos/$slug/releases?per_page=10")
          when {
            listResponse.code in 200..299 && listResponse.body != null -> {
              pickLatestNonDraftRelease(JSONArray(listResponse.body))
            }
            listResponse.code == HttpURLConnection.HTTP_NOT_FOUND -> {
              return@withContext UpdateCheckState.Error(
                "Repository or releases not reachable at github.com/$slug/releases (make sure the repo is public and has a published release).",
              )
            }
            else -> {
              return@withContext UpdateCheckState.Error("GitHub returned HTTP ${listResponse.code}")
            }
          }
        }
        latestResponse.code == 403 -> {
          return@withContext UpdateCheckState.Error("GitHub API rate limit reached. Try again later or open Releases below.")
        }
        else -> {
          return@withContext UpdateCheckState.Error("GitHub returned HTTP ${latestResponse.code}")
        }
      }

      if (releaseJson == null) {
        return@withContext UpdateCheckState.Error(
          "No published releases found yet at github.com/$slug/releases.",
        )
      }

      parseReleaseObject(releaseJson)
    } catch (e: Exception) {
      UpdateCheckState.Error(e.localizedMessage ?: "Unable to reach GitHub Releases")
    }
  }

  private fun parseReleaseObject(json: JSONObject): UpdateCheckState {
    val tag = json.optString("tag_name").trim()
    if (tag.isEmpty()) {
      return UpdateCheckState.Error("Latest release has no version tag")
    }

    val releasePageUrl = json.optString("html_url").trim()
    if (!isSafeHttpsUrl(releasePageUrl)) {
      return UpdateCheckState.Error("Release URL is missing or invalid")
    }

    var directApkUrl: String? = null
    var apkFileName: String? = null
    val assets = json.optJSONArray("assets")
    if (assets != null) {
      for (i in 0 until assets.length()) {
        val asset = assets.optJSONObject(i) ?: continue
        val name = asset.optString("name")
        val url = asset.optString("browser_download_url")
        if (name.endsWith(".apk", ignoreCase = true) && isSafeHttpsUrl(url)) {
          directApkUrl = url
          apkFileName = name
          break
        }
      }
    }

    val displayVer = cleanVersion(tag)
    val currentVer = cleanVersion(BuildConfig.VERSION_NAME)
    if (!isNewerVersion(candidate = displayVer, current = currentVer)) {
      return UpdateCheckState.UpToDate(
        currentVersion = currentVer,
        checkedAtMs = System.currentTimeMillis(),
      )
    }

    val title = json.optString("name").trim().ifEmpty { "TapCadence v$displayVer" }
    val rawNotes = json.optString("body").trim()
    val notes = if (rawNotes.length > 260) rawNotes.take(257) + "..." else rawNotes
    val publishedAt = json.optString("published_at").take(10)
    val isPreRelease = json.optBoolean("prerelease", false)

    return UpdateCheckState.UpdateAvailable(
      ReleaseInfo(
        tagName = tag,
        displayVersion = displayVer,
        title = title,
        notes = notes,
        publishedAt = publishedAt,
        releasePageUrl = releasePageUrl,
        directApkUrl = directApkUrl,
        apkFileName = apkFileName,
        isPreRelease = isPreRelease,
      ),
    )
  }

  private fun fetchUrl(urlString: String): HttpResult {
    var connection: HttpURLConnection? = null
    return try {
      connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        instanceFollowRedirects = true
        connectTimeout = 8_000
        readTimeout = 8_000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "TapCadence/${BuildConfig.VERSION_NAME}")
      }
      val code = connection.responseCode
      val body = if (code in 200..299) {
        BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
      } else {
        null
      }
      HttpResult(code = code, body = body)
    } finally {
      connection?.disconnect()
    }
  }

  private data class HttpResult(val code: Int, val body: String?)

  fun openDownloadLink(url: String): Boolean {
    if (!isSafeHttpsUrl(url)) return false
    return try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      false
    }
  }

  companion object {
    const val DEFAULT_REPO_SLUG = "Vaelmir/TapCadence"
    const val DEFAULT_RELEASES_URL = "https://github.com/Vaelmir/TapCadence/releases"
    private const val PREFS_NAME = "tapcadence_update_prefs"
    private const val KEY_REPO_SLUG = "github_repo_slug"
    private const val KEY_AUTO_CHECK = "auto_check_enabled"
    private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    fun releasesPageUrlFor(slug: String): String {
      val normalized = normalizeRepoSlug(slug).ifBlank { DEFAULT_REPO_SLUG }
      return "https://github.com/$normalized/releases"
    }

    fun pickLatestNonDraftRelease(array: JSONArray): JSONObject? {
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        if (!obj.optBoolean("draft", false)) {
          return obj
        }
      }
      return null
    }

    fun normalizeRepoSlug(raw: String): String {
      val withoutQuery = raw.trim()
        .substringBefore("?")
        .substringBefore("#")
      val trimmed = withoutQuery
        .removePrefix("https://www.github.com/")
        .removePrefix("http://www.github.com/")
        .removePrefix("www.github.com/")
        .removePrefix("https://github.com/")
        .removePrefix("http://github.com/")
        .removePrefix("github.com/")
        .removeSuffix("/")
        .removeSuffix(".git")
      val parts = trimmed.split("/").filter { it.isNotBlank() }
      return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else trimmed
    }

    fun cleanVersion(version: String): String =
      version.trim().removePrefix("v").removePrefix("V").substringBefore("-")

    fun isNewerVersion(candidate: String, current: String): Boolean {
      val cParts = cleanVersion(candidate).split(".").map { it.toIntOrNull() ?: 0 }
      val curParts = cleanVersion(current).split(".").map { it.toIntOrNull() ?: 0 }
      val maxLen = maxOf(cParts.size, curParts.size)
      for (i in 0 until maxLen) {
        val c = cParts.getOrElse(i) { 0 }
        val cur = curParts.getOrElse(i) { 0 }
        if (c != cur) return c > cur
      }
      return false
    }

    fun isSafeHttpsUrl(url: String): Boolean =
      url.startsWith("https://", ignoreCase = true)
  }
}
