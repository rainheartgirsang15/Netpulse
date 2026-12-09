package com.example.network

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.verify.domain.DomainVerificationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.Inet4Address

data class ActiveNetworkSnapshot(
    val isConnected: Boolean = false,
    val transportLabel: String = "Tidak terhubung",
    val interfaceName: String? = null,
    val localIp: String? = null,
    val gatewayIp: String? = null,
    val dnsServers: List<String> = emptyList(),
    val isValidated: Boolean = false
)

data class DiscoveredAppEndpoint(
    val packageName: String,
    val appName: String,
    val icon: ImageBitmap?,
    val registeredDomains: List<String>
)

data class DeviceDiscoverySnapshot(
    val network: ActiveNetworkSnapshot = ActiveNetworkSnapshot(),
    val internetApps: List<DiscoveredAppEndpoint> = emptyList()
)

class DeviceNetworkDiscovery(private val context: Context) {

    suspend fun scanDeviceNetworkAndApps(): DeviceDiscoverySnapshot = withContext(Dispatchers.IO) {
        val network = readActiveNetwork()
        val apps = discoverInternetApps()
        DeviceDiscoverySnapshot(
            network = network,
            internetApps = apps
        )
    }

    private fun readActiveNetwork(): ActiveNetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return ActiveNetworkSnapshot()

        val activeNetwork = cm.activeNetwork ?: return ActiveNetworkSnapshot()
        val caps = cm.getNetworkCapabilities(activeNetwork)
        val links = cm.getLinkProperties(activeNetwork)

        val transport = when {
            caps == null -> "Jaringan Aktif"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Seluler (4G/5G)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Jaringan Lainnya"
        }

        val localIp = links?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
            ?: links?.linkAddresses
                ?.map { it.address }
                ?.firstOrNull { !it.isLoopbackAddress }
                ?.hostAddress

        val gatewayIp = links?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway
            ?.hostAddress
            ?: links?.routes
                ?.firstOrNull { it.gateway != null && !it.gateway!!.isAnyLocalAddress }
                ?.gateway
                ?.hostAddress

        val dnsServers = links?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            ?: emptyList()

        return ActiveNetworkSnapshot(
            isConnected = true,
            transportLabel = transport,
            interfaceName = links?.interfaceName,
            localIp = localIp,
            gatewayIp = gatewayIp,
            dnsServers = dnsServers,
            isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        )
    }

    private fun discoverInternetApps(): List<DiscoveredAppEndpoint> {
        val pm = context.packageManager

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val launcherResolves = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val domainVerificationManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(DomainVerificationManager::class.java)
        } else {
            null
        }

        val seenPackages = hashSetOf<String>()
        val result = mutableListOf<DiscoveredAppEndpoint>()

        for (resolve in launcherResolves) {
            val activityInfo = resolve.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val hasInternetPermission = try {
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(
                        pkg,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
                }
                pkgInfo.requestedPermissions?.contains(Manifest.permission.INTERNET) == true
            } catch (_: Exception) {
                false
            }

            if (!hasInternetPermission) continue

            val domains = linkedSetOf<String>()

            // Source 1 (Android 12+): DomainVerificationManager App Link domains
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && domainVerificationManager != null) {
                try {
                    val userState = domainVerificationManager.getDomainVerificationUserState(pkg)
                    userState?.hostToStateMap?.keys?.forEach { rawHost ->
                        cleanDomain(rawHost)?.let { domains.add(it) }
                    }
                } catch (_: Exception) {
                    // Ignore packages not supporting domain verification query
                }
            }

            // Source 2 (All Android versions): Parse APK AndroidManifest.xml <data android:host> & networkSecurityConfig
            extractDomainsFromApkManifest(pkg, domains)

            val appName = try {
                resolve.loadLabel(pm).toString().ifBlank { pkg }
            } catch (_: Exception) {
                pkg
            }

            val icon = try {
                resolve.loadIcon(pm).toBitmap(width = 96, height = 96).asImageBitmap()
            } catch (_: Exception) {
                null
            }

            result.add(
                DiscoveredAppEndpoint(
                    packageName = pkg,
                    appName = appName,
                    icon = icon,
                    registeredDomains = domains.sorted().take(8)
                )
            )
        }

        return result.sortedWith(
            compareByDescending<DiscoveredAppEndpoint> { it.registeredDomains.isNotEmpty() }
                .thenBy { it.appName.lowercase() }
        )
    }

    private fun extractDomainsFromApkManifest(packageName: String, outDomains: MutableSet<String>) {
        val pkgContext = try {
            context.createPackageContext(packageName, 0)
        } catch (_: Exception) {
            return
        }

        var networkSecurityConfigResId = 0

        try {
            pkgContext.assets.openXmlResourceParser("AndroidManifest.xml").use { parser ->
                var inIntentFilter = false
                var filterHasWebScheme = false
                val filterHosts = mutableListOf<String>()

                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT) {
                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name) {
                                "application" -> {
                                    networkSecurityConfigResId = parser.getAttributeResourceValue(
                                        ANDROID_NS,
                                        "networkSecurityConfig",
                                        0
                                    )
                                }
                                "intent-filter" -> {
                                    inIntentFilter = true
                                    filterHasWebScheme = false
                                    filterHosts.clear()
                                }
                                "data" -> if (inIntentFilter) {
                                    val scheme = readXmlStringAttr(pkgContext, parser, "scheme")
                                    if (scheme.equals("http", ignoreCase = true) ||
                                        scheme.equals("https", ignoreCase = true)
                                    ) {
                                        filterHasWebScheme = true
                                    }
                                    val host = readXmlStringAttr(pkgContext, parser, "host")
                                    if (!host.isNullOrBlank()) {
                                        filterHosts.add(host)
                                    }
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            if (parser.name == "intent-filter") {
                                if (filterHasWebScheme) {
                                    filterHosts.forEach { rawHost ->
                                        cleanDomain(rawHost)?.let { outDomains.add(it) }
                                    }
                                }
                                inIntentFilter = false
                                filterHasWebScheme = false
                                filterHosts.clear()
                            }
                        }
                    }
                    eventType = parser.next()
                }
            }
        } catch (_: Exception) {
            // Ignore unreadable manifest
        }

        if (networkSecurityConfigResId != 0) {
            extractDomainsFromNetworkSecurityConfig(pkgContext, networkSecurityConfigResId, outDomains)
        }
    }

    private fun extractDomainsFromNetworkSecurityConfig(
        pkgContext: Context,
        resId: Int,
        outDomains: MutableSet<String>
    ) {
        try {
            pkgContext.resources.getXml(resId).use { parser ->
                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT) {
                    if (eventType == XmlPullParser.START_TAG && parser.name == "domain") {
                        val text = parser.nextText().trim()
                        cleanDomain(text)?.let { outDomains.add(it) }
                    }
                    eventType = parser.next()
                }
            }
        } catch (_: Exception) {
            // Ignore unreadable xml
        }
    }

    private fun readXmlStringAttr(
        pkgContext: Context,
        parser: XmlPullParser,
        attrName: String
    ): String? {
        val raw = (parser as? android.util.AttributeSet)?.let { attrs ->
            val resId = attrs.getAttributeResourceValue(ANDROID_NS, attrName, 0)
            if (resId != 0) {
                try {
                    pkgContext.resources.getString(resId)
                } catch (_: Exception) {
                    null
                }
            } else {
                attrs.getAttributeValue(ANDROID_NS, attrName)
            }
        }
        return raw?.trim()
    }

    private fun cleanDomain(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().removePrefix("*.").lowercase()
        if (cleaned.isEmpty() || cleaned.contains("*") || cleaned.contains(" ")) return null
        if (cleaned == "localhost" || cleaned == "127.0.0.1") return null
        if (!cleaned.contains(".")) return null
        return cleaned
    }

    companion object {
        private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

        fun extractFirstUrl(sharedText: String?): String? {
            if (sharedText.isNullOrBlank()) return null
            val match = URL_REGEX.find(sharedText)
            return match?.value?.trimEnd('.', ',', ')', ']') ?: sharedText.trim().takeIf {
                it.contains(".") && !it.contains(" ")
            }
        }
    }
}
