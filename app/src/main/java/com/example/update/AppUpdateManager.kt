package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    return UpdatePreferences(repoSlug = slug, autoCheckEnabled = autoCheck)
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

    val endpoint = "https://api.github.com/repos/$slug/releases/latest"
    var connection: HttpURLConnection? = null
    try {
      connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8_000
        readTimeout = 8_000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "TapCadence/${BuildConfig.VERSION_NAME}")
      }

      val code = connection.responseCode
      if (code == HttpURLConnection.HTTP_NOT_FOUND) {
        return@withContext UpdateCheckState.Error("No published releases found for $slug")
      }
      if (code !in 200..299) {
        return@withContext UpdateCheckState.Error("Update server returned HTTP $code")
      }

      val body = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
      val json = JSONObject(body)
      val tag = json.optString("tag_name").trim()
      if (tag.isEmpty()) {
        return@withContext UpdateCheckState.Error("Latest release has no version tag")
      }

      val releasePageUrl = json.optString("html_url").trim()
      if (!isSafeHttpsUrl(releasePageUrl)) {
        return@withContext UpdateCheckState.Error("Release URL is missing or invalid")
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
        return@withContext UpdateCheckState.UpToDate(
          currentVersion = currentVer,
          checkedAtMs = System.currentTimeMillis(),
        )
      }

      val title = json.optString("name").trim().ifEmpty { "TapCadence v$displayVer" }
      val rawNotes = json.optString("body").trim()
      val notes = if (rawNotes.length > 260) rawNotes.take(257) + "..." else rawNotes
      val publishedAt = json.optString("published_at").take(10)

      UpdateCheckState.UpdateAvailable(
        ReleaseInfo(
          tagName = tag,
          displayVersion = displayVer,
          title = title,
          notes = notes,
          publishedAt = publishedAt,
          releasePageUrl = releasePageUrl,
          directApkUrl = directApkUrl,
          apkFileName = apkFileName,
        ),
      )
    } catch (e: Exception) {
      UpdateCheckState.Error(e.localizedMessage ?: "Unable to reach release server")
    } finally {
      connection?.disconnect()
    }
  }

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
    const val DEFAULT_REPO_SLUG = "vaelmir/tapcadence"
    private const val PREFS_NAME = "tapcadence_update_prefs"
    private const val KEY_REPO_SLUG = "github_repo_slug"
    private const val KEY_AUTO_CHECK = "auto_check_enabled"
    private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    fun normalizeRepoSlug(raw: String): String {
      val trimmed = raw.trim()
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
