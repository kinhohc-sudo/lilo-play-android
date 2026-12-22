package com.gbdstudio.liloplay

import android.content.Context

data class InstalledStreamingApp(val name: String, val packageName: String)

private val streamingApps = listOf(
    "Netflix" to listOf("com.netflix.mediaclient", "com.netflix.ninja"),
    "YouTube" to listOf("com.google.android.youtube", "com.google.android.youtube.tv"),
    "Prime Video" to listOf("com.amazon.avod.thirdpartyclient", "com.amazon.amazonvideo.livingroom"),
    "Disney+" to listOf("com.disney.disneyplus", "com.disney.disneyplus.tv"),
    "Globoplay" to listOf("com.globo.globotv", "com.globo.globoplay"),
    "Max" to listOf("com.wbd.stream", "com.hbo.hbonow"),
    "Paramount+" to listOf("com.cbs.ca", "com.cbs.ott"),
    "Crunchyroll" to listOf("com.crunchyroll.crunchyroid"),
    "VLC" to listOf("org.videolan.vlc")
)

private val browserPackages = setOf(
    "com.android.chrome",
    "org.mozilla.firefox",
    "com.microsoft.emmx",
    "com.brave.browser",
    "com.sec.android.app.sbrowser"
)

fun isSupportedPlaybackPackage(packageName: String): Boolean =
    streamingApps.any { (_, packages) -> packageName in packages } ||
        packageName in browserPackages

fun findInstalledStreamingApps(context: Context): List<InstalledStreamingApp> =
    streamingApps.mapNotNull { (name, packages) ->
        packages.firstOrNull { packageName ->
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        }?.let { packageName -> InstalledStreamingApp(name, packageName) }
    }
