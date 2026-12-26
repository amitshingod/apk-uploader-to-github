package com.example.data.github

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class UploadStage {
    CHECKING_EXISTING,
    STREAMING_BASE64,
    WAITING_GITHUB_COMMIT,
}

data class UploadProgress(
    val stage: UploadStage,
    val bytesSent: Long,
    val totalBytes: Long,
    val existingShaFound: String? = null,
    val speedBytesPerSec: Long = 0L,
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesSent.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class UploadRequestParams(
    val apkUri: Uri,
    val fileSizeBytes: Long,
    val token: String,
    val owner: String,
    val repo: String,
    val branch: String,
    val destinationPath: String,
    val commitMessage: String,
)

data class UploadSuccessResult(
    val htmlUrl: String,
    val downloadUrl: String?,
    val commitSha: String?,
    val fileSha: String?,
    val wasUpdate: Boolean,
    val normalizedPath: String,
)

sealed interface UploadOutcome {
    data class Success(val result: UploadSuccessResult) : UploadOutcome
    data class Failure(
        val httpCode: Int?,
        val title: String,
        val message: String,
        val githubDetail: String? = null,
    ) : UploadOutcome
}

class GitHubUploader(context: Context) {
    private val appContext = context.applicationContext

    // Deliberately no HTTP body/header logging interceptor so Authorization tokens never leak to Logcat.
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val activeCall = AtomicReference<Call?>(null)
    private val isCancelledFlag = AtomicBoolean(false)

    fun cancelActiveUpload() {
        isCancelledFlag.set(true)
        activeCall.getAndSet(null)?.cancel()
    }

    suspend fun uploadApk(
        params: UploadRequestParams,
        onProgress: (UploadProgress) -> Unit,
    ): UploadOutcome = withContext(Dispatchers.IO) {
        isCancelledFlag.set(false)
        val owner = params.owner.trim()
        val repo = params.repo.trim()
        val branch = params.branch.trim()
        val token = params.token.trim()
        val normalizedPath = normalizeRepoPath(params.destinationPath)
            ?: return@withContext UploadOutcome.Failure(
                httpCode = null,
                title = "Invalid Destination Path",
                message = "Enter a valid relative file path (for example: apps/MyApp.apk). Do not include '..' or empty path segments.",
            )

        val encodedPath = encodePathSegments(normalizedPath)
        val encodedOwner = encodeSegment(owner)
        val encodedRepo = encodeSegment(repo)
        val encodedBranch = encodeSegment(branch)

        val getUrl =
            "$GITHUB_API_BASE/repos/$encodedOwner/$encodedRepo/contents/$encodedPath?ref=$encodedBranch"
        val putUrl =
            "$GITHUB_API_BASE/repos/$encodedOwner/$encodedRepo/contents/$encodedPath"

        // Step 1: GET existing file metadata to retrieve SHA if the file already exists.
        onProgress(
            UploadProgress(
                stage = UploadStage.CHECKING_EXISTING,
                bytesSent = 0L,
                totalBytes = params.fileSizeBytes,
            ),
        )

        val existingSha: String? = try {
            val getRequest = Request.Builder()
                .url(getUrl)
                .get()
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
                .header("User-Agent", USER_AGENT)
                .build()

            val getResponse = executeCancellable(getRequest)
            getResponse.use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                when (resp.code) {
                    200 -> {
                        val trimmed = bodyStr.trimStart()
                        if (trimmed.startsWith("[")) {
                            return@withContext UploadOutcome.Failure(
                                httpCode = 422,
                                title = "Path Is a Directory",
                                message = "'$normalizedPath' already exists as a folder in the repository. Include a file name like '$normalizedPath/app.apk'.",
                            )
                        }
                        runCatching { JSONObject(bodyStr).optString("sha").takeIf { it.isNotBlank() } }
                            .getOrNull()
                    }
                    404 -> null // File does not exist yet (or repo/branch missing, caught on PUT)
                    else -> {
                        return@withContext mapHttpError(
                            code = resp.code,
                            responseBody = bodyStr,
                            owner = owner,
                            repo = repo,
                            branch = branch,
                            path = normalizedPath,
                            isRateLimited = resp.header("X-RateLimit-Remaining") == "0",
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext mapNetworkException(e)
        }

        if (isCancelledFlag.get()) {
            throw CancellationException("Upload cancelled")
        }

        // Step 2: Stream Base64 JSON payload directly from the picked APK Uri.
        val actualFileSize = resolveAccurateFileSize(params.apkUri, params.fileSizeBytes)
        val totalBase64Length = if (actualFileSize > 0L) ((actualFileSize + 2L) / 3L) * 4L else -1L

        val jsonPrefix = buildString {
            append("{\"message\":")
            append(JSONObject.quote(params.commitMessage.trim()))
            append(",\"branch\":")
            append(JSONObject.quote(branch))
            if (!existingSha.isNullOrBlank()) {
                append(",\"sha\":")
                append(JSONObject.quote(existingSha))
            }
            append(",\"content\":\"")
        }.toByteArray(Charsets.UTF_8)
        val jsonSuffix = "\"}".toByteArray(Charsets.UTF_8)

        onProgress(
            UploadProgress(
                stage = UploadStage.STREAMING_BASE64,
                bytesSent = 0L,
                totalBytes = actualFileSize,
                existingShaFound = existingSha,
            ),
        )

        val requestBody = StreamingGitHubPutBody(
            openStream = {
                appContext.contentResolver.openInputStream(params.apkUri)
                    ?: throw IOException("Could not open the selected APK file. Please pick it again.")
            },
            jsonPrefix = jsonPrefix,
            jsonSuffix = jsonSuffix,
            expectedRawFileSize = actualFileSize,
            expectedBase64Length = totalBase64Length,
            cancelled = isCancelledFlag,
            onBytesProgress = { rawBytesSent, speedBps ->
                val stage = if (actualFileSize > 0L && rawBytesSent >= actualFileSize) {
                    UploadStage.WAITING_GITHUB_COMMIT
                } else {
                    UploadStage.STREAMING_BASE64
                }
                onProgress(
                    UploadProgress(
                        stage = stage,
                        bytesSent = rawBytesSent,
                        totalBytes = actualFileSize,
                        existingShaFound = existingSha,
                        speedBytesPerSec = speedBps,
                    ),
                )
            },
        )

        val putRequest = Request.Builder()
            .url(putUrl)
            .put(requestBody)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
            .header("User-Agent", USER_AGENT)
            .build()

        return@withContext try {
            val response = executeCancellable(putRequest)
            response.use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (resp.code in 200..201) {
                    val root = runCatching { JSONObject(bodyStr) }.getOrNull()
                    val contentObj = root?.optJSONObject("content")
                    val commitObj = root?.optJSONObject("commit")
                    val fallbackUrl =
                        "https://github.com/$encodedOwner/$encodedRepo/blob/$encodedBranch/$encodedPath"
                    val htmlUrl = contentObj?.optString("html_url")?.takeIf { it.isNotBlank() }
                        ?: commitObj?.optString("html_url")?.takeIf { it.isNotBlank() }
                        ?: fallbackUrl
                    val downloadUrl = contentObj?.optString("download_url")?.takeIf { it.isNotBlank() }
                    val fileSha = contentObj?.optString("sha")?.takeIf { it.isNotBlank() }
                    val commitSha = commitObj?.optString("sha")?.takeIf { it.isNotBlank() }

                    UploadOutcome.Success(
                        UploadSuccessResult(
                            htmlUrl = htmlUrl,
                            downloadUrl = downloadUrl,
                            commitSha = commitSha,
                            fileSha = fileSha,
                            wasUpdate = existingSha != null,
                            normalizedPath = normalizedPath,
                        ),
                    )
                } else {
                    mapHttpError(
                        code = resp.code,
                        responseBody = bodyStr,
                        owner = owner,
                        repo = repo,
                        branch = branch,
                        path = normalizedPath,
                        isRateLimited = resp.header("X-RateLimit-Remaining") == "0",
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isCancelledFlag.get()) {
                throw CancellationException("Upload cancelled")
            }
            mapNetworkException(e)
        }
    }

    private suspend fun executeCancellable(request: Request): Response =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            activeCall.set(call)
            continuation.invokeOnCancellation {
                isCancelledFlag.set(true)
                call.cancel()
            }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        activeCall.compareAndSet(call, null)
                        if (continuation.isCancelled || isCancelledFlag.get()) {
                            return
                        }
                        continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        activeCall.compareAndSet(call, null)
                        if (continuation.isCancelled) {
                            response.close()
                            return
                        }
                        continuation.resume(response)
                    }
                },
            )
        }

    private fun resolveAccurateFileSize(uri: Uri, fallbackSize: Long): Long {
        runCatching {
            appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) return afd.length
            }
        }
        return fallbackSize
    }

    private fun mapHttpError(
        code: Int,
        responseBody: String,
        owner: String,
        repo: String,
        branch: String,
        path: String,
        isRateLimited: Boolean,
    ): UploadOutcome.Failure {
        val githubMessage = runCatching {
            val json = JSONObject(responseBody)
            val msg = json.optString("message").takeIf { it.isNotBlank() }
            val errors = json.optJSONArray("errors")
            if (errors != null && errors.length() > 0) {
                val firstErr = errors.optJSONObject(0)?.optString("message")
                if (!firstErr.isNullOrBlank()) "$msg ($firstErr)" else msg
            } else {
                msg
            }
        }.getOrNull()

        val lowerMsg = githubMessage.orEmpty().lowercase()
        return when (code) {
            401 -> UploadOutcome.Failure(
                httpCode = 401,
                title = "Invalid Token (401)",
                message = "GitHub rejected your Personal Access Token. Verify that it is active, not expired, and pasted without extra spaces.",
                githubDetail = githubMessage,
            )
            403 -> if (isRateLimited || lowerMsg.contains("rate limit")) {
                UploadOutcome.Failure(
                    httpCode = 403,
                    title = "Rate Limited (403)",
                    message = "GitHub API rate limit reached for this token or network. Wait a short time and retry.",
                    githubDetail = githubMessage,
                )
            } else {
                UploadOutcome.Failure(
                    httpCode = 403,
                    title = "Permission Denied (403)",
                    message = "Your token does not have write access to $owner/$repo. For fine-grained tokens, grant 'Contents: Read and write' on this repository.",
                    githubDetail = githubMessage,
                )
            }
            404 -> UploadOutcome.Failure(
                httpCode = 404,
                title = "Repo or Branch Not Found (404)",
                message = "Could not access '$owner/$repo' (branch '$branch'). Confirm the repository name, branch, and that your token has Contents read/write access.",
                githubDetail = githubMessage,
            )
            409 -> UploadOutcome.Failure(
                httpCode = 409,
                title = "Conflict (409)",
                message = "'$path' was modified on GitHub while uploading. Please tap Upload again to fetch the latest SHA and retry.",
                githubDetail = githubMessage,
            )
            413 -> UploadOutcome.Failure(
                httpCode = 413,
                title = "File Too Large (413)",
                message = "This APK exceeds GitHub's ~100 MB REST Contents API limit. Upload files larger than 100 MB as a GitHub Release asset instead.",
                githubDetail = githubMessage,
            )
            422 -> when {
                lowerMsg.contains("too large") || lowerMsg.contains("100") || lowerMsg.contains("size") ->
                    UploadOutcome.Failure(
                        httpCode = 422,
                        title = "File Too Large (422)",
                        message = "GitHub rejected the file because it exceeds the ~100 MB Contents API limit. Use GitHub Releases for larger APKs.",
                        githubDetail = githubMessage,
                    )
                lowerMsg.contains("sha") ->
                    UploadOutcome.Failure(
                        httpCode = 422,
                        title = "SHA Mismatch (422)",
                        message = "The target file's SHA did not match. Retry the upload to refresh the latest SHA automatically.",
                        githubDetail = githubMessage,
                    )
                lowerMsg.contains("branch") || lowerMsg.contains("reference") ->
                    UploadOutcome.Failure(
                        httpCode = 422,
                        title = "Branch Not Found (422)",
                        message = "Branch '$branch' was not accepted by GitHub. Make sure the branch exists in '$owner/$repo'.",
                        githubDetail = githubMessage,
                    )
                else ->
                    UploadOutcome.Failure(
                        httpCode = 422,
                        title = "Validation Error (422)",
                        message = "GitHub rejected the request parameters for '$path'. Check the branch name, path characters, and file size (<100 MB).",
                        githubDetail = githubMessage,
                    )
            }
            in 500..599 -> UploadOutcome.Failure(
                httpCode = code,
                title = "GitHub Server Error ($code)",
                message = "GitHub experienced a temporary error while committing your APK. Please try again in a moment.",
                githubDetail = githubMessage,
            )
            else -> UploadOutcome.Failure(
                httpCode = code,
                title = "Upload Failed (HTTP $code)",
                message = "GitHub returned an unexpected response while uploading '$path'.",
                githubDetail = githubMessage,
            )
        }
    }

    private fun mapNetworkException(error: Exception): UploadOutcome.Failure = when (error) {
        is UnknownHostException -> UploadOutcome.Failure(
            httpCode = null,
            title = "No Internet Connection",
            message = "Could not reach api.github.com. Check your Wi-Fi or mobile data connection and try again.",
            githubDetail = error.localizedMessage,
        )
        is SocketTimeoutException -> UploadOutcome.Failure(
            httpCode = null,
            title = "Upload Timed Out",
            message = "The connection timed out before GitHub finished receiving the APK. Try again on a faster connection.",
            githubDetail = error.localizedMessage,
        )
        else -> UploadOutcome.Failure(
            httpCode = null,
            title = "Network or File Error",
            message = error.localizedMessage ?: "An unexpected error occurred while reading or uploading the APK.",
        )
    }

    companion object {
        private const val GITHUB_API_BASE = "https://api.github.com"
        private const val GITHUB_API_VERSION = "2022-11-28"
        private const val USER_AGENT = "APK-Uploader-to-GitHub-Android/1.0"

        fun normalizeRepoPath(raw: String): String? {
            val cleaned = raw.trim().replace('\\', '/').trim('/')
            if (cleaned.isEmpty()) return null
            val segments = cleaned.split('/').filter { it.isNotEmpty() }
            if (segments.isEmpty()) return null
            if (segments.any { it == "." || it == ".." }) return null
            return segments.joinToString("/")
        }

        private fun encodeSegment(segment: String): String =
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

        private fun encodePathSegments(normalizedPath: String): String =
            normalizedPath.split('/').joinToString("/") { encodeSegment(it) }
    }
}

/**
 * Custom OkHttp RequestBody that streams the JSON payload + Base64-encoded APK content
 * directly from the content:// InputStream in 48 KB chunks (exact multiple of 3 bytes).
 * This avoids loading large APKs or their Base64 strings into memory.
 */
private class StreamingGitHubPutBody(
    private val openStream: () -> InputStream,
    private val jsonPrefix: ByteArray,
    private val jsonSuffix: ByteArray,
    private val expectedRawFileSize: Long,
    private val expectedBase64Length: Long,
    private val cancelled: AtomicBoolean,
    private val onBytesProgress: (rawBytesSent: Long, speedBytesPerSec: Long) -> Unit,
) : RequestBody() {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override fun contentType() = jsonMediaType

    override fun contentLength(): Long {
        return if (expectedBase64Length >= 0L) {
            jsonPrefix.size.toLong() + expectedBase64Length + jsonSuffix.size.toLong()
        } else {
            -1L
        }
    }

    override fun writeTo(sink: BufferedSink) {
        sink.write(jsonPrefix)

        // 49,152 bytes (48 KB) is an exact multiple of 3, guaranteeing no '=' padding appears mid-stream.
        val buffer = ByteArray(3 * 16 * 1024)
        var totalRawRead = 0L
        val startTimeNs = System.nanoTime()
        var lastEmitNs = startTimeNs

        openStream().use { input ->
            while (true) {
                if (cancelled.get()) {
                    throw IOException("Upload cancelled by user")
                }
                val filled = readFullChunk(input, buffer)
                if (filled <= 0) break

                val base64Chunk = Base64.encode(buffer, 0, filled, Base64.NO_WRAP)
                sink.write(base64Chunk)
                totalRawRead += filled

                val nowNs = System.nanoTime()
                if (nowNs - lastEmitNs >= PROGRESS_EMIT_INTERVAL_NS) {
                    val elapsedSec = ((nowNs - startTimeNs).coerceAtLeast(1L)) / 1_000_000_000.0
                    val speedBps = (totalRawRead / elapsedSec).toLong()
                    onBytesProgress(totalRawRead, speedBps)
                    lastEmitNs = nowNs
                }
            }
        }

        if (expectedRawFileSize > 0L && totalRawRead != expectedRawFileSize) {
            throw IOException(
                "APK size changed while reading (expected $expectedRawFileSize bytes, read $totalRawRead bytes). Please re-select the file and retry.",
            )
        }

        sink.write(jsonSuffix)
        sink.flush()

        val elapsedSec = ((System.nanoTime() - startTimeNs).coerceAtLeast(1L)) / 1_000_000_000.0
        val finalSpeed = (totalRawRead / elapsedSec).toLong()
        onBytesProgress(totalRawRead, finalSpeed)
    }

    /**
     * Reads until [buffer] is completely filled or EOF is reached, so intermediate chunks
     * are always exact multiples of 3 bytes for lossless chunked Base64 encoding.
     */
    private fun readFullChunk(input: InputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read == -1) break
            offset += read
        }
        return offset
    }

    companion object {
        private const val PROGRESS_EMIT_INTERVAL_NS = 75_000_000L // ~75ms
    }
}
