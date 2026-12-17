package com.healthdiary.app.ui.notify

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.TileService

class PaymentShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val status = AlipaySuccessService.launchRecognition(this, intent.action == ACTION_TILE)
            if (status == PaymentPageAccess.OFF) {
                runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
        }
        finish()
    }

    companion object {
        internal const val ACTION_TILE = "com.healthdiary.app.payment.FROM_TILE"
    }
}

class PaymentShortcutTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            icon = android.graphics.drawable.Icon.createWithResource(
                this@PaymentShortcutTile, com.healthdiary.app.R.drawable.ease_status_mascot)
            updateTile()
        }
    }


    @Suppress("DEPRECATION")
    override fun onClick() {
        if (isLocked) return
        val launch = Intent(this, PaymentShortcutActivity::class.java)
            .setAction(PaymentShortcutActivity.ACTION_TILE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(launch)
        }
    }
}
