package com.resona.data.codec

import com.resona.dsp.model.EngineSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Open, human-readable and compact shareable Soundscape Recipe schema.
 */
@Serializable
data class SoundscapeRecipe(
    val version: Int = CURRENT_VERSION,
    val name: String,
    val description: String = "",
    val snapshot: EngineSnapshot
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

/**
 * Encodes and decodes Resona soundscape recipes in two interoperable formats:
 * 1) Pretty JSON (for `.resona.json` file export / GitHub Discussions).
 * 2) Compact `RESONA1:<GZIP+Base64URL>` string (ideal for QR codes and chat copy-paste).
 */
object RecipeCodec {
    private const val PREFIX = "RESONA1:"
    private const val MAX_DECOMPRESSED_BYTES = 65_536
    private const val MAX_IMPORT_VOICES = 8

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val prettyJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun toPrettyJson(recipe: SoundscapeRecipe): String = prettyJson.encodeToString(recipe)

    fun fromJson(rawJson: String): Result<SoundscapeRecipe> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.length <= MAX_DECOMPRESSED_BYTES) { "Recipe JSON exceeds maximum allowed size" }
        val parsed = json.decodeFromString<SoundscapeRecipe>(trimmed)
        require(parsed.name.isNotBlank()) { "Recipe name cannot be blank" }
        require(parsed.snapshot.voices.size <= MAX_IMPORT_VOICES) {
            "Recipe supports at most $MAX_IMPORT_VOICES sound layers"
        }
        parsed
    }

    fun toShareCode(recipe: SoundscapeRecipe): String {
        val rawBytes = json.encodeToString(recipe).toByteArray(Charsets.UTF_8)
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(rawBytes) }
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(baos.toByteArray())
        return PREFIX + encoded
    }

    fun fromShareCodeOrJson(input: String): Result<SoundscapeRecipe> = runCatching {
        val trimmed = input.trim()
        if (trimmed.startsWith("{")) {
            return fromJson(trimmed)
        }
        require(trimmed.startsWith(PREFIX)) {
            "Unrecognized recipe format. Expected '$PREFIX...' or JSON."
        }
        val payload = trimmed.removePrefix(PREFIX).trim()
        val compressed = Base64.getUrlDecoder().decode(payload)
        val rawJson = GZIPInputStream(ByteArrayInputStream(compressed)).use { gz ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(2048)
            var total = 0
            while (true) {
                val n = gz.read(buf)
                if (n <= 0) break
                total += n
                require(total <= MAX_DECOMPRESSED_BYTES) { "Decompressed recipe exceeds 64KB limit" }
                out.write(buf, 0, n)
            }
            out.toString(Charsets.UTF_8.name())
        }
        fromJson(rawJson).getOrThrow()
    }
}
