package com.myanmar.cherry.aicloudprobe

import java.net.URI
import java.util.Locale

object EndpointPolicy {
    fun normalize(raw: String): String {
        val value = raw.trim()
        val uri = try { URI(value) } catch (_: Exception) {
            throw IllegalArgumentException("Enter a valid HTTPS gateway address.")
        }
        require(uri.scheme?.lowercase(Locale.ROOT) == "https") {
            "Gateway address must use HTTPS."
        }
        require(!uri.host.isNullOrBlank() && uri.rawAuthority != null) {
            "Gateway address must include a host."
        }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "Credentials, query strings and fragments are not allowed in the gateway address."
        }
        require(uri.path.isNullOrEmpty() || uri.path == "/") {
            "Enter the gateway origin only, without an API path."
        }
        require(uri.port == -1 || uri.port in 1..65535) {
            "Gateway port is invalid."
        }
        return "https://${uri.rawAuthority}"
    }
}
