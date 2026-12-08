package dev.flagboot.core

import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonTest {
    @Test
    fun roundTrip() {
        val source = linkedMapOf<String, Any?>(
            "a" to 1L,
            "b" to true,
            "c" to "x\"y\n\u0001",
            "d" to listOf(1L, "two", null),
            "e" to linkedMapOf<String, Any?>("n" to -5L)
        )
        val parsed = Json.parse(Json.write(source, pretty = true))
        assertEquals(source, parsed)
    }

    @Test
    fun numbers() {
        assertEquals(12L, Json.parse("12"))
        assertEquals(1.5, Json.parse("1.5"))
        assertEquals(1000.0, Json.parse("1e3"))
        assertEquals(-3L, Json.parse("-3"))
    }

    @Test
    fun unicodeEscape() {
        assertEquals("Aб", Json.parse("\"\\u0041\\u0431\""))
    }

    @Test(expected = JsonException::class)
    fun trailingData() {
        Json.parse("{} x")
    }

    @Test(expected = JsonException::class)
    fun unterminated() {
        Json.parse("{\"a\":")
    }
}

class FlagRulesTest {
    @Test
    fun types() {
        assertEquals(FlagType.Bool, FlagRules.typeOf("FFlagDebugDisplayFPS"))
        assertEquals(FlagType.Bool, FlagRules.typeOf("DFFlagDisableDPIScale"))
        assertEquals(FlagType.Int, FlagRules.typeOf("DFIntTaskSchedulerTargetFps"))
        assertEquals(FlagType.Str, FlagRules.typeOf("FStringRenderShadowResolutionQualityByRam"))
        assertNull(FlagRules.typeOf("SomethingElse"))
    }

    @Test
    fun validation() {
        assertNull(FlagRules.validate("FFlagDebugDisplayFPS", "true"))
        assertEquals(FlagIssue.NotBoolean, FlagRules.validate("FFlagDebugDisplayFPS", "1"))
        assertEquals(FlagIssue.NotInteger, FlagRules.validate("DFIntTaskSchedulerTargetFps", "abc"))
        assertEquals(FlagIssue.OutOfRange, FlagRules.validate("DFIntTaskSchedulerTargetFps", "5000", 1, 1000))
        assertEquals(FlagIssue.InvalidName, FlagRules.validate("bad name", "1"))
        assertEquals(FlagIssue.UnknownPrefix, FlagRules.validate("Whatever", "1"))
        assertEquals(FlagIssue.EmptyName, FlagRules.validate("", "1"))
        assertEquals(FlagIssue.EmptyValue, FlagRules.validate("FStringTest", " "))
    }

    @Test
    fun encodeTyped() {
        val text = FlagJson.encode(
            linkedMapOf("FFlagDebugDisplayFPS" to "TRUE", "DFIntTaskSchedulerTargetFps" to "144", "FStringX" to "v"),
            pretty = false
        )
        assertEquals("{\"FFlagDebugDisplayFPS\":true,\"DFIntTaskSchedulerTargetFps\":144,\"FStringX\":\"v\"}", text)
    }

    @Test
    fun parseFlat() {
        val parsed = FlagJson.parse("{\"A\":true,\"B\":5,\"C\":\"s\",\"D\":{\"x\":1},\"E\":2.0}")
        assertEquals(mapOf("A" to "true", "B" to "5", "C" to "s", "E" to "2"), parsed)
    }

    @Test
    fun sameFlagsIgnoresTypesOfLiterals() {
        assertTrue(FlagJson.sameFlags("{\"FFlagA\":true}", "{\"FFlagA\":\"true\"}"))
        assertFalse(FlagJson.sameFlags("{\"DFIntA\":1}", "{\"DFIntA\":2}"))
        assertFalse(FlagJson.sameFlags("not json", "{}"))
    }
}

class CatalogTest {
    @Test
    fun catalogFlagsAreValid() {
        for (def in Catalog.flags) {
            assertNotNull(def.name, FlagRules.typeOf(def.name))
            assertEquals(def.name, def.type, FlagRules.typeOf(def.name))
            assertNull(def.name, FlagRules.validate(def.name, def.default ?: defaultFor(def.type), def.min, def.max))
        }
        assertEquals(Catalog.flags.size, Catalog.flags.map { it.name }.toSet().size)
    }

    private fun defaultFor(type: FlagType) = when (type) {
        FlagType.Bool -> "true"
        FlagType.Int -> "1"
        FlagType.Str -> "x"
    }

    @Test
    fun tweakFlagsAreValid() {
        for (tweak in Catalog.tweaks) {
            for ((name, value) in tweak.flags) {
                assertNull("${tweak.id}:$name", FlagRules.validate(name, value))
            }
            tweak.param?.let { param ->
                assertNotNull(FlagRules.typeOf(param.flag))
                assertTrue(param.default in param.min..param.max)
                if (param.options.isNotEmpty()) assertTrue(param.default in param.options)
            }
        }
        assertEquals(Catalog.tweaks.size, Catalog.tweaks.map { it.id }.toSet().size)
    }

    @Test
    fun profilesReferenceKnownTweaks() {
        assertEquals(3, Catalog.profiles.size)
        for (profile in Catalog.profiles) {
            for (id in profile.tweaks) assertNotNull("${profile.id}:$id", Catalog.tweak(id))
            for ((id, value) in profile.params) {
                val param = Catalog.tweak(id)?.param
                assertNotNull("${profile.id}:$id", param)
                if (param!!.options.isNotEmpty()) assertTrue(value in param.options) else assertTrue(value in param.min..param.max)
            }
            val groups = profile.tweaks.mapNotNull { Catalog.tweak(it)?.group }
            assertEquals(profile.id, groups.size, groups.toSet().size)
        }
    }

    @Test
    fun lagBoostKeepsQualityMenuFree() {
        val boost = Catalog.tweak("lag_boost")!!
        assertFalse(boost.flags.containsKey("DFIntDebugFRMQualityLevelOverride"))
        assertEquals("0", boost.flags["FIntRenderShadowIntensity"])
        assertEquals("true", boost.flags["FFlagDisablePostFx"])
    }

    @Test
    fun potatoTexturesReplaceTextureQuality() {
        val config = Config().toggled("texture", true).toggled("potato_tex", true)
        assertTrue("potato_tex" in config.tweaks)
        assertFalse("texture" in config.tweaks)
        val resolved = Resolver.resolve(config)
        assertEquals("0", resolved["DFIntTextureQualityOverride"])
        assertEquals("3", resolved["DFIntDebugTextureManagerSkipMips"])
    }

    @Test
    fun everyCategoryHasFlagsAndTweaks() {
        for (category in Category.values()) {
            assertTrue(category.name, Catalog.flags.any { it.category == category } || Catalog.tweaks.any { it.category == category })
        }
    }
}

class ConfigTest {
    @Test
    fun exclusiveGroups() {
        var config = Config().toggled("lod_perf", true)
        config = config.toggled("lod_far", true)
        assertEquals(setOf("lod_far"), config.tweaks)
        config = config.toggled("vulkan", true).toggled("opengl", true)
        assertEquals(setOf("lod_far", "opengl"), config.tweaks)
    }

    @Test
    fun resolveMergesTweaksParamsAndCustom() {
        val config = Config()
            .toggled("fps", true)
            .withParam("fps", 144)
            .toggled("show_fps", true)
            .withCustom("DFIntTaskSchedulerTargetFps", "200")
            .withCustom("FFlagCustomThing", "TRUE")
        val flags = Resolver.resolve(config)
        assertEquals("200", flags["DFIntTaskSchedulerTargetFps"])
        assertEquals("true", flags["FFlagDebugDisplayFPS"])
        assertEquals("true", flags["FFlagCustomThing"])
        assertEquals(5, flags.size)
        assertEquals("false", flags["FFlagTaskSchedulerLimitTargetFpsTo2402"])
    }

    @Test
    fun paramCoercion() {
        val tweak = Catalog.tweak("msaa")!!
        assertEquals(8L, Config().withParam("msaa", 7).paramOf(tweak))
        assertEquals(4L, Config().paramOf(tweak))
        val fps = Catalog.tweak("fps")!!
        assertEquals(240L, Config().withParam("fps", 9999).paramOf(fps))
        assertEquals(60L, Config().withParam("fps", -5).paramOf(fps))
    }

    @Test
    fun disabledTweakDoesNotResolveParam() {
        val flags = Resolver.resolve(Config().withParam("fps", 100))
        assertTrue(flags.isEmpty())
    }

    @Test
    fun profileApplication() {
        for (profile in Catalog.profiles) {
            val config = Config(custom = mapOf("FFlagKeep" to "true")).withProfile(profile)
            val flags = Resolver.resolve(config)
            assertEquals(profile.id, config.profile)
            assertEquals("true", flags["FFlagKeep"])
            assertTrue(flags.size > 3)
            val fpsFlag = flags["DFIntTaskSchedulerTargetFps"]
            assertEquals(profile.params["fps"].toString(), fpsFlag)
        }
    }

    @Test
    fun editingClearsProfile() {
        val config = Config().withProfile(Catalog.profiles.first())
        assertNull(config.toggled("show_fps", true).profile)
    }

    @Test
    fun codecRoundTrip() {
        val config = Config()
            .withProfile(Catalog.profiles[1])
            .withCustom("DFIntFoo", "5")
        assertEquals(config, ConfigCodec.decode(ConfigCodec.encode(config)))
    }

    @Test
    fun codecDropsUnknownAndInvalid() {
        val decoded = ConfigCodec.decode(
            "{\"tweaks\":[\"fps\",\"ghost\"],\"params\":{\"fps\":100,\"ghost\":1},\"custom\":{\"FFlagOk\":true,\"bad name\":1,\"DFIntX\":\"zz\"},\"profile\":\"nope\"}"
        )
        assertEquals(setOf("fps"), decoded.tweaks)
        assertEquals(mapOf("fps" to 100L), decoded.params)
        assertEquals(mapOf("FFlagOk" to "true"), decoded.custom)
        assertNull(decoded.profile)
    }

    @Test
    fun backupRoundTripAndRawImport() {
        val config = Config().toggled("fps", true).withCustom("DFIntFoo", "5")
        val text = BackupCodec.encode(config, 1234L)
        assertEquals(config.copy(profile = null), BackupCodec.decode(text))
        assertEquals(1234L, BackupCodec.createdAt(text))
        val raw = BackupCodec.decode("{\"DFIntTaskSchedulerTargetFps\":144,\"FFlagDebugDisplayFPS\":true,\"bad\":1}")
        assertEquals(mapOf("DFIntTaskSchedulerTargetFps" to "144", "FFlagDebugDisplayFPS" to "true"), raw.custom)
    }

    @Test(expected = IllegalArgumentException::class)
    fun backupRejectsGarbage() {
        BackupCodec.decode("{\"x\":1}")
    }
}

class ReleaseTest {
    @Test
    fun versions() {
        assertTrue(Versions.isNewer("v1.0.1", "1.0.0"))
        assertTrue(Versions.isNewer("1.10.0", "1.9.9"))
        assertFalse(Versions.isNewer("1.0", "1.0.0"))
        assertFalse(Versions.isNewer("v0.9", "1.0.0"))
        assertFalse(Versions.isNewer("nightly", "1.0.0"))
        assertEquals(listOf(2, 3, 4), Versions.parse("V2.3.4-beta"))
    }

    @Test
    fun parseRelease() {
        val json = """
            {"tag_name":"v1.2.0","name":"One two","html_url":"https://example.com/r","body":"notes",
             "assets":[
               {"name":"notes.txt","browser_download_url":"https://example.com/n","size":3},
               {"name":"FlagBoot-debug.apk","browser_download_url":"https://example.com/d.apk","size":10},
               {"name":"FlagBoot-release.apk","browser_download_url":"https://example.com/r.apk","size":20,
                "digest":"sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"}
             ]}
        """.trimIndent()
        val release = ReleaseParser.parse(json)
        assertEquals("v1.2.0", release.tag)
        assertEquals("One two", release.title)
        assertEquals("FlagBoot-release.apk", release.asset?.name)
        assertEquals(20L, release.asset?.size)
        assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", release.asset?.sha256)
    }

    @Test
    fun versionFromTitleWhenTagIsNotVersion() {
        val json = """{"tag_name":"release","name":"mega-top v1.1.0","assets":[]}"""
        val release = ReleaseParser.parse(json)
        assertEquals("1.1.0", release.version)
        assertTrue(Versions.isNewer(release.version, "1.0.0"))
        assertFalse(Versions.isNewer(release.version, "1.1.0"))
        assertEquals("release", ReleaseParser.parse("""{"tag_name":"release","name":"mega-top 2","assets":[]}""").version)
        assertEquals("v1.3.0", ReleaseParser.parse("""{"tag_name":"v1.3.0","assets":[]}""").version)
    }

    @Test
    fun parseReleaseWithoutApk() {
        val release = ReleaseParser.parse("{\"tag_name\":\"v2\",\"assets\":[]}")
        assertNull(release.asset)
        assertEquals("v2", release.title)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseReleaseWithoutTag() {
        ReleaseParser.parse("{\"name\":\"x\"}")
    }

    @Test
    fun bilingualNotes() {
        val body = "## English\n- **Fast** start\n- Fix `bug`\n\n## Русский\n- Быстрый запуск\n- Исправлена ошибка"
        assertEquals("• Fast start\n• Fix bug", ReleaseNotes.pick(body, "en"))
        assertEquals("• Быстрый запуск\n• Исправлена ошибка", ReleaseNotes.pick(body, "ru"))
    }

    @Test
    fun singleLanguageNotesFallback() {
        assertEquals("• one\n• two", ReleaseNotes.pick("- one\n- two", "ru"))
        assertEquals("• only ru", ReleaseNotes.pick("### Русский\n- only ru", "en"))
    }
}

class DayBucketsTest {
    @Test
    fun splitsAcrossMidnight() {
        val zone: ZoneId = ZoneOffset.UTC
        val map = HashMap<Long, Long>()
        val day = 86_400_000L
        DayBuckets.add(map, day - 1_000L, day + 2_000L, zone)
        assertEquals(1_000L, map[0L])
        assertEquals(2_000L, map[1L])
    }

    @Test
    fun ignoresEmptySpans() {
        val map = HashMap<Long, Long>()
        DayBuckets.add(map, 100L, 100L, ZoneOffset.UTC)
        DayBuckets.add(map, 200L, 100L, ZoneOffset.UTC)
        assertTrue(map.isEmpty())
    }

    @Test
    fun accumulatesSameDay() {
        val map = HashMap<Long, Long>()
        DayBuckets.add(map, 1_000L, 2_000L, ZoneOffset.UTC)
        DayBuckets.add(map, 5_000L, 6_500L, ZoneOffset.UTC)
        assertEquals(2_500L, map[0L])
    }
}
