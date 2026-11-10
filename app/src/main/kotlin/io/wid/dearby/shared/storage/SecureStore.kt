package io.wid.dearby.shared.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore의 AES-256-GCM 키로 값마다 암호화해 SharedPreferences `secure.xml`에 둔다(README "로그인").
 * 키는 기기 밖으로 나가지 않고 백업되지도 않는다. 파일은 백업에서 뺐고(res/xml의 백업 규칙), 다른 기기에 복원되더라도
 * 풀 수 없어 지운다. 값의 이름을 AAD로 묶어 한 이름의 암호문을 다른 이름 자리에 옮겨 놓아도 풀리지 않는다.
 * 평문은 메모리에만 있고 로그에 남기지 않는다
 */
class SecureStore(context: Context) : SecureStorage {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    @Synchronized
    override fun read(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return try {
            decrypt(key, stored)
        } catch (e: GeneralSecurityException) {
            // 키가 없어졌거나(다른 기기 · 앱 데이터 일부만 복원) 암호문이 망가졌다: 다시 풀 수 없으니 지운다.
            // Keystore의 일시 오류(KeyStoreException 등)로는 지우지 않는다(그때 지우면 멀쩡한 로그인이 풀린다)
            if (e.isPermanent()) prefs.edit(commit = true) { remove(key) }
            null
        } catch (_: IllegalArgumentException) {
            prefs.edit(commit = true) { remove(key) } // base64 · 길이가 틀린 값
            null
        }
    }

    private fun GeneralSecurityException.isPermanent() = this is AEADBadTagException ||
        this is UnrecoverableKeyException ||
        this is KeyPermanentlyInvalidatedException ||
        this is MissingKeyException

    // 회전된 refresh token을 잃지 않게 바로 디스크에 쓴다(commit)
    @Synchronized
    override fun write(key: String, value: String?) {
        val sealed = value?.let { encrypt(key, it) }
        prefs.edit(commit = true) { if (sealed == null) remove(key) else putString(key, sealed) }
    }

    private fun encrypt(key: String, value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        cipher.updateAAD(key.toByteArray())
        val sealed = cipher.iv + cipher.doFinal(value.toByteArray())
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun decrypt(key: String, stored: String): String {
        val sealed = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val keyEntry = keyStore().getKey(ALIAS, null) as SecretKey? ?: throw MissingKeyException()
        cipher.init(Cipher.DECRYPT_MODE, keyEntry, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        cipher.updateAAD(key.toByteArray())
        return String(cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES))
    }

    private fun secretKey(): SecretKey = keyStore().getKey(ALIAS, null) as SecretKey?
        ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }

    private fun keyStore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private class MissingKeyException : GeneralSecurityException()

    private companion object {
        /** 백업 규칙(res/xml/backup_rules.xml · data_extraction_rules.xml)이 이 이름으로 뺀다 */
        const val FILE = "secure"
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "dearby_secure_store"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
