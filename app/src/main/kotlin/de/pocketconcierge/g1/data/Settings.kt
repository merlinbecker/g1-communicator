package de.pocketconcierge.g1.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.CardParser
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
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p -> fromPrefs(p) }

    private fun fromPrefs(p: Preferences) = AppSettings(
        serverUrl = p[K.SERVER].orEmpty(),
        hasToken = !p[K.TOKEN].isNullOrEmpty(),
        glassesLeft = p[K.LEFT],
        glassesRight = p[K.RIGHT],
        keyMap = p[K.KEYMAP].orEmpty(),
        displayMode = p[K.MODE] ?: AppSettings.MODE_BMP,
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

    /** Server gewechselt: Cursor und Karten verwerfen. */
    suspend fun resetCards() = context.dataStore.edit {
        it.remove(K.SINCE)
        it.remove(K.CARDS)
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
