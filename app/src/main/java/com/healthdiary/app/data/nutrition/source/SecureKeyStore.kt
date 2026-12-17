package com.healthdiary.app.data.nutrition.source

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 第三方营养数据 API Key 的加密存储。
 *
 * ## 为什么不用 `androidx.security:security-crypto`
 *
 * 那个库（`EncryptedSharedPreferences`）官方**已经标记废弃**，而且引入它要动依赖树
 * —— 这个项目对「加依赖要重核权限清单」有明确教训（ML Kit 那次偷偷带进 INTERNET）。
 * 直接用 [android.security.keystore] 只多几十行，零新依赖。
 *
 * ## 密钥去哪了
 *
 * 真正的密钥**不由 App 保存**，它生成在 **Android Keystore** 里（TEE/StrongBox，取决于设备），
 * 私钥材料**永远不出安全硬件**。这里存进 DataStore 的只是密文 ——
 * 拿到 DataStore 文件也解不开，因为解密必须在同一台设备的 Keystore 里做。
 * 卸载重装 / 恢复出厂后密钥失效，密文自然作废（这是特性不是 bug：换机本就该重新填 Key）。
 *
 * ## ⚠️ 三条红线
 *
 * 1. **绝不 Log 明文** —— 连长度都不打（长度也是信息）。这里只有「成功/失败」。
 * 2. **绝不返回完整 Key** —— 对外只给 [mask]，形如 `53b9…(49)`。
 * 3. **绝不明文落盘** —— 存进去的一定是 `encrypt` 的输出。
 */
internal object SecureKeyStore {

    private const val TAG = "EaseNutriKey"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "ease_nutrition_api_key_v1"
    private const val TRANSFORM = "AES/GCM/NoPadding"
    /** GCM 的认证标签长度（bit）。128 是通用值 */
    private const val TAG_BITS = 128
    /** GCM 的 IV 固定 12 字节 —— 不是随便挑的，GCM 规范推荐值，短 IV 会削弱安全性 */
    private const val IV_BYTES = 12

    /** 保护 [secretKey] 的锁。**理由见那个函数的注释 —— 这不是防御性编程，是真踩过的坑** */
    private val keyLock = Any()

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(KEYSTORE).apply { load(null) }

    /**
     * 取（或首次生成）App 专属的 AES 密钥。**材料不出 Keystore**。
     *
     * ## ⚠️ 必须加锁 —— 2026-10-15 真机上踩到的 bug
     *
     * 「查不到就生成」**不是原子操作**。真机验证时出现过：
     * 一把 Key 刚加密存好，同一秒里另一条路径也走到这里、也发现「没有 Key」，
     * 于是**又生成了一把**——同一别名下 `generateKey()` 是**覆盖**语义，
     * 先那把从此消失，先前加密出来的密文**永远解不开**了
     * （DataStore 里能看到 `"st":"BAD_KEY"`，密文本身完好，就是解不开）。
     *
     * `synchronized` 在这里是**唯一正确**的做法：
     * 换成「先存一把到内存里复用」会把 Key 的生命周期绑到进程上，
     * 而 Keystore 里的那份才是权威（进程重启后还得能解出旧密文）。
     */
    private fun secretKey(): SecretKey = synchronized(keyLock) {
        val ks = keyStore()
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                // ⚠️ **不设 setUserAuthenticationRequired**：那会要求每次读 Key 都解锁一次，
                // 而识别是后台自动跑的，弹指纹会直接毁掉「配置一次、以后自动用」的体验。
                // 威胁模型上，这里的对手是「拿到手机里的文件」，不是「拿到解锁后的手机」。
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        generator.generateKey()
    }

    /**
     * 加密。返回 `Base64(IV ‖ 密文)`。
     *
     * ⚠️ IV **每次重新随机生成**并拼在密文前面 ——
     * 复用 IV 对 GCM 是致命错误（会泄露明文异或关系），
     * Keystore 那边开了 `setRandomizedEncryptionRequired` 也会直接拒绝复用。
     *
     * @return null = 加密失败（此时**不要**退回明文存储，宁可存不进去）
     */
    fun encrypt(plain: String): String? = runCatching {
        if (plain.isBlank()) return null
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(iv + body, Base64.NO_WRAP)
    }.onFailure {
        // ⚠️ 只打异常类型，**不打它携带的任何内容**（异常消息里可能带明文片段）
        Log.w(TAG, "加密失败: " + it::class.java.simpleName)
    }.getOrNull()

    /**
     * 解密。[stored] 是 [encrypt] 的产物。
     * @return null = 解不开（换过设备、密文损坏、Key 被系统清理）——
     *         调用方应当当作「没配过」处理，并提示用户重新填写
     */
    fun decrypt(stored: String): String? = runCatching {
        if (stored.isBlank()) return null
        val raw = Base64.decode(stored, Base64.NO_WRAP)
        if (raw.size <= IV_BYTES) return null
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(TAG_BITS, raw, 0, IV_BYTES)
        )
        String(cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES), Charsets.UTF_8)
    }.onFailure {
        Log.w(TAG, "解密失败: " + it::class.java.simpleName)
    }.getOrNull()

    /**
     * 给界面看的脱敏形式。
     * ⚠️ 和 `OpenAiClient.keyMaskedForLog` 同款：**前 4 位 + 长度**。
     * 前 4 位不足以反推 Key，但足够用户认出「是不是我填的那一把」。
     */
    fun mask(plain: String): String =
        if (plain.isBlank()) "" else plain.take(4) + "…(" + plain.length + ")"
}
