package com.healthdiary.app.ui.intimacy

import android.graphics.BitmapFactory
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.InAppCameraDialog
import com.healthdiary.app.util.ScanPhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object PrivatePhotoCipher {
    private const val alias = "ease.intimacy.photo.v1"

    @Synchronized
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    fun encrypt(bytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        require(cipher.iv.size == 12)
        return cipher.iv + cipher.doFinal(bytes)
    }

    fun decrypt(bytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        return cipher.doFinal(bytes, 12, bytes.size - 12)
    }
}

@Composable
internal fun PrivatePhotoEditor(photo: ByteArray?, enabled: Boolean, change: (ByteArray?) -> Unit, busy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var camera by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val preview by produceState<android.graphics.Bitmap?>(null, photo) {
        value = null
        if (photo != null) value = withContext(Dispatchers.Default) {
            runCatching {
                val bytes = PrivatePhotoCipher.decrypt(photo)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }

    fun importPhoto(uri: Uri, fromCamera: Boolean) {
        loading = true
        busy(true)
        error = false
        scope.launch {
            try {
                val jpeg = requireNotNull(ScanPhoto.prepareDocumentJpeg(context, uri, maxDimension = 1200))
                require(jpeg.size < 1536 * 1024)
                change(withContext(Dispatchers.Default) { PrivatePhotoCipher.encrypt(jpeg) })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = true
            } finally {
                if (fromCamera && uri.authority == "${context.packageName}.fileprovider" &&
                    uri.getQueryParameter("easeCapturedAt") != null) {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                }
                loading = false
                busy(false)
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { importPhoto(it, false) }
    }
    if (camera) InAppCameraDialog(title = "拍摄备注照片", guide = "拍摄要附在备注中的照片", mode = "备注照片",
        onDismiss = { camera = false }, onPhoto = { camera = false; importPhoto(it, true) })

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        preview?.let { bitmap -> Image(bitmap.asImageBitmap(), "备注照片", Modifier.fillMaxWidth().heightIn(max = 240.dp)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = enabled && !loading) { Text(if (photo == null) "选照片" else "换照片") }
            OutlinedButton(onClick = { camera = true }, enabled = enabled && !loading) { Text("拍照") }
            if (photo != null) TextButton(onClick = { change(null) }, enabled = enabled && !loading) { Text("移除") }
        }
        Text(if (loading) "正在处理照片…" else "照片仅在本机加密保存。每条备注可附一张。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (error) Text("照片未能添加 请重新选择或拍摄", color = MaterialTheme.colorScheme.error)
    }
}
