package dev.flagboot.core

data class Config(
    val tweaks: Set<String> = emptySet(),
    val params: Map<String, Long> = emptyMap(),
    val custom: Map<String, String> = emptyMap(),
    val profile: String? = null
) {
    fun toggled(id: String, on: Boolean): Config {
        val tweak = Catalog.tweak(id) ?: return this
        val next = LinkedHashSet(tweaks)
        if (on) {
            if (tweak.group != null) {
                next.removeAll { other -> Catalog.tweak(other)?.group == tweak.group }
            }
            next.add(id)
        } else {
            next.remove(id)
        }
        return copy(tweaks = next, profile = null)
    }

    fun withParam(id: String, value: Long): Config {
        val param = Catalog.tweak(id)?.param ?: return this
        return copy(params = params + (id to coerce(param, value)), profile = null)
    }

    fun paramOf(tweak: Tweak): Long {
        val param = tweak.param ?: return 0L
        return coerce(param, params[tweak.id] ?: param.default)
    }

    fun withCustom(name: String, value: String): Config =
        copy(custom = custom + (name to FlagRules.normalize(name, value)), profile = null)

    fun withoutCustom(name: String): Config = copy(custom = custom - name, profile = null)

    fun withProfile(profile: Profile): Config =
        copy(tweaks = profile.tweaks, params = profile.params, profile = profile.id)

    private fun coerce(param: TweakParam, value: Long): Long {
        if (param.options.isNotEmpty()) {
            return param.options.minByOrNull { Math.abs(it - value) } ?: param.default
        }
        return value.coerceIn(param.min, param.max)
    }
}

object Resolver {
    fun resolve(config: Config): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (tweak in Catalog.tweaks) {
            if (tweak.id !in config.tweaks) continue
            result.putAll(tweak.flags)
            tweak.param?.let { result[it.flag] = config.paramOf(tweak).toString() }
        }
        for ((name, value) in config.custom) result[name] = value
        return result
    }

    fun customFlagCount(config: Config): Int = config.custom.size
}

object ConfigCodec {
    fun toMap(config: Config): Map<String, Any?> = linkedMapOf(
        "tweaks" to config.tweaks.toList(),
        "params" to config.params,
        "custom" to config.custom,
        "profile" to config.profile
    )

    fun fromMap(root: Map<*, *>): Config {
        val tweaks = LinkedHashSet<String>()
        (root["tweaks"] as? List<*>)?.forEach { id ->
            if (id is String && Catalog.tweak(id) != null) tweaks.add(id)
        }
        val params = LinkedHashMap<String, Long>()
        (root["params"] as? Map<*, *>)?.forEach { (key, value) ->
            val id = key as? String ?: return@forEach
            val number = (value as? Number)?.toLong() ?: return@forEach
            if (Catalog.tweak(id)?.param != null) params[id] = number
        }
        val custom = LinkedHashMap<String, String>()
        (root["custom"] as? Map<*, *>)?.forEach { (key, value) ->
            val name = key as? String ?: return@forEach
            val raw = when (value) {
                is String -> value
                is Boolean -> value.toString()
                is Number -> value.toLong().toString()
                else -> return@forEach
            }
            if (FlagRules.validate(name, raw) == null) custom[name] = FlagRules.normalize(name, raw)
        }
        val profile = (root["profile"] as? String)?.takeIf { Catalog.profile(it) != null }
        return Config(tweaks, params, custom, profile)
    }

    fun encode(config: Config): String = Json.write(toMap(config))

    fun decode(text: String): Config {
        val root = try {
            Json.parse(text)
        } catch (e: JsonException) {
            throw IllegalArgumentException(e.message, e)
        }
        require(root is Map<*, *>) { "Root must be an object" }
        return fromMap(root)
    }
}

object BackupCodec {
    private const val MARK = "flagboot"

    fun encode(config: Config, createdAt: Long): String = Json.write(
        linkedMapOf(
            "app" to MARK,
            "version" to 1,
            "created" to createdAt,
            "config" to ConfigCodec.toMap(config)
        ),
        pretty = true
    )

    fun decode(text: String): Config {
        val root = try {
            Json.parse(text)
        } catch (e: JsonException) {
            throw IllegalArgumentException(e.message, e)
        }
        require(root is Map<*, *>) { "Root must be an object" }
        val inner = root["config"]
        if (root["app"] == MARK && inner is Map<*, *>) return ConfigCodec.fromMap(inner)
        val flat = FlagJson.parse(text)
        val custom = LinkedHashMap<String, String>()
        for ((name, value) in flat) {
            if (FlagRules.validate(name, value) == null) custom[name] = FlagRules.normalize(name, value)
        }
        require(custom.isNotEmpty()) { "No valid flags" }
        return Config(custom = custom)
    }

    fun createdAt(text: String): Long? = try {
        ((Json.parse(text) as? Map<*, *>)?.get("created") as? Number)?.toLong()
    } catch (e: JsonException) {
        null
    }
}
