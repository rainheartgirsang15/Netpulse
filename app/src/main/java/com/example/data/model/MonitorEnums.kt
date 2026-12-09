package com.example.data.model

enum class CheckMethod(val label: String, val shortTag: String) {
    HTTP_GET("HTTP / HTTPS", "HTTP"),
    TCP_PORT("TCP Port", "TCP"),
    ICMP_PING("Ping / Host", "PING")
}

enum class ServerStatus(val label: String) {
    ONLINE("Online"),
    DOWN("Down"),
    PENDING("Menunggu"),
    PAUSED("Dijeda")
}

enum class IncidentEventType(val label: String) {
    DOWN("Server Down"),
    RECOVERED("Pulih Kembali")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    DARK("Mode Gelap"),
    LIGHT("Mode Terang")
}
