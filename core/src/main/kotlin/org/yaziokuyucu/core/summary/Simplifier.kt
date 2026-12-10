package org.yaziokuyucu.core.summary

/**
 * Abstraction for turning raw OCR text into a structured document summary.
 *
 * In v1, only the deterministic rule-based implementation (`TemplateSimplifier`) is used.
 * Future releases may provide on-device LLM implementations (e.g., Gemini Nano / Gemma)
 * behind this interface.
 */
interface Simplifier<TInput, TOutput> {
    fun simplify(input: TInput): TOutput
}
