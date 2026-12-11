package com.example.data

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GithubReleaseInfo(
  val repo: String,
  val tagName: String,
  val versionName: String,
  val versionCode: Long,
  val ciBuildNumber: Int,
  val apkDownloadUrl: String,
  val releasePageUrl: String,
  val releaseNotes: String,
) {
  fun toAppUpdateInfo(installedVersionCode: Int): AppUpdateInfo {
    val effectiveCode =
      if (versionCode > 0L) versionCode else installedVersionCode.toLong()
    return AppUpdateInfo(
      latestVersionCode = effectiveCode,
      latestVersionName = versionName,
      downloadUrl = apkDownloadUrl.ifBlank { releasePageUrl },
      releaseNotes = releaseNotes,
      githubRepo = repo,
    )
  }
}

sealed interface GithubReleaseCheckResult {
  data class Success(val release: GithubReleaseInfo) : GithubReleaseCheckResult

  data class RepoUnavailable(val repo: String, val httpCode: Int) : GithubReleaseCheckResult

  data class Error(val message: String) : GithubReleaseCheckResult
}

object GithubReleaseChecker {
  private val VERSION_CODE_MARKER = Regex("""\[kas-version-code:(\d+)\]""")
  private val CI_BUILD_MARKER = Regex("""\[kas-ci-build:(\d+)\]""")
  private val TAG_PATTERN = Regex("""^v?([0-9]+(?:\.[0-9]+)*)(?:-b(\d+))?""", RegexOption.IGNORE_CASE)

  private val GITHUB_RELEASE_PAGE_PATTERN =
    Regex(
      """^https://github\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/releases(/latest|/tag/[^/?#]+)?/?(\?.*)?(#.*)?$""",
      RegexOption.IGNORE_CASE,
    )
  private val DRIVE_FILE_PATTERN =
    Regex("""^https://drive\.google\.com/file/d/([A-Za-z0-9_-]+)(?:/.*)?$""", RegexOption.IGNORE_CASE)
  private val DRIVE_OPEN_PATTERN =
    Regex("""^https://drive\.google\.com/open\?(?:.*&)?id=([A-Za-z0-9_-]+)(?:&.*)?$""", RegexOption.IGNORE_CASE)

  fun normalizeRepo(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val fromUrl =
      Regex("""github\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)""", RegexOption.IGNORE_CASE)
        .find(trimmed)
        ?.groupValues
        ?.getOrNull(1)
    val candidate = (fromUrl ?: trimmed).removeSuffix(".git").trim('/')
    val parts = candidate.split('/').filter { it.isNotBlank() }
    if (parts.size < 2) return ""
    val owner = parts[0]
    val repo = parts[1]
    val validPart = Regex("""^[A-Za-z0-9_.-]{1,64}$""")
    return if (validPart.matches(owner) && validPart.matches(repo)) "$owner/$repo" else ""
  }

  fun isGithubReleasePageUrl(rawUrl: String): Boolean {
    val clean = rawUrl.trim()
    return clean.isNotBlank() && GITHUB_RELEASE_PAGE_PATTERN.matches(clean)
  }

  fun normalizeDirectUrl(rawUrl: String): String {
    val clean = rawUrl.trim()
    if (clean.isBlank()) return ""
    DRIVE_FILE_PATTERN.find(clean)?.groupValues?.getOrNull(1)?.let { fileId ->
      return "https://drive.google.com/uc?export=download&id=$fileId"
    }
    DRIVE_OPEN_PATTERN.find(clean)?.groupValues?.getOrNull(1)?.let { fileId ->
      return "https://drive.google.com/uc?export=download&id=$fileId"
    }
    return clean
  }

  fun isDirectApkUrl(rawUrl: String): Boolean {
    val clean = rawUrl.trim()
    if (!clean.startsWith("https://")) return false
    if (clean.startsWith("https://play.google.com/", ignoreCase = true)) return false
    if (isGithubReleasePageUrl(clean)) return false
    return true
  }

  fun buildLatestDownloadFallback(repoInput: String, versionName: String = ""): String {
    val repo = normalizeRepo(repoInput)
    if (repo.isBlank()) return ""
    val cleanVer =
      versionName
        .trim()
        .removePrefix("v")
        .removePrefix("V")
        .takeWhile { !it.isWhitespace() }
    return if (cleanVer.isNotBlank()) {
      "https://github.com/$repo/releases/latest/download/Kas-Blok-D1-v$cleanVer.apk"
    } else {
      "https://github.com/$repo/releases/latest/download/Kas-Blok-D1-latest.apk"
    }
  }

  fun resolveEffectiveRepo(
    cloudInfo: AppUpdateInfo,
    buildConfigRepo: String,
  ): String {
    normalizeRepo(cloudInfo.githubRepo).takeIf { it.isNotBlank() }?.let { return it }
    normalizeRepo(cloudInfo.downloadUrl).takeIf { it.isNotBlank() }?.let { return it }
    return normalizeRepo(buildConfigRepo)
  }

  suspend fun fetchLatestRelease(repoInput: String): GithubReleaseCheckResult {
    val repo = normalizeRepo(repoInput)
    if (repo.isBlank()) {
      return GithubReleaseCheckResult.Error("Format repo GitHub tidak valid (contoh: nama/kas-blok-d1).")
    }
    return withContext(Dispatchers.IO) {
      var conn: HttpURLConnection? = null
      try {
        val url = URL("https://api.github.com/repos/$repo/releases/latest")
        conn =
          (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "KasBlokD1-Android")
          }
        val code = conn.responseCode
        if (code == HttpURLConnection.HTTP_OK) {
          val body = conn.inputStream.bufferedReader().use { it.readText() }
          GithubReleaseCheckResult.Success(parseReleaseJson(body, repo))
        } else if (code == HttpURLConnection.HTTP_NOT_FOUND || code == HttpURLConnection.HTTP_FORBIDDEN) {
          GithubReleaseCheckResult.RepoUnavailable(repo = repo, httpCode = code)
        } else {
          GithubReleaseCheckResult.Error("Gagal memeriksa GitHub Releases (HTTP $code).")
        }
      } catch (_: Exception) {
        GithubReleaseCheckResult.Error(
          "Tidak dapat terhubung ke GitHub. Periksa koneksi internet Anda."
        )
      } finally {
        conn?.disconnect()
      }
    }
  }

  @Suppress("UNCHECKED_CAST")
  fun parseReleaseJson(jsonText: String, repo: String): GithubReleaseInfo {
    val root = (MiniJsonParser(jsonText).parse() as? Map<String, Any?>).orEmpty()
    val tagName = (root["tag_name"] as? String).orEmpty().trim()
    val releaseName = (root["name"] as? String).orEmpty().trim()
    val htmlUrl = (root["html_url"] as? String).orEmpty().trim()
    val rawBody = (root["body"] as? String).orEmpty()

    val tagMatch = TAG_PATTERN.find(tagName)
    val parsedVerFromTag = tagMatch?.groupValues?.getOrNull(1).orEmpty()
    val parsedBuildFromTag = tagMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
    val parsedVersionCode =
      VERSION_CODE_MARKER.find(rawBody)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    val parsedCiBuild =
      CI_BUILD_MARKER.find(rawBody)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: parsedBuildFromTag

    var apkUrl = ""
    var fallbackApkUrl = ""
    val assets = root["assets"] as? List<*>
    if (assets != null) {
      for (item in assets) {
        val asset = item as? Map<String, Any?> ?: continue
        val assetName = (asset["name"] as? String).orEmpty()
        val downloadUrl = (asset["browser_download_url"] as? String).orEmpty().trim()
        if (assetName.endsWith(".apk", ignoreCase = true) && downloadUrl.startsWith("https://")) {
          if (fallbackApkUrl.isBlank()) fallbackApkUrl = downloadUrl
          if (!assetName.endsWith("-latest.apk", ignoreCase = true)) {
            apkUrl = downloadUrl
            break
          }
        }
      }
    }
    if (apkUrl.isBlank()) apkUrl = fallbackApkUrl

    val cleanVersionName =
      parsedVerFromTag.ifBlank {
        tagName.removePrefix("v").removePrefix("V").ifBlank { releaseName }
      }.take(24)

    val cleanedNotes = cleanReleaseNotes(rawBody, cleanVersionName)

    return GithubReleaseInfo(
      repo = repo,
      tagName = tagName,
      versionName = cleanVersionName,
      versionCode = parsedVersionCode,
      ciBuildNumber = parsedCiBuild,
      apkDownloadUrl = apkUrl,
      releasePageUrl = htmlUrl,
      releaseNotes = cleanedNotes,
    )
  }

  private fun cleanReleaseNotes(rawBody: String, versionName: String): String {
    val lines =
      rawBody
        .lineSequence()
        .map { it.trim() }
        .filter { line ->
          line.isNotBlank() &&
            !line.contains("[kas-version-code:") &&
            !line.contains("[kas-ci-build:") &&
            !line.startsWith("### Aplikasi Android") &&
            !line.startsWith("**Sidik Jari") &&
            !line.startsWith("- **SHA-") &&
            !line.startsWith("- **Sumber Keystore") &&
            !line.startsWith("**Cara Mengunduh")
        }
        .map { it.replace(Regex("""^\d+\.\s*"""), "").replace("**", "").replace("`", "") }
        .toList()
    val joined = lines.take(2).joinToString(" ").trim()
    return if (joined.isNotBlank()) {
      joined.take(300)
    } else if (versionName.isNotBlank()) {
      "Pembaruan aplikasi Kas Blok D1 versi $versionName siap diunduh."
    } else {
      ""
    }
  }

  fun mergeUpdateSources(
    cloudInfo: AppUpdateInfo,
    githubRelease: GithubReleaseInfo?,
    installedVersionCode: Int,
    installedVersionName: String,
    installedCiBuild: Int,
    buildConfigRepo: String,
  ): AppUpdateInfo {
    val resolvedRepo = resolveEffectiveRepo(cloudInfo, buildConfigRepo)
    val normalizedCloudUrl = normalizeDirectUrl(cloudInfo.downloadUrl)
    val cloudDirectUrl = normalizedCloudUrl.takeIf { isDirectApkUrl(it) }.orEmpty()

    if (githubRelease == null) {
      val nextUrl =
        cloudDirectUrl.ifBlank {
          if (resolvedRepo.isNotBlank() && isGithubReleasePageUrl(cloudInfo.downloadUrl)) {
            buildLatestDownloadFallback(resolvedRepo, cloudInfo.latestVersionName)
          } else {
            cloudInfo.downloadUrl
          }
        }
      return if ((resolvedRepo.isNotBlank() && cloudInfo.githubRepo != resolvedRepo) || nextUrl != cloudInfo.downloadUrl) {
        cloudInfo.copy(
          githubRepo = resolvedRepo.ifBlank { cloudInfo.githubRepo },
          downloadUrl = nextUrl,
        )
      } else {
        cloudInfo
      }
    }

    val githubCandidate =
      githubRelease.toAppUpdateInfo(installedVersionCode).copy(githubRepo = resolvedRepo)
    val githubDirectUrl =
      githubRelease.apkDownloadUrl.ifBlank {
        buildLatestDownloadFallback(resolvedRepo, githubCandidate.latestVersionName)
      }
    val effectiveGithubCandidate = githubCandidate.copy(downloadUrl = githubDirectUrl.ifBlank { githubCandidate.downloadUrl })

    val cloudAvailable =
      cloudInfo.isUpdateAvailable(
        installedVersionCode = installedVersionCode,
        installedVersionName = installedVersionName,
        installedCiBuildNumber = installedCiBuild,
      )
    val githubAvailable =
      effectiveGithubCandidate.isUpdateAvailable(
        installedVersionCode = installedVersionCode,
        installedVersionName = installedVersionName,
        installedCiBuildNumber = installedCiBuild,
        remoteCiBuildNumber = githubRelease.ciBuildNumber,
      )

    val preferredUrl =
      cloudDirectUrl
        .ifBlank { effectiveGithubCandidate.downloadUrl }
        .ifBlank { cloudInfo.downloadUrl }

    if (!cloudAvailable && !githubAvailable) {
      return cloudInfo.copy(
        githubRepo = resolvedRepo,
        downloadUrl = preferredUrl,
      )
    }

    val githubIsNewerThanCloud =
      AppUpdateInfo.compareSemanticVersions(effectiveGithubCandidate.latestVersionName, cloudInfo.latestVersionName) > 0 ||
        (effectiveGithubCandidate.latestVersionCode > cloudInfo.latestVersionCode) ||
        (githubAvailable && !cloudAvailable)

    return if (githubIsNewerThanCloud) {
      effectiveGithubCandidate
    } else {
      cloudInfo.copy(
        githubRepo = resolvedRepo,
        downloadUrl = preferredUrl,
      )
    }
  }

  private class MiniJsonParser(private val src: String) {
    private var idx = 0

    fun parse(): Any? {
      skipWs()
      return readValue()
    }

    private fun skipWs() {
      while (idx < src.length && src[idx].isWhitespace()) idx++
    }

    private fun readValue(): Any? {
      skipWs()
      if (idx >= src.length) return null
      return when (src[idx]) {
        '{' -> readObj()
        '[' -> readArr()
        '"' -> readStr()
        't', 'f' -> readBool()
        'n' -> {
          if (src.startsWith("null", idx)) idx += 4
          null
        }
        else -> readNum()
      }
    }

    private fun readObj(): Map<String, Any?> {
      idx++ // {
      val map = linkedMapOf<String, Any?>()
      skipWs()
      if (idx < src.length && src[idx] == '}') {
        idx++
        return map
      }
      while (idx < src.length) {
        skipWs()
        if (idx >= src.length || src[idx] != '"') break
        val key = readStr()
        skipWs()
        if (idx < src.length && src[idx] == ':') idx++
        val value = readValue()
        map[key] = value
        skipWs()
        if (idx < src.length && src[idx] == ',') {
          idx++
        } else {
          if (idx < src.length && src[idx] == '}') idx++
          break
        }
      }
      return map
    }

    private fun readArr(): List<Any?> {
      idx++ // [
      val list = mutableListOf<Any?>()
      skipWs()
      if (idx < src.length && src[idx] == ']') {
        idx++
        return list
      }
      while (idx < src.length) {
        list.add(readValue())
        skipWs()
        if (idx < src.length && src[idx] == ',') {
          idx++
        } else {
          if (idx < src.length && src[idx] == ']') idx++
          break
        }
      }
      return list
    }

    private fun readStr(): String {
      idx++ // "
      val sb = StringBuilder()
      while (idx < src.length) {
        val c = src[idx++]
        if (c == '"') break
        if (c == '\\' && idx < src.length) {
          when (val esc = src[idx++]) {
            '"', '\\', '/' -> sb.append(esc)
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'n' -> sb.append('\n')
            'r' -> sb.append('\r')
            't' -> sb.append('\t')
            'u' -> {
              if (idx + 4 <= src.length) {
                sb.append(src.substring(idx, idx + 4).toIntOrNull(16)?.toChar() ?: '?')
                idx += 4
              }
            }
            else -> sb.append(esc)
          }
        } else {
          sb.append(c)
        }
      }
      return sb.toString()
    }

    private fun readBool(): Boolean {
      return if (src.startsWith("true", idx)) {
        idx += 4
        true
      } else if (src.startsWith("false", idx)) {
        idx += 5
        false
      } else {
        idx++
        false
      }
    }

    private fun readNum(): Number? {
      val start = idx
      while (idx < src.length && (src[idx].isDigit() || src[idx] in listOf('-', '+', '.', 'e', 'E'))) {
        idx++
      }
      if (idx == start) {
        idx++
        return null
      }
      val raw = src.substring(start, idx)
      return raw.toLongOrNull() ?: raw.toDoubleOrNull()
    }
  }
}
