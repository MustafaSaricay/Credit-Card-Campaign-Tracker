package com.mustafasaricay.campaigntrack.data.ai

/** The AI backends that can structure a scraped campaign. Kept as plain strings so they
 *  serialize directly into DataStore without a custom converter. */
object AiProvider {
    const val CLAUDE = "claude"
    const val GEMINI = "gemini"
}
