package com.myanmar.cherry.aicloudprobe

/** Auto is the new v2 contract; the remaining profiles are unchanged v1 diagnostics. */
enum class QualityProfile(val label: String, val effort: String?, val maxTokens: Int?) {
    SHORT("Short • 512", "simple", 512),
    STANDARD("Standard • 2,048", "standard", 2048),
    ANALYSIS("Analysis • 4,096", "complex", 4096),
    DEEP("Deep • 8,192 (Cloudflare)", "deep", 8192),
    AUTO("Auto • server-managed (v2)", null, null);

    val requestVersion: Int get() = if (this == AUTO) 2 else 1
}
