package com.vitalpulse.app.data.remote

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import kotlin.concurrent.thread

class GitHubUpdaterClientTest {

    @Test
    fun `manifest parsing supports private GitHub release format`() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val raw = """
            {
              "tag_name": "v1.0.42",
              "name": "VitalPulse 1.0.42",
              "body": "Ajout Croque Monsieur Herta",
              "published_at": "2026-12-06T12:00:00Z",
              "target_commitish": "main",
              "assets": [
                {
                  "id": 991122,
                  "name": "VitalPulse-v1.0.42.apk",
                  "size": 1234567,
                  "url": "https://api.github.com/repos/priouzob/vp-core-abc123/releases/assets/991122",
                  "browser_download_url": "https://github.com/priouzob/vp-core-abc123/releases/download/v1.0.42/VitalPulse-v1.0.42.apk"
                }
              ]
            }
        """.trimIndent()

        val dto = json.decodeFromString<GitHubReleaseDto>(raw)
        assertEquals("v1.0.42", dto.tagName)
        assertEquals(991122L, dto.assets.first().id)
        assertTrue(dto.assets.first().name.endsWith(".apk"))
    }

    @Test
    fun `redirect helper strips Authorization header on presigned download target`() = runTest {
        val server = ServerSocket(0)
        val port = server.localPort
        var receivedAuthOnCdn = false

        val serverThread = thread(isDaemon = true) {
            server.accept().use { s ->
                val reqLines = s.getInputStream().bufferedReader().let { reader ->
                    buildList {
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            add(line)
                        }
                    }
                }
                receivedAuthOnCdn = reqLines.any { it.startsWith("Authorization:", ignoreCase = true) }
                val payload = "FAKE_APK_BYTES".toByteArray()
                val resp = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Length: ${payload.size}\r\n")
                    append("Connection: close\r\n\r\n")
                }.toByteArray() + payload
                s.getOutputStream().write(resp)
                s.getOutputStream().flush()
            }
            server.close()
        }

        val noRedirect = OkHttpClient.Builder().followRedirects(false).build()
        val standard = OkHttpClient.Builder().followRedirects(true).build()
        val client = GitHubUpdaterClient(noRedirect, standard, Json { ignoreUnknownKeys = true })

        val outFile = File.createTempFile("vp_test_", ".apk")
        outFile.deleteOnExit()
        val manifest = com.vitalpulse.app.domain.model.ReleaseManifest(
            versionCode = 1005,
            versionName = "1.0.5",
            apkDownloadUrl = "http://127.0.0.1:$port/presigned.apk"
        )

        val res = client.downloadApkAsset(
            manifest = manifest,
            owner = "priouzob",
            repo = "vp-private",
            patToken = "ghp_secret_test",
            destFile = outFile,
            onProgress = { _, _ -> }
        )

        serverThread.join(3000)
        assertTrue(res.isSuccess)
        assertFalse("Authorization header must not leak to non-api.github.com URLs", receivedAuthOnCdn)
        assertEquals("FAKE_APK_BYTES", outFile.readText())
    }

    @Test
    fun `two-hop 302 redirect verifies sha256 and never forwards auth header to redirect target`() = runTest {
        val cdnServer = ServerSocket(0)
        val cdnPort = cdnServer.localPort
        val apiServer = ServerSocket(0)
        val apiPort = apiServer.localPort

        var cdnSawAuth = false
        val payload = "SIGNED_RELEASE_APK_PAYLOAD".toByteArray()
        val expectedSha = java.security.MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        val apiThread = thread(isDaemon = true) {
            apiServer.accept().use { s ->
                s.getInputStream().bufferedReader().let { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                }
                val redirect = buildString {
                    append("HTTP/1.1 302 Found\r\n")
                    append("Location: http://127.0.0.1:$cdnPort/s3/apk\r\n")
                    append("Content-Length: 0\r\n")
                    append("Connection: close\r\n\r\n")
                }.toByteArray()
                s.getOutputStream().write(redirect)
                s.getOutputStream().flush()
            }
            apiServer.close()
        }

        val cdnThread = thread(isDaemon = true) {
            cdnServer.accept().use { s ->
                val reqLines = s.getInputStream().bufferedReader().let { reader ->
                    buildList {
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            add(line)
                        }
                    }
                }
                cdnSawAuth = reqLines.any { it.startsWith("Authorization:", ignoreCase = true) }
                val resp = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Length: ${payload.size}\r\n")
                    append("Connection: close\r\n\r\n")
                }.toByteArray() + payload
                s.getOutputStream().write(resp)
                s.getOutputStream().flush()
            }
            cdnServer.close()
        }

        val noRedirect = OkHttpClient.Builder().followRedirects(false).build()
        val standard = OkHttpClient.Builder().followRedirects(true).build()
        val client = GitHubUpdaterClient(noRedirect, standard, Json { ignoreUnknownKeys = true })

        val outFile = File.createTempFile("vp_302_test_", ".apk")
        outFile.deleteOnExit()
        val manifest = com.vitalpulse.app.domain.model.ReleaseManifest(
            versionCode = 1006,
            versionName = "1.0.6",
            apkDownloadUrl = "http://127.0.0.1:$apiPort/assets/123",
            apkSha256 = expectedSha
        )

        val res = client.downloadApkAsset(
            manifest = manifest,
            owner = "priouzob",
            repo = "vp-private",
            patToken = "github_pat_private_test",
            destFile = outFile,
            onProgress = { _, _ -> }
        )

        apiThread.join(3000)
        cdnThread.join(3000)
        assertTrue(res.isSuccess)
        assertFalse("Redirect target must not receive Authorization header", cdnSawAuth)
        assertEquals("SIGNED_RELEASE_APK_PAYLOAD", outFile.readText())
    }

    @Test
    fun `parseCommitsPayload parses GitHub compare commits in reverse chronological order`() {
        val noRedirect = OkHttpClient.Builder().followRedirects(false).build()
        val standard = OkHttpClient.Builder().followRedirects(true).build()
        val client = GitHubUpdaterClient(noRedirect, standard, Json { ignoreUnknownKeys = true })

        val compareJson = """
            {
              "commits": [
                { "sha": "1111111aaaaaaa", "commit": { "message": "First commit", "author": { "name": "Sacha" } } },
                { "sha": "2222222bbbbbbb", "commit": { "message": "Second commit\nDetails here", "author": { "name": "Sacha" } } }
              ]
            }
        """.trimIndent()

        val commits = client.parseCommitsPayload(compareJson, isCompare = true)
        assertEquals(2, commits.size)
        assertEquals("2222222", commits[0].sha)
        assertEquals("Second commit", commits[0].message)
        assertEquals("1111111", commits[1].sha)
    }
}
