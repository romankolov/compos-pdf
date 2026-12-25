/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf

/** Result of a capture. */
public sealed interface PdfResult {

    /** `true` for [Success]. */
    public val isSuccess: Boolean

    /** `true` for [Failure]. */
    public val isFailure: Boolean get() = !isSuccess

    /** The produced document. */
    public class Success(
        public val bytes: ByteArray,
        public val pageCount: Int,
        public val pageSizePt: PdfPageSize,
    ) : PdfResult {
        override val isSuccess: Boolean get() = true

        override fun toString(): String =
            "PdfResult.Success(pageCount=$pageCount, pageSize=$pageSizePt, bytes=${bytes.size})"
    }

    /** The capture failed; [error] carries the cause. */
    public class Failure(public val error: Throwable) : PdfResult {
        override val isSuccess: Boolean get() = false

        override fun toString(): String = "PdfResult.Failure($error)"
    }
}

/** Thrown when a capture cannot be completed, e.g. because the host was never laid out. */
public class PdfCaptureException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

/** Throws the contained error when this result is a [PdfResult.Failure]. */
public fun PdfResult.getOrThrow(): PdfResult.Success = when (this) {
    is PdfResult.Success -> this
    is PdfResult.Failure -> throw error
}
