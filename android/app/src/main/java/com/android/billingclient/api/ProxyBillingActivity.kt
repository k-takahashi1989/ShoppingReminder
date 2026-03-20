package com.android.billingclient.api

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.util.Log

/**
 * NullPointerException クラッシュ修正のための ProxyBillingActivity 上書き実装。
 *
 * Google Play Billing ライブラリの ProxyBillingActivity は、PendingIntent が
 * null の場合に getIntentSender() を呼び出してクラッシュする。
 * このクラスはライブラリの同名クラスをシャドウイングし、null チェックを追加することで
 * クラッシュを防ぐ。
 *
 * 参照: https://issuetracker.google.com/issues/231701724
 */
class ProxyBillingActivity : Activity() {

    companion object {
        private const val TAG = "ProxyBillingActivity"
        private const val REQUEST_CODE = 1
        private const val EXTRA_PROXY_INTENT = "proxyIntent"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 回転など Activity 再生成時はスキップ
        if (savedInstanceState != null) return

        @Suppress("DEPRECATION")
        val pendingIntent: PendingIntent? = intent?.getParcelableExtra(EXTRA_PROXY_INTENT)

        if (pendingIntent == null) {
            Log.w(TAG, "PendingIntent が null のためバイリングフローをキャンセルします")
            setResult(RESULT_CANCELED)
            finish()
            return
        }

        try {
            startIntentSenderForResult(
                pendingIntent.intentSender,
                REQUEST_CODE,
                Intent(),
                0, 0, 0
            )
        } catch (e: Exception) {
            Log.e(TAG, "バイリングフローの起動に失敗しました", e)
            setResult(RESULT_CANCELED)
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CODE) {
            setResult(resultCode, data)
            finish()
        }
    }
}
