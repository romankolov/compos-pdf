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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.romankolov.composepdf.internal.CaptureSession
import io.github.romankolov.composepdf.internal.renderDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Drives PDF captures of the composition hosted by [PdfCaptureHost].
 *
 * ```kotlin
 * val generator = rememberPdfGenerator()
 * val scope = rememberCoroutineScope()
 *
 * PdfCaptureHost(generator) { InvoiceContent() }
 *
 * Button(onClick = { scope.launch { generator.export().bytes } }) { Text("Export") }
 * ```
 */
@Stable
public class PdfGeneratorState internal constructor(initialConfig: PdfConfig) {

    internal val session: CaptureSession = CaptureSession()

    /** Configuration used for the next capture. Change it to update page size, margins, ... */
    public var config: PdfConfig by mutableStateOf(initialConfig)

    /** `true` while a capture is running. */
    public var isCapturing: Boolean by mutableStateOf(false)
        private set

    /**
     * Captures the hosted composition and renders it into a PDF.
     *
     * Call this from a coroutine that is scoped to the composition (for example
     * `rememberCoroutineScope().launch { }`), because the capture needs Compose frames to advance.
     *
     * @param config geometry and metadata of the resulting document.
     * @param decorator optional drawing applied on every page (page numbers, headers, ...).
     */
    public suspend fun export(
        config: PdfConfig = this.config,
        decorator: PdfPageDecorator? = null,
    ): PdfResult = session.withExportLock {
        if (isCapturing) {
            return@withExportLock PdfResult.Failure(
                PdfCaptureException("A capture is already running")
            )
        }
        this.config = config
        isCapturing = true
        try {
            withTimeoutOrNull(EXPORT_TIMEOUT_MILLIS) {
                renderDocument(session = session, config = config, decorator = decorator)
            } ?: PdfResult.Failure(
                PdfCaptureException("Capture timed out after ${EXPORT_TIMEOUT_MILLIS}ms")
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            PdfResult.Failure(error)
        } finally {
            isCapturing = false
        }
    }

    private companion object {
        const val EXPORT_TIMEOUT_MILLIS = 120_000L
    }
}

/**
 * Creates a [PdfGeneratorState] that survives recomposition.
 *
 * @param config initial configuration; pass a new value to update the configuration later.
 */
@Composable
public fun rememberPdfGenerator(config: PdfConfig = PdfConfig()): PdfGeneratorState {
    val state = remember { PdfGeneratorState(config) }
    LaunchedEffect(config) { state.config = config }
    return state
}
