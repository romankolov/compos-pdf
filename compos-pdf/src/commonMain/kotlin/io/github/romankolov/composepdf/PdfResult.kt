/*
 * Copyright 2026 Roman Kolov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
