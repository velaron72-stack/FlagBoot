package dev.flagboot.ui

import androidx.compose.runtime.Composable
import dev.flagboot.core.Category
import dev.flagboot.core.FlagIssue
import dev.flagboot.core.FlagType
import dev.flagboot.core.L10n
import dev.flagboot.core.Support
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun tr(text: L10n): String = text.pick(LocalLang.current)

private fun l(en: String, ru: String) = L10n(en, ru)

enum class Msg {
    Applied, AppliedRestarted, NeedShizuku, ApplyFailed, FlagsRemoved, NoRoblox, LaunchFailed,
    BackupSaved, BackupRestored, BackupDeleted, Exported, ExportFailed, Imported, ImportFailed,
    ShortcutRequested, ShortcutUnsupported, UsageGranted, UsageFailed, UpToDate, UpdateFailed,
    UpdateNotConfigured, NoAsset
}

data class UiMessage(val msg: Msg, val detail: String? = null)

object S {
    val navHome = l("Home", "Главная")
    val navTweaks = l("Tweaks", "Твики")
    val navSettings = l("Settings", "Настройки")

    val heroTitle = l("FastFlags applied", "Применено FastFlags")
    val heroConfigured = l("configured", "настроено")
    val customProfile = l("Custom setup", "Своя конфигурация")
    val pendingChanges = l("Changes not applied", "Изменения не применены")
    val allApplied = l("Up to date", "Актуально")
    val lastApplied = l("Last applied", "Применено")
    val neverApplied = l("Not applied yet", "Ещё не применялось")
    val profilesTitle = l("Profiles", "Профили")
    val apply = l("Apply", "Применить")
    val applyRestart = l("Apply and restart Roblox", "Применить и перезапустить Roblox")
    val launchRoblox = l("Launch Roblox", "Запустить Roblox")
    val pinShortcut = l("Add launch shortcut", "Добавить ярлык запуска")
    val resetFlags = l("Remove applied flags", "Удалить применённые флаги")
    val moreActions = l("More actions", "Дополнительные действия")
    val applyHint = l(
        "After applying, start Roblox the usual way. The flags stay in place.",
        "После применения запускайте Roblox как обычно. Флаги остаются на месте."
    )
    val shizukuTitle = l("Shizuku", "Shizuku")
    val shizukuUnavailable = l("Shizuku is not running. Start it to apply flags.", "Shizuku не запущен. Запустите его, чтобы применять флаги.")
    val shizukuNoPermission = l("Allow FlagBoot to use Shizuku.", "Разрешите FlagBoot использовать Shizuku.")
    val shizukuConnecting = l("Connecting to Shizuku", "Подключение к Shizuku")
    val shizukuReadyAdb = l("Connected, ADB mode", "Подключено, режим ADB")
    val shizukuReadyRoot = l("Connected, root mode", "Подключено, режим root")
    val shizukuGrant = l("Grant access", "Выдать доступ")
    val shizukuOpen = l("Open Shizuku", "Открыть Shizuku")
    val shizukuGet = l("Get Shizuku", "Скачать Shizuku")
    val shizukuNeeded = l("Shizuku required", "Нужен Shizuku")
    val activityTitle = l("Activity", "Активность")
    val today = l("Today", "Сегодня")
    val history = l("History", "История")
    val total = l("Total", "Всего")
    val average = l("Daily average", "В среднем за день")
    val noActivity = l("No play time recorded yet.", "Время игры пока не записано.")
    val usageNeedBody = l(
        "Usage access is needed to measure play time.",
        "Для подсчёта времени игры нужен доступ к статистике использования."
    )
    val usageGrantShizuku = l("Grant with Shizuku", "Выдать через Shizuku")
    val usageOpenSettings = l("Open settings", "Открыть настройки")
    val robloxMissing = l("Roblox is not installed.", "Roblox не установлен.")
    val last7 = l("Last 7 days", "Последние 7 дней")

    val segTweaks = l("Tweaks", "Твики")
    val segEditor = l("Editor", "Редактор")
    val segBackups = l("Backups", "Бэкапы")
    val all = l("All", "Все")
    val enabledCount = l("enabled", "включено")
    val smoothTitle = l("Smooth display", "Плавный экран")
    val smoothRate = l("Screen refresh rate", "Частота обновления экрана")
    val smoothOff = l("System", "Система")
    val smoothHz90 = l("90 Hz", "90 Гц")
    val smoothHz120 = l("120 Hz", "120 Гц")
    val smoothHz144 = l("144 Hz", "144 Гц")
    val smoothNote = l(
        "Locks the display to this refresh rate through Shizuku, so scrolling and the interface stay smooth. Needs a screen that supports it. Reset by choosing System.",
        "Фиксирует частоту экрана через Shizuku, чтобы интерфейс и прокрутка были плавными. Нужен экран с такой частотой. Сброс: выберите «Система»."
    )
    val reliableOnly = l("Reliable only", "Только рабочие")
    val communityNote = l(
        "Tweaks marked Community may be ignored by the Roblox client. Allowlist and Observed tweaks are the reliable ones.",
        "Твики с пометкой Community клиент Roblox может игнорировать. Надёжные - Allowlist и Observed."
    )
    val search = l("Search flags", "Поиск флагов")
    val typeAll = l("Any type", "Любой тип")
    val typeBool = l("Boolean", "Логический")
    val typeInt = l("Integer", "Целое")
    val typeStr = l("String", "Строка")
    val onlyActive = l("Active", "Активные")
    val showing = l("Showing", "Показано")
    val of = l("of", "из")
    val addFlag = l("Add flag", "Добавить флаг")
    val flagName = l("Flag name", "Имя флага")
    val flagValue = l("Value", "Значение")
    val save = l("Save", "Сохранить")
    val cancel = l("Cancel", "Отмена")
    val close = l("Close", "Закрыть")
    val defaultValue = l("Default", "По умолчанию")
    val range = l("Range", "Диапазон")
    val unknown = l("unknown", "неизвестно")
    val type = l("Type", "Тип")
    val source = l("Source", "Источник")
    val sourceTweak = l("Tweak", "Твик")
    val sourceCustom = l("Custom value", "Своё значение")
    val sourceNone = l("Not set", "Не задан")
    val overridesTweak = l("Overrides the value from a tweak.", "Переопределяет значение из твика.")
    val removeOverride = l("Remove", "Убрать")
    val copyName = l("Copy name", "Копировать имя")
    val nothingFound = l("Nothing found", "Ничего не найдено")
    val supportTitle = l("Support", "Поддержка")

    val createBackup = l("Create backup", "Создать бэкап")
    val importFile = l("Import file", "Импорт файла")
    val exportFlags = l("Export ClientAppSettings.json", "Экспорт ClientAppSettings.json")
    val noBackups = l("No backups yet.", "Бэкапов пока нет.")
    val restore = l("Restore", "Восстановить")
    val delete = l("Delete", "Удалить")
    val export = l("Export", "Экспорт")
    val flagsWord = l("flags", "флагов")
    val backupsHint = l(
        "Import accepts a FlagBoot backup or a plain ClientAppSettings.json.",
        "Импорт принимает бэкап FlagBoot или обычный ClientAppSettings.json."
    )

    val appearance = l("Appearance", "Оформление")
    val theme = l("Theme", "Тема")
    val themeGraphite = l("Graphite", "Графит")
    val themePurple = l("Purple", "Фиолетовая")
    val themeDynamic = l("Dynamic", "Динамическая")
    val mode = l("Mode", "Режим")
    val modeSystem = l("System", "Системный")
    val modeLight = l("Light", "Светлый")
    val modeDark = l("Dark", "Тёмный")
    val language = l("Language", "Язык")
    val langSystem = l("System", "Системный")
    val langEn = l("English", "English")
    val langRu = l("Русский", "Русский")
    val roblox = l("Roblox", "Roblox")
    val targetClient = l("Client to restart", "Клиент для перезапуска")
    val targetAuto = l("Auto", "Авто")
    val targetGlobal = l("Roblox", "Roblox")
    val targetVng = l("Roblox VNG", "Roblox VNG")
    val updates = l("Updates", "Обновления")
    val autoUpdate = l("Check every 24 hours", "Проверка каждые 24 часа")
    val checkNow = l("Check now", "Проверить сейчас")
    val version = l("Version", "Версия")
    val lastCheck = l("Last check", "Последняя проверка")
    val never = l("never", "никогда")
    val checking = l("Checking", "Проверка")
    val upToDate = l("You have the latest version.", "У вас последняя версия.")
    val notConfigured = l("Update source is not configured in this build.", "Источник обновлений не настроен в этой сборке.")
    val about = l("About", "О приложении")
    val aboutBody = l(
        "Applies Roblox FastFlags on Android through Shizuku. Flags outside the official allowlist may be ignored by the client.",
        "Применяет FastFlags Roblox на Android через Shizuku. Флаги вне официального allowlist клиент может игнорировать."
    )

    val updateTitle = l("Update available", "Доступно обновление")
    val updateCurrent = l("Current", "Текущая")
    val updateNew = l("New", "Новая")
    val updateNotes = l("What's new", "Что нового")
    val updateNoNotes = l("No release notes.", "Список изменений отсутствует.")
    val download = l("Download and install", "Скачать и установить")
    val later = l("Later", "Позже")
    val downloading = l("Downloading", "Загрузка")
    val installing = l("Installing", "Установка")
    val updateFailedTitle = l("Update failed", "Не удалось обновить")
    val openNotifications = l("Allow notifications", "Разрешить уведомления")

    fun category(category: Category): L10n = when (category) {
        Category.Network -> l("Network", "Сеть")
        Category.Rendering -> l("Rendering", "Графика")
        Category.Performance -> l("Performance", "Производительность")
        Category.Physics -> l("Physics", "Физика")
        Category.Interface -> l("Interface", "Интерфейс")
        Category.Other -> l("Other", "Другое")
    }

    fun type(type: FlagType): L10n = when (type) {
        FlagType.Bool -> typeBool
        FlagType.Int -> typeInt
        FlagType.Str -> typeStr
    }

    fun support(support: Support): L10n = when (support) {
        Support.Allowlist -> l("Allowlist", "Allowlist")
        Support.Observed -> l("Observed", "Проверено")
        Support.Community -> l("Community", "Сообщество")
    }

    fun supportInfo(support: Support): L10n = when (support) {
        Support.Allowlist -> l(
            "On the official Roblox allowlist for local FastFlags.",
            "В официальном allowlist Roblox для локальных FastFlags."
        )
        Support.Observed -> l(
            "Reported working on Android clients, not on the official allowlist.",
            "По отчётам работает на Android-клиентах, но не входит в официальный allowlist."
        )
        Support.Community -> l(
            "Widely used community flag. The client may ignore it.",
            "Распространённый флаг сообщества. Клиент может его игнорировать."
        )
    }

    fun issue(issue: FlagIssue): L10n = when (issue) {
        FlagIssue.EmptyName -> l("Enter a flag name.", "Введите имя флага.")
        FlagIssue.InvalidName -> l("Use letters, digits and underscore only.", "Только буквы, цифры и подчёркивание.")
        FlagIssue.UnknownPrefix -> l(
            "Name must start with FFlag, DFFlag, FInt, DFInt, FString, DFString or FLog.",
            "Имя должно начинаться с FFlag, DFFlag, FInt, DFInt, FString, DFString или FLog."
        )
        FlagIssue.EmptyValue -> l("Enter a value.", "Введите значение.")
        FlagIssue.NotBoolean -> l("Value must be true or false.", "Значение: true или false.")
        FlagIssue.NotInteger -> l("Value must be an integer.", "Значение должно быть целым числом.")
        FlagIssue.OutOfRange -> l("Value is out of the allowed range.", "Значение вне допустимого диапазона.")
    }

    fun message(message: UiMessage, lang: String): String {
        val detail = message.detail?.let { ": $it" }.orEmpty()
        val text = when (message.msg) {
            Msg.Applied -> l("Applied. Launch Roblox the usual way.", "Применено. Запускайте Roblox как обычно.")
            Msg.AppliedRestarted -> l("Applied. Roblox restarted.", "Применено. Roblox перезапущен.")
            Msg.NeedShizuku -> l("Shizuku is not ready.", "Shizuku не готов.")
            Msg.ApplyFailed -> l("Could not apply flags", "Не удалось применить флаги")
            Msg.FlagsRemoved -> l("Applied flags removed.", "Применённые флаги удалены.")
            Msg.NoRoblox -> l("Roblox is not installed.", "Roblox не установлен.")
            Msg.LaunchFailed -> l("Could not launch Roblox.", "Не удалось запустить Roblox.")
            Msg.BackupSaved -> l("Backup created.", "Бэкап создан.")
            Msg.BackupRestored -> l("Backup restored.", "Бэкап восстановлен.")
            Msg.BackupDeleted -> l("Backup deleted.", "Бэкап удалён.")
            Msg.Exported -> l("File saved.", "Файл сохранён.")
            Msg.ExportFailed -> l("Could not save the file", "Не удалось сохранить файл")
            Msg.Imported -> l("Configuration imported.", "Конфигурация импортирована.")
            Msg.ImportFailed -> l("Could not import the file", "Не удалось импортировать файл")
            Msg.ShortcutRequested -> l("Confirm the shortcut in the dialog.", "Подтвердите ярлык в диалоге.")
            Msg.ShortcutUnsupported -> l("The launcher does not support pinned shortcuts.", "Лаунчер не поддерживает закреплённые ярлыки.")
            Msg.UsageGranted -> l("Usage access granted.", "Доступ к статистике выдан.")
            Msg.UsageFailed -> l("Could not grant usage access.", "Не удалось выдать доступ к статистике.")
            Msg.UpToDate -> upToDate
            Msg.UpdateFailed -> l("Update check failed", "Не удалось проверить обновления")
            Msg.UpdateNotConfigured -> notConfigured
            Msg.NoAsset -> l("The release has no APK.", "В релизе нет APK.")
        }
        return text.pick(lang) + detail
    }
}

fun locale(lang: String): Locale = Locale.forLanguageTag(lang)

fun formatDuration(millis: Long, lang: String): String {
    val minutes = millis / 60_000
    val hours = minutes / 60
    val rest = minutes % 60
    val h = if (lang == "ru") "ч" else "h"
    val m = if (lang == "ru") "мин" else "min"
    return when {
        millis <= 0 -> "0 $m"
        minutes < 1 -> "<1 $m"
        hours == 0L -> "$rest $m"
        rest == 0L -> "$hours $h"
        else -> "$hours $h $rest $m"
    }
}

fun formatDay(epochDay: Long, lang: String): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale(lang)).format(LocalDate.ofEpochDay(epochDay))

fun formatWeekday(epochDay: Long, lang: String): String =
    DateTimeFormatter.ofPattern("EEE", locale(lang)).format(LocalDate.ofEpochDay(epochDay))

fun formatDateTime(millis: Long, lang: String): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale(lang))
        .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
