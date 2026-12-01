package com.sdaza.iptv.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import java.net.SocketTimeoutException

/**
 * The player's own retries of a stream that fails to load, before [TvPlayer]'s, which the viewer sees: the defaults try
 * up to six more times, for a minute or more of spinner.
 */
@OptIn(UnstableApi::class)
internal class QuickRetries : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        if (super.getRetryDelayMsFor(loadErrorInfo) == C.TIME_UNSET) return C.TIME_UNSET
        val causes = generateSequence<Throwable>(loadErrorInfo.exception) { it.cause }
        val status = causes.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
        return quickRetryDelayMs(loadErrorInfo.errorCount, status, timedOut(loadErrorInfo.exception)) ?: C.TIME_UNSET
    }
}

/**
 * How long the player waits to try a stream again after its [errorCount]th failure in a row, or null for not again: not
 * when the server says it isn't there ([httpStatus] 4xx), nor when it didn't answer in time, which took long enough
 * already; once, quickly, otherwise.
 */
internal fun quickRetryDelayMs(errorCount: Int, httpStatus: Int?, timedOut: Boolean): Long? = when {
    errorCount > 1 || timedOut || httpStatus in 400..499 -> null
    else -> QUICK_RETRY_MS
}

internal fun timedOut(e: Throwable): Boolean = generateSequence(e) { it.cause }.any { it is SocketTimeoutException }

private const val QUICK_RETRY_MS = 500L
