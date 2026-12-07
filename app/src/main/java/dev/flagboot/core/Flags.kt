package dev.flagboot.core

enum class FlagType { Bool, Int, Str }

enum class Support { Allowlist, Observed, Community }

enum class Category { Network, Rendering, Performance, Physics, Interface, Other }

data class L10n(val en: String, val ru: String) {
    fun pick(lang: String): String = if (lang == "ru") ru else en
}

data class FlagDef(
    val name: String,
    val type: FlagType,
    val default: String?,
    val category: Category,
    val support: Support,
    val info: L10n,
    val min: Long? = null,
    val max: Long? = null
)

enum class FlagIssue { EmptyName, InvalidName, UnknownPrefix, EmptyValue, NotBoolean, NotInteger, OutOfRange }

object FlagRules {
    private val namePattern = Regex("^[A-Za-z][A-Za-z0-9_]{2,127}$")

    fun typeOf(name: String): FlagType? = when {
        name.startsWith("FFlag") || name.startsWith("DFFlag") || name.startsWith("SFFlag") -> FlagType.Bool
        name.startsWith("FInt") || name.startsWith("DFInt") || name.startsWith("SFInt") -> FlagType.Int
        name.startsWith("FLog") || name.startsWith("DFLog") || name.startsWith("SFLog") -> FlagType.Int
        name.startsWith("FString") || name.startsWith("DFString") || name.startsWith("SFString") -> FlagType.Str
        else -> null
    }

    fun validate(name: String, raw: String, min: Long? = null, max: Long? = null): FlagIssue? {
        if (name.isBlank()) return FlagIssue.EmptyName
        if (!namePattern.matches(name)) return FlagIssue.InvalidName
        val type = typeOf(name) ?: return FlagIssue.UnknownPrefix
        val value = raw.trim()
        return when (type) {
            FlagType.Bool -> if (value.equals("true", true) || value.equals("false", true)) null else FlagIssue.NotBoolean
            FlagType.Int -> {
                val number = value.toLongOrNull() ?: return if (value.isEmpty()) FlagIssue.EmptyValue else FlagIssue.NotInteger
                if ((min != null && number < min) || (max != null && number > max)) FlagIssue.OutOfRange else null
            }
            FlagType.Str -> if (value.isEmpty()) FlagIssue.EmptyValue else null
        }
    }

    fun typed(name: String, raw: String): Any {
        val value = raw.trim()
        return when (typeOf(name)) {
            FlagType.Bool -> value.equals("true", true)
            FlagType.Int -> value.toLongOrNull() ?: 0L
            else -> raw
        }
    }

    fun normalize(name: String, raw: String): String = when (typeOf(name)) {
        FlagType.Bool -> raw.trim().lowercase()
        FlagType.Int -> raw.trim().toLongOrNull()?.toString() ?: raw.trim()
        else -> raw
    }
}

object FlagJson {
    fun encode(flags: Map<String, String>, pretty: Boolean = true): String {
        val typed = LinkedHashMap<String, Any>()
        for ((name, raw) in flags) typed[name] = FlagRules.typed(name, raw)
        return Json.write(typed, pretty)
    }

    fun parse(text: String): Map<String, String> {
        val root = try {
            Json.parse(text)
        } catch (e: JsonException) {
            throw IllegalArgumentException(e.message, e)
        }
        require(root is Map<*, *>) { "Root must be an object" }
        val result = LinkedHashMap<String, String>()
        for ((key, value) in root) {
            val name = key as? String ?: continue
            when (value) {
                is Boolean -> result[name] = value.toString()
                is Long -> result[name] = value.toString()
                is Double -> if (value % 1.0 == 0.0) result[name] = value.toLong().toString()
                is String -> result[name] = value
                else -> Unit
            }
        }
        return result
    }

    fun sameFlags(a: String, b: String): Boolean = try {
        val left = parse(a).mapValues { (name, value) -> FlagRules.normalize(name, value) }
        val right = parse(b).mapValues { (name, value) -> FlagRules.normalize(name, value) }
        left == right
    } catch (e: IllegalArgumentException) {
        false
    }
}
