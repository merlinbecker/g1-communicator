package de.pocketconcierge.g1.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.CardParser
import de.pocketconcierge.g1.tiles.TileEnvelope
import de.pocketconcierge.g1.tiles.TileParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val serverUrl: String = "",
    val hasToken: Boolean = false,
    val glassesLeft: String? = null,
    val glassesRight: String? = null,
    val keyMap: String = "",
    val displayMode: String = MODE_BMP,
    /** Kopf heben zeigt, Kopf senken blendet aus (Spec 002). */
    val headControl: Boolean = true,
    /** Winkel für „Kopf gehoben“ in Grad (0–60) oder null = an der Brille nichts ändern. */
    val headUpAngle: Int? = null,
    /** Zuletzt vom Server bestätigtes Format: true = tiles-1. */
    val tilesFormat: Boolean = false,
) {
    companion object {
        const val MODE_BMP = "bmp"
        const val MODE_TEXT = "text"
    }
}

/** Einstellungen (DataStore), Token verschlüsselt mit einem Schlüssel im Android Keystore (AES-GCM). */
class Settings(private val context: Context) {
    private object K {
        val SERVER = stringPreferencesKey("server_url")
        val TOKEN = stringPreferencesKey("token_enc")
        val LEFT = stringPreferencesKey("glasses_left")
        val RIGHT = stringPreferencesKey("glasses_right")
        val KEYMAP = stringPreferencesKey("key_map")
        val MODE = stringPreferencesKey("display_mode")
        val SINCE = longPreferencesKey("since")
        val CARDS = stringPreferencesKey("cards")
        val TILE_SINCE = longPreferencesKey("tile_since")
        val TILE_CARDS = stringPreferencesKey("tile_cards")
        val FORMAT_TILES = booleanPreferencesKey("format_tiles")
        val HEAD_CONTROL = booleanPreferencesKey("head_control")
        val HEAD_ANGLE = intPreferencesKey("head_up_angle")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p -> fromPrefs(p) }

    private fun fromPrefs(p: Preferences) = AppSettings(
        serverUrl = p[K.SERVER].orEmpty(),
        hasToken = !p[K.TOKEN].isNullOrEmpty(),
        glassesLeft = p[K.LEFT],
        glassesRight = p[K.RIGHT],
        keyMap = p[K.KEYMAP].orEmpty(),
        displayMode = p[K.MODE] ?: AppSettings.MODE_BMP,
        headControl = p[K.HEAD_CONTROL] ?: true,
        headUpAngle = p[K.HEAD_ANGLE],
        tilesFormat = p[K.FORMAT_TILES] ?: false,
    )

    suspend fun current(): AppSettings = flow.first()

    suspend fun setServer(url: String) = context.dataStore.edit { it[K.SERVER] = url.trim().trimEnd('/') }

    suspend fun setToken(token: String) = context.dataStore.edit {
        if (token.isEmpty()) it.remove(K.TOKEN) else it[K.TOKEN] = TokenCipher.encrypt(token)
    }

    /** Entschlüsseltes Token oder null. Nie loggen. */
    suspend fun token(): String? = context.dataStore.data.first()[K.TOKEN]?.let {
        try { TokenCipher.decrypt(it) } catch (e: Exception) { null }
    }

    suspend fun setGlasses(left: String?, right: String?) = context.dataStore.edit {
        if (left == null) it.remove(K.LEFT) else it[K.LEFT] = left
        if (right == null) it.remove(K.RIGHT) else it[K.RIGHT] = right
    }

    suspend fun setKeyMap(s: String) = context.dataStore.edit { it[K.KEYMAP] = s }

    suspend fun setDisplayMode(m: String) = context.dataStore.edit { it[K.MODE] = m }

    suspend fun since(): Long = context.dataStore.data.first()[K.SINCE] ?: 0L

    /** Cursor und die letzten Karten (offline ansehen). */
    suspend fun saveCards(since: Long, cards: List<Card>) = context.dataStore.edit {
        it[K.SINCE] = since
        it[K.CARDS] = JsonArray(cards.map { c -> c.raw }).toString()
    }

    suspend fun loadCards(): List<Card> {
        val s = context.dataStore.data.first()[K.CARDS] ?: return emptyList()
        return try {
            (Json.parseToJsonElement(s) as JsonArray).mapNotNull { (it as? JsonObject)?.let(CardParser::fromJson) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun setHeadControl(on: Boolean) = context.dataStore.edit { it[K.HEAD_CONTROL] = on }

    suspend fun setHeadUpAngle(deg: Int?) = context.dataStore.edit {
        if (deg == null) it.remove(K.HEAD_ANGLE) else it[K.HEAD_ANGLE] = deg.coerceIn(0, 60)
    }

    suspend fun setTilesFormat(on: Boolean) = context.dataStore.edit { it[K.FORMAT_TILES] = on }

    /** Cursor und Hüllen im Format tiles-1 (eigener Cursor, wie der R1-Client). */
    suspend fun tileSince(): Long = context.dataStore.data.first()[K.TILE_SINCE] ?: 0L

    suspend fun saveTiles(since: Long, envelopes: List<TileEnvelope>) = context.dataStore.edit {
        it[K.TILE_SINCE] = since
        it[K.TILE_CARDS] = JsonArray(envelopes.map { e -> e.raw }).toString()
    }

    suspend fun loadTiles(): List<TileEnvelope> {
        val s = context.dataStore.data.first()[K.TILE_CARDS] ?: return emptyList()
        return try {
            (Json.parseToJsonElement(s) as JsonArray).mapNotNull { (it as? JsonObject)?.let(TileParser::envelope) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Server gewechselt: Cursor und Karten verwerfen (beide Formate). */
    suspend fun resetCards() = context.dataStore.edit {
        it.remove(K.SINCE)
        it.remove(K.CARDS)
        it.remove(K.TILE_SINCE)
        it.remove(K.TILE_CARDS)
        it.remove(K.FORMAT_TILES)
    }
}

/** AES-256-GCM mit nicht exportierbarem Schlüssel im Android Keystore. Format: Base64(iv || ciphertext). */
object TokenCipher {
    private const val ALIAS = "g1_device_token"
    private const val STORE = "AndroidKeyStore"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(STORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val out = c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    fun decrypt(enc: String): String {
        val b = Base64.decode(enc, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
        return String(c.doFinal(b, 12, b.size - 12), Charsets.UTF_8)
    }
}
