package com.m0h31h31.bamburfidreader.nfc

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.IntentCompat
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.withAppLanguage

class MusicTagActivity : Activity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLanguage())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (intent.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return
            val tagUri = intent.data ?: return
            val messages = IntentCompat.getParcelableArrayExtra(
                intent, NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java
            )
            val song = messages?.filterIsInstance<NdefMessage>()?.firstNotNullOfOrNull { message ->
                if (message.records.firstOrNull()?.toUri() == tagUri) NdefMusicTag.fromNdefMessage(message) else null
            } ?: return

            try {
                startActivity(song.playbackIntent())
            } catch (_: ActivityNotFoundException) {
                showOpenFailed(song.platform)
            } catch (_: SecurityException) {
                showOpenFailed(song.platform)
            }
        } finally {
            finish()
        }
    }

    private fun showOpenFailed(platform: NdefMusicPlatform) {
        val message = getString(R.string.ndef_music_open_failed, getString(platform.labelRes))
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
