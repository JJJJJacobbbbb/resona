package com.resona.data

import com.resona.data.codec.RecipeCodec
import com.resona.data.codec.SoundscapeRecipe
import com.resona.data.model.CuratedPresets
import com.resona.dsp.model.CustomSynthParams
import com.resona.dsp.model.EngineSnapshot
import com.resona.dsp.model.SoundSourceType
import com.resona.dsp.model.SpatialPosition
import com.resona.dsp.model.VoiceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream

class RecipeCodecTest {

    @Test
    fun shareCodeRoundTripPreservesAllVoicesAndParams() {
        val preset = CuratedPresets.defaults.first()
        val original = SoundscapeRecipe(
            name = preset.name,
            description = preset.description,
            snapshot = preset.snapshot
        )

        val code = RecipeCodec.toShareCode(original)
        assertTrue("Share code should start with RESONA1:", code.startsWith("RESONA1:"))

        val decoded = RecipeCodec.fromShareCodeOrJson(code).getOrThrow()
        assertEquals(original.name, decoded.name)
        assertEquals(original.snapshot.voices.size, decoded.snapshot.voices.size)
        assertEquals(original.snapshot.voices.first().params, decoded.snapshot.voices.first().params)
    }

    @Test
    fun customSynthVoiceRoundTripsCleanlyThroughShareCode() {
        val tpl = CustomSynthParams.STARTER_TEMPLATES[2]
        val customVoice = VoiceState(
            id = "custom_1",
            type = SoundSourceType.CUSTOM_SYNTH,
            position = SpatialPosition(-0.25f, 0.4f),
            gain = 0.78f,
            params = tpl.params,
            customName = "深夜壁炉火",
            customAccentHex = tpl.accentHex,
            customSourceId = "src_fire_01"
        )
        val recipe = SoundscapeRecipe(
            name = "深夜壁炉火",
            description = "Resona 自制音源 · 声音工坊",
            snapshot = EngineSnapshot(voices = listOf(customVoice))
        )

        val code = RecipeCodec.toShareCode(recipe)
        val decoded = RecipeCodec.fromShareCodeOrJson(code).getOrThrow()
        val decodedVoice = decoded.snapshot.voices.single()
        assertEquals(SoundSourceType.CUSTOM_SYNTH, decodedVoice.type)
        assertEquals("深夜壁炉火", decodedVoice.displayLabel)
        assertEquals(tpl.accentHex, decodedVoice.effectiveAccentColorHex)
        assertEquals("src_fire_01", decodedVoice.customSourceId)
        assertEquals(tpl.params, decodedVoice.params)
    }

    @Test
    fun prettyJsonRoundTripSucceeds() {
        val preset = CuratedPresets.defaults.last()
        val original = SoundscapeRecipe(name = preset.name, snapshot = preset.snapshot)
        val json = RecipeCodec.toPrettyJson(original)
        val decoded = RecipeCodec.fromShareCodeOrJson(json).getOrThrow()
        assertEquals(original.snapshot, decoded.snapshot)
    }

    @Test
    fun malformedInputReturnsFailureWithoutCrashing() {
        val result = RecipeCodec.fromShareCodeOrJson("NOT_A_VALID_RECIPE")
        assertTrue(result.isFailure)
    }

    @Test
    fun oversizedGzipPayloadIsRejectedSafely() {
        val hugePayload = ByteArray(100_000) { 'A'.code.toByte() }
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(hugePayload) }
        val code = "RESONA1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(baos.toByteArray())
        val result = RecipeCodec.fromShareCodeOrJson(code)
        assertTrue("Payload exceeding 64KB decompressed limit must fail", result.isFailure)
    }

    @Test
    fun recipeExceedingEightVoicesIsRejected() {
        val tooManyVoices = (1..9).map { idx ->
            VoiceState(
                id = "v_$idx",
                type = SoundSourceType.PINK_NOISE,
                position = SpatialPosition(0.2f, 0.2f),
                gain = 0.5f
            )
        }
        val recipe = SoundscapeRecipe(
            name = "Too Many Layers",
            snapshot = EngineSnapshot(voices = tooManyVoices)
        )
        val code = RecipeCodec.toShareCode(recipe)
        val result = RecipeCodec.fromShareCodeOrJson(code)
        assertTrue("Recipes with > 8 voices must be rejected", result.isFailure)
    }
}
