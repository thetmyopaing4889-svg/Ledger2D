package com.myanmar.cherry.aicloudprobe

/** Explicit development-only quality selection. The gateway validates all caps. */
enum class QualityProfile(val label: String, val effort: String, val maxTokens: Int) {
    SHORT("Short • 512", "simple", 512),
    STANDARD("Standard • 2,048", "standard", 2048),
    ANALYSIS("Analysis • 4,096", "complex", 4096),
    DEEP("Deep • 8,192 (Cloudflare)", "deep", 8192)
}
