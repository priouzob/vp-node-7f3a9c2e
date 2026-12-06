package com.vitalpulse.app.data.remote

import com.vitalpulse.app.domain.model.ReleaseCommitEntry
import com.vitalpulse.app.domain.model.ReleaseManifest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("target_commitish") val targetCommitish: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class GitHubAssetDto(
    val id: Long = 0L,
    val name: String = "",
    val size: Long = 0L,
    val url: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

@Serializable
data class GitHubCommitListItemDto(
    val sha: String = "",
    val commit: GitHubCommitInnerDto = GitHubCommitInnerDto()
)

@Serializable
data class GitHubCompareDto(
    val commits: List<GitHubCommitListItemDto> = emptyList()
)

@Serializable
data class GitHubCommitInnerDto(
    val message: String = "",
    val author: GitHubCommitAuthorDto = GitHubCommitAuthorDto()
)

@Serializable
data class GitHubCommitAuthorDto(
    val name: String = ""
)

@Singleton
class GitHubUpdaterClient @Inject constructor(
    @Named("noRedirectClient") private val noRedirectClient: OkHttpClient,
    @Named("standardClient") private val standardClient: OkHttpClient,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    suspend fun fetchLatestReleaseManifest(
        owner: String,
        repo: String,
        patToken: String
    ): Result<ReleaseManifest?> = withContext(ioDispatcher) {
        runCatching {
            val apiUrl = "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/releases/latest"
            val reqBuilder = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "VitalPulse-Updater")
                .get()

            if (patToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${patToken.trim()}")
            }

            standardClient.newCall(reqBuilder.build()).execute().use { response ->
                if (response.code == 404) return@use null
                if (response.code == 401 || response.code == 403) {
                    error("Accès refusé (HTTP ${response.code}). Vérifiez le token GitHub privé ou le nom du dépôt.")
                }
                if (!response.isSuccessful) {
                    error("Erreur API GitHub HTTP ${response.code}")
                }
                val dto = json.decodeFromString<GitHubReleaseDto>(response.body?.string().orEmpty())

                val manifestAsset = dto.assets.firstOrNull {
                    it.name.equals("release-manifest.json", ignoreCase = true)
                }
                val apkAsset = dto.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }

                if (manifestAsset != null) {
                    val manifestJson = fetchAssetText(manifestAsset, patToken)
                    if (manifestJson != null) {
                        val parsed = runCatching {
                            json.decodeFromString<ReleaseManifest>(manifestJson)
                        }.getOrNull()
                        if (parsed != null) {
                            return@use parsed.copy(
                                tagName = parsed.tagName.ifBlank { dto.tagName },
                                publishedAt = parsed.publishedAt.ifBlank { dto.publishedAt },
                                apkAssetId = parsed.apkAssetId ?: apkAsset?.id,
                                apkAssetName = parsed.apkAssetName.ifBlank { apkAsset?.name ?: "VitalPulse-release.apk" },
                                apkDownloadUrl = parsed.apkDownloadUrl.ifBlank { apkAsset?.url.orEmpty() },
                                apkSizeBytes = if (parsed.apkSizeBytes > 0) parsed.apkSizeBytes else (apkAsset?.size ?: 0L)
                            )
                        }
                    }
                }

                if (apkAsset == null) return@use null
                val fallbackVersionCode = parseVersionCodeFromTag(dto.tagName, dto.name)
                ReleaseManifest(
                    versionCode = fallbackVersionCode,
                    versionName = dto.tagName.ifBlank { dto.name },
                    tagName = dto.tagName,
                    commitSha = dto.targetCommitish.take(7),
                    commitMessage = dto.body.lines().firstOrNull()?.take(140).orEmpty(),
                    publishedAt = dto.publishedAt,
                    apkAssetName = apkAsset.name,
                    apkAssetId = apkAsset.id,
                    apkDownloadUrl = apkAsset.url.ifBlank { apkAsset.browserDownloadUrl },
                    apkSizeBytes = apkAsset.size,
                    apkSha256 = ""
                )
            }
        }
    }

    suspend fun downloadApkAsset(
        manifest: ReleaseManifest,
        owner: String,
        repo: String,
        patToken: String,
        destFile: File,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(ioDispatcher) {
        runCatching {
            destFile.parentFile?.mkdirs()
            val assetApiUrl = when {
                manifest.apkAssetId != null && manifest.apkAssetId > 0 ->
                    "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/releases/assets/${manifest.apkAssetId}"
                else -> manifest.apkDownloadUrl
            }
            require(assetApiUrl.isNotBlank()) { "URL de l'APK introuvable dans la release GitHub" }

            executeWithSafeGitHubRedirect(assetApiUrl, patToken).use { response ->
                if (!response.isSuccessful) {
                    error("Échec du téléchargement APK (HTTP ${response.code})")
                }
                val body = response.body ?: error("Réponse APK vide")
                val total = if (body.contentLength() > 0) body.contentLength() else manifest.apkSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var readTotal = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n <= 0) break
                            output.write(buffer, 0, n)
                            digest.update(buffer, 0, n)
                            readTotal += n
                            onProgress(readTotal, total)
                        }
                        output.flush()
                    }
                }

                if (manifest.apkSha256.isNotBlank()) {
                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualSha.equals(manifest.apkSha256, ignoreCase = true)) {
                        destFile.delete()
                        error("Empreinte SHA-256 invalide (APK corrompu)")
                    }
                }
            }
            destFile
        }
    }

    suspend fun fetchCatalogJson(
        owner: String,
        repo: String,
        patToken: String
    ): Result<String> = withContext(ioDispatcher) {
        runCatching {
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val useRawPublic = patToken.isBlank()
            val url = if (useRawPublic) {
                "https://raw.githubusercontent.com/$cleanOwner/$cleanRepo/main/catalog/foods_catalog.json"
            } else {
                "https://api.github.com/repos/$cleanOwner/$cleanRepo/contents/catalog/foods_catalog.json"
            }
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "VitalPulse-Updater")
                .apply {
                    if (!useRawPublic) {
                        header("Accept", "application/vnd.github.raw+json")
                        header("X-GitHub-Api-Version", "2022-11-28")
                        header("Authorization", "Bearer ${patToken.trim()}")
                    }
                }
                .get()
                .build()

            standardClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Impossible de synchroniser le catalogue (HTTP ${resp.code})")
                }
                resp.body?.string().orEmpty()
            }
        }
    }

    suspend fun fetchRecentCommits(
        owner: String,
        repo: String,
        baseSha: String,
        headRef: String,
        patToken: String
    ): List<ReleaseCommitEntry> = withContext(ioDispatcher) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        if (cleanOwner.isBlank() || cleanRepo.isBlank()) return@withContext emptyList()

        val validBase = baseSha.isNotBlank() && !baseSha.equals("local", ignoreCase = true)
        val url = if (validBase && headRef.isNotBlank()) {
            "https://api.github.com/repos/$cleanOwner/$cleanRepo/compare/$baseSha...$headRef"
        } else {
            "https://api.github.com/repos/$cleanOwner/$cleanRepo/commits?per_page=8"
        }

        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "VitalPulse-Updater")
            .apply {
                if (patToken.isNotBlank()) {
                    header("Authorization", "Bearer ${patToken.trim()}")
                }
            }
            .get()
            .build()

        runCatching {
            standardClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string().orEmpty()
                parseCommitsPayload(raw, isCompare = validBase && headRef.isNotBlank())
            }
        }.getOrDefault(emptyList())
    }

    fun parseCommitsPayload(rawJson: String, isCompare: Boolean): List<ReleaseCommitEntry> {
        if (rawJson.isBlank()) return emptyList()
        val items = if (isCompare) {
            runCatching { json.decodeFromString<GitHubCompareDto>(rawJson).commits.reversed() }
                .getOrNull()
                ?: runCatching { json.decodeFromString<List<GitHubCommitListItemDto>>(rawJson) }.getOrDefault(emptyList())
        } else {
            runCatching { json.decodeFromString<List<GitHubCommitListItemDto>>(rawJson) }.getOrDefault(emptyList())
        }
        return items.take(8).mapNotNull { dto ->
            val msg = dto.commit.message.lines().firstOrNull()?.trim().orEmpty()
            if (msg.isBlank()) null
            else ReleaseCommitEntry(
                sha = dto.sha.take(7),
                message = msg.take(120),
                author = dto.commit.author.name.trim()
            )
        }
    }

    private fun fetchAssetText(asset: GitHubAssetDto, patToken: String): String? {
        val targetUrl = asset.url.ifBlank { asset.browserDownloadUrl }
        if (targetUrl.isBlank()) return null
        return runCatching {
            executeWithSafeGitHubRedirect(targetUrl, patToken).use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }

    /**
     * Fetches a GitHub Release asset without forwarding the GitHub Authorization header to
     * external presigned CDN/S3 redirect targets (which reject requests carrying Bearer tokens).
     */
    private fun executeWithSafeGitHubRedirect(url: String, patToken: String): Response {
        val initialReq = Request.Builder()
            .url(url)
            .header("Accept", "application/octet-stream")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "VitalPulse-Updater")
            .apply {
                if (patToken.isNotBlank() && url.contains("api.github.com")) {
                    header("Authorization", "Bearer ${patToken.trim()}")
                }
            }
            .get()
            .build()

        val firstResp = noRedirectClient.newCall(initialReq).execute()
        if (firstResp.code in 300..399) {
            val redirectUrl = firstResp.header("Location")
            firstResp.close()
            if (redirectUrl.isNullOrBlank()) {
                error("Redirection GitHub sans en-tête Location")
            }
            val cleanReq = Request.Builder()
                .url(redirectUrl)
                .header("User-Agent", "VitalPulse-Updater")
                .get()
                .build()
            return standardClient.newCall(cleanReq).execute()
        }
        return firstResp
    }

    private fun parseVersionCodeFromTag(tagName: String, releaseName: String): Int {
        val match = Regex("(\\d+)").findAll("$tagName $releaseName").lastOrNull()?.value?.toIntOrNull()
        return match ?: 1
    }
}
