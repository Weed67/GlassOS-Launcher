package com.glassos.launcher

import android.content.Context
import android.content.pm.ApplicationInfo

// Категория приложения: что сообщает Android, плюс подсказки по имени пакета
fun categoryOf(context: Context, pkg: String): String {
    val p = pkg.lowercase()
    fun has(vararg words: String) = words.any { it in p }
    val system = try {
        context.packageManager.getApplicationInfo(pkg, 0).category
    } catch (_: Exception) {
        -1
    }
    return when {
        has("bank", "sber", "tinkoff", "alfa", "vtb", "pay", "wallet", "kviku") -> "Финансы"
        has("drive2") -> "Транспорт"
        has("chrome", "browser") -> "Утилиты"
        has("ozon", "wildberries", "avito", "aliexpress", "market", "shop") -> "Покупки"
        has("telegram", "whatsapp", "vkontakte", "messag", "oneme", "dialer", "contacts", "mail") -> "Общение"
        system == ApplicationInfo.CATEGORY_SOCIAL -> "Общение"
        system == ApplicationInfo.CATEGORY_GAME -> "Игры"
        system == ApplicationInfo.CATEGORY_AUDIO ||
            system == ApplicationInfo.CATEGORY_VIDEO ||
            has("youtube", "music", "video", "player") -> "Медиа"
        system == ApplicationInfo.CATEGORY_IMAGE ||
            has("camera", "gallery", "photo") -> "Фото"
        system == ApplicationInfo.CATEGORY_MAPS ||
            has("maps", "taxi", "auto", "drive2", "navi") -> "Транспорт"
        system == ApplicationInfo.CATEGORY_PRODUCTIVITY ||
            has("docs", "files", "office", "calendar", "note", "chatgpt", "claude") -> "Работа"
        has("android", "google", "oplus", "oneplus", "coloros", "heytap") -> "Система"
        else -> "Другое"
    }
}
