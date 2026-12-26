package com.m0h31h31.bamburfidreader

import com.m0h31h31.bamburfidreader.ui.components.AppAlertDialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.core.database.sqlite.transaction
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.m0h31h31.bamburfidreader.ui.navigation.AppNavigation
import com.m0h31h31.bamburfidreader.ui.navigation.NDEF_WRITE_ROUTE
import com.m0h31h31.bamburfidreader.ui.screens.NfcDiagnosticController
import com.m0h31h31.bamburfidreader.ui.screens.NfcDiagnosticsDialog
import com.m0h31h31.bamburfidreader.ui.screens.NdefWriteRequest
import com.m0h31h31.bamburfidreader.ui.screens.NdefWriteType
import com.m0h31h31.bamburfidreader.ui.theme.AppUiStyle
import com.m0h31h31.bamburfidreader.ui.theme.ColorPalette
import com.m0h31h31.bamburfidreader.ui.theme.DEFAULT_APP_UI_STYLE
import com.m0h31h31.bamburfidreader.ui.theme.ThemeMode
import com.m0h31h31.bamburfidreader.ui.theme.BambuRfidReaderTheme
import com.m0h31h31.bamburfidreader.util.normalizeColorValue
import androidx.core.content.FileProvider
import com.m0h31h31.bamburfidreader.data.DatabaseBackup
import com.m0h31h31.bamburfidreader.cost.CostController
import com.m0h31h31.bamburfidreader.data.FilamentDbHelper
import com.m0h31h31.bamburfidreader.data.TagDump
import com.m0h31h31.bamburfidreader.data.CatalogNames
import com.m0h31h31.bamburfidreader.data.TRAY_UID_TABLE
import com.m0h31h31.bamburfidreader.data.syncCrealityMaterialDatabase
import com.m0h31h31.bamburfidreader.logging.LogCollector
import com.m0h31h31.bamburfidreader.logging.logDebug
import com.m0h31h31.bamburfidreader.model.CModifyRecoveryInfo
import com.m0h31h31.bamburfidreader.model.CrealityMaterial
import com.m0h31h31.bamburfidreader.model.CrealityTagData
import com.m0h31h31.bamburfidreader.model.CrealityWritePending
import com.m0h31h31.bamburfidreader.model.DEFAULT_REMAINING_PERCENT
import com.m0h31h31.bamburfidreader.model.DisplayData
import com.m0h31h31.bamburfidreader.model.FilamentColorEntry
import com.m0h31h31.bamburfidreader.model.InventoryItem
import com.m0h31h31.bamburfidreader.model.NfcUiState
import com.m0h31h31.bamburfidreader.model.ParsedBlockData
import com.m0h31h31.bamburfidreader.model.ParsedField
import com.m0h31h31.bamburfidreader.model.ReaderBrand
import com.m0h31h31.bamburfidreader.model.ShareTagDbMeta
import com.m0h31h31.bamburfidreader.model.ShareTagItem
import com.m0h31h31.bamburfidreader.model.SnapmakerShareTagItem
import com.m0h31h31.bamburfidreader.model.SnapmakerTagData
import com.m0h31h31.bamburfidreader.nfc.BambuMifareOperator
import com.m0h31h31.bamburfidreader.nfc.BambuNfcOperation
import com.m0h31h31.bamburfidreader.nfc.BambuNfcResult
import com.m0h31h31.bamburfidreader.nfc.FormatTagBrand
import com.m0h31h31.bamburfidreader.nfc.FormatTagBrandDetector
import com.m0h31h31.bamburfidreader.nfc.MifareClassicSession
import com.m0h31h31.bamburfidreader.nfc.MifareNdefBlock
import com.m0h31h31.bamburfidreader.nfc.MifareNdefWriteResult
import com.m0h31h31.bamburfidreader.nfc.NdefMusicTag
import com.m0h31h31.bamburfidreader.nfc.AndroidNfcDiscovery
import com.m0h31h31.bamburfidreader.nfc.NfcDelivery
import com.m0h31h31.bamburfidreader.nfc.NfcReadFailureStage
import com.m0h31h31.bamburfidreader.nfc.NfcDiscoveryStatus
import com.m0h31h31.bamburfidreader.nfc.consumeNfcTag
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityConfig
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityMode
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityPreferences
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityReport
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityTestResult
import com.m0h31h31.bamburfidreader.nfc.WifiNdefInputError
import com.m0h31h31.bamburfidreader.nfc.createNdefAppRecord
import com.m0h31h31.bamburfidreader.nfc.createNdefDeepLinkMessage
import com.m0h31h31.bamburfidreader.nfc.createWifiNdefRecord
import com.m0h31h31.bamburfidreader.nfc.normalizeNdefAppPackageName
import com.m0h31h31.bamburfidreader.nfc.normalizeNdefDeepLink
import com.m0h31h31.bamburfidreader.nfc.shouldHandlePassiveNfcRead
import com.m0h31h31.bamburfidreader.nfc.validateWifiNdefCredentials
import com.m0h31h31.bamburfidreader.nfc.writeMifareNdefTlv
import com.m0h31h31.bamburfidreader.utils.NetworkUtils
import com.m0h31h31.bamburfidreader.utils.AnalyticsReporter
import com.m0h31h31.bamburfidreader.utils.UpdateInfo
import com.m0h31h31.bamburfidreader.utils.tagDownloadFailure
import com.m0h31h31.bamburfidreader.ui.screens.snapmakerMainTypeName
import com.m0h31h31.bamburfidreader.ui.screens.snapmakerSubTypeName
import com.m0h31h31.bamburfidreader.utils.ConfigManager
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.io.IOException
import java.util.UUID
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.zip.ZipInputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private const val SHARE_BUNDLE_ZIP_NAME = "rfid_data.zip"
private const val SHARE_EXTRACT_MARKER_FILE = ".bundle_extracted"
private const val SHARE_IMPORT_ZIP_MIME = "application/zip"
private const val WRITE_KEY_LENGTH_BYTES = 6
private const val WRITE_SECTOR_COUNT = 16
private const val RW_AUTH_RETRY_COUNT = 2
private const val RW_BLOCK_RETRY_COUNT = 1
private const val WRITE_RESUME_MAX_ATTEMPTS = 3
private const val RW_RECONNECT_DELAY_MS = 35L
internal const val UI_PREFS_NAME = "ui_prefs"
private const val KEY_VOICE_ENABLED = "voice_enabled"
private const val KEY_UI_STYLE = "ui_style"
private const val KEY_BOOST_REMIND_LAST_MS = "boost_remind_last_ms"
private const val BOOST_REMIND_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000   // 一周
private const val BOOST_DESIGN_URI = "bambulab://bbl/design/model/detail?design_id=2020787&appSharePlatform=copy"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_INVENTORY_ENABLED = "inventory_enabled"
private const val KEY_HIDE_COPIED_TAGS = "hide_copied_tags"
private const val KEY_DUAL_TAG_MODE = "dual_tag_mode"
private const val KEY_TAG_VIEW_MODE = "tag_view_mode"
private const val KEY_COLOR_PALETTE = "color_palette"
private const val KEY_USER_AGREEMENT_VERSION = "user_agreement_version"
private const val CURRENT_USER_AGREEMENT_VERSION = 1
private const val KEY_BAMBU_TAG_ENABLED = "bambu_tag_enabled"
private const val KEY_CREALITY_ENABLED = "creality_enabled"
private const val KEY_SNAPMAKER_TAG_ENABLED = "snapmaker_tag_enabled"
private const val KEY_CLOUD_CONNECT_ENABLED = "cloud_connect_enabled"
private const val KEY_COST_ENABLED = "cost_enabled"
private const val KEY_NDEF_WRITE_ENABLED = "ndef_write_enabled"
private const val KEY_UI_SCALE = "ui_scale"
private const val KEY_AUTO_SHARE_TAG = "auto_share_tag"
private const val KEY_AUTO_DETECT_BRAND = "auto_detect_brand"
private const val KEY_GLOBAL_NFC_LISTENER = "global_nfc_listener"
private const val KEY_NOTICE_GUIDE_SHOWN = "notice_guide_shown"
private const val KEY_LAST_WRITTEN_SOURCE_UID = "last_written_source_uid"
private const val KEY_UI_STYLE_FORCED_VERSION_CODE = "ui_style_forced_version_code"
private const val FORCE_MINIMAL_UI_STYLE_VERSION_CODE = 318

private enum class PendingNfcCompatibilityTest {
    READ_ONLY,
    WRITE_VERIFY
}

// Creality AES keys
private val CREALITY_KEY_DERIVE = byteArrayOf(
    113, 51, 98, 117, 94, 116, 49, 110,
    113, 102, 90, 40, 112, 102, 36, 49
)
private val CREALITY_KEY_DATA = byteArrayOf(
    72, 64, 67, 70, 107, 82, 110, 122,
    64, 75, 65, 116, 66, 74, 112, 50
)
private val CREALITY_LENGTH_TO_WEIGHT = mapOf(
    "0330" to "1 KG", "0247" to "750 G", "0198" to "600 G",
    "0165" to "500 G", "0082" to "250 G"
)
private val CREALITY_WEIGHT_TO_LENGTH: Map<String, String> =
    CREALITY_LENGTH_TO_WEIGHT.entries.associate { (k, v) -> v to k }

// ── 快造 (Snapmaker) RFID 密钥派生盐值 ────────────────────────────────────────
private val SNAPMAKER_SALT_A = "Snapmaker_qwertyuiop[,.;]".toByteArray(Charsets.US_ASCII)
private val SNAPMAKER_SALT_B = "Snapmaker_qwertyuiop[,.;]_1q2w3e".toByteArray(Charsets.US_ASCII)

// 快造 RSA 公钥 (PKCS#1 PEM, key version 0‑9)
private val SNAPMAKER_RSA_KEYS = arrayOf(
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA8oEF7YuKO863TbUxnrvY
H1JFrvCnMapm8Ho952KlfNWbf6IEDMlX6QJpBuvUkrkjWpLJJQurIWL3KFeLUhCh
POrYdiGrdsUlp4YO037iLSlgmzo1dUdgbawAcGox1PvR/Naw5ADibubO2rN49WQR
+BkxxigvoWHSFetaoMCswQ5B/niq3byhzktgmWOcv71F4yFwcxivF8R+s0gSBL4i
/1zNeSUZkbvP4/T0B08i3D+e6fl9xpCnINZ3P9OWcx+p3SB2o4TdmAeKV4hkT9n7
o+/OWr92fx6qbiNKJr04oMhrRsFK6w7hitp2n8RGS64w9lhtplnBgxtbgxAYyUnp
qwIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA8nbtQNABbc5PkyzI0A5m
VH/E8y23Wld0iykvTOoBYJOrPwJDmXsnSyyX84Nv6voSr8FYv3Fb2SqSdOgQLFqp
BXvntXew8rPpq5Ll8gSzLRxE1VmEOVtZWCTJ4Wxwwi79rrFmpa/nAtUeYZIGiiud
w2MzCHXW5G3c1FWhQ0C8vUUMfBQXmGnoHGsul6R8xld6CDCWY8ia/FvfR+KCtMRn
VYyYguYsq4rODWJHiFCOef4FZconUR3RTh0ojvq78CsHk94goxidWzZoKcVnvWhh
bOixTjU37W4JDECEOui3ObMMvJkzxkZo1irlAH7jTiPqhP94U/JbRDpBlHOOn67b
GQIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAxZQPYewwMFaPlcEHq+SH
QS1C1NhVmAaY56qxLyHJ4aNc2iWdCx4/9ZKY4CL6xkeCD88Zndv/xzImplRdoAzo
whD47Vm4iuq8+NqHUI8na6ISd+MZ/O6/eo/ggaEZBX8lR+Yf0qfWtntsI9flUOoJ
mq1IXvNXqOxflUmPyffT40QSkAN4Rr3scB3ozlxuJZehWM/lUmZ1H5PQDwAqsM0T
Rj6ChzVmUbSvwEvbDTwpXkpMA0C5//OW0T//IKDEBYxEl928vYbraLRDRIetgdaD
o+77+ztfOv4AyP/ipikprHwIWi7yga5KUXq/XpNPy6cPISZD+/LBUJBxLELspREP
rQIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAvK8cJyeFeTkFgkSLCCAg
EgR9KAvIHmvK8CRdtn+W6PiIbN04MFIg8jiYW/3fq+AcBFFMo+HtR2gym8JNVx2I
RDI4WdfbR/0gaIHjOQ41OwlXmqqSkDsFmjxVI6bDRZYpHkOfkC+9Vi1Aii4l/Yq9
O7s+2j4zP9GoUWWJPb3mW07Vu+EnHB/XIuaoDJVQAS+ov3xTotCeKdcdgySnNP5g
kOvWUvWtwNQldCRcQ0eo3j5RO+4J4IRK2J8q7BrdV/gbJUE/BBPIOuURPLzNJJO3
wgx4PEwlb5uYEUL35ARL7NzL8ZOxebzs5H4tXuWrBhALw6O33Tfg3TmTmwR2JUpv
7QIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAvafhk7Bdb3F+5B9w7YXv
chrNzl09QkZc27NLxL0ViRitGQhX9KC/xVg+XkBGI8XfioAwYkJ3jYgwmci5gJOL
ofPyNXcFtvtzq2NZNuDZY26krrXLORhS1o8ue92RB2gM92Rc2heWVrsvLycNl2Qz
OUjUEGmWpSMo98xIsgkTZJ4aYxWVN86yqknOcHVpTmcr5SBRB90K9hTRtsaMD97O
FYVc7AA/TGwqFJOnXXzWczWtg7kUY2vqCHwsvKs3G/EIFKOIe1n37V94OcxHTySC
co9Kc6Y0bGFIwIruinH1WkFVt6TAzo+0ZdZy5Sq493AG9y1RZ5nYj5qUmc1PMmrD
gwIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAxWdxd7qeouSFbZ2Sldv3
apDrgAupOYiDRkO85C+qkZaezOzqW0EsOV0x7nG/smw++TRfHyGIK4gXCdg1JfNR
WYjqckRdnLYMzGdDk24VV5Bbrsgska0v0Oy1ucz3CYu+F22ais00OqK0MY0B96MI
/B/0pRSTAIyxvC6LjhHy8DYyPdqNF9EMikKfAfcn7ytsH1PoSSGVtrZqyNe5OLrW
yAw+FQsTg/VFJcYxPTQJ1ymwQmDCdKgApe3PVajyYswoIA7R0S8ujau0aAFEO3dU
GDEwjOnaHfwFlg3OKMFJTxc2sl/WEB8xtWuKl0Guf0VnzWJ6noxqf/DiaN1fuHG0
AwIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAqF+YJNHLHC6c25oTDgNg
liahUxWBPSkgght1/gJu5vBRDKWEn6i/RuKAFdTOsH+Hlvr5qWms7bBUHx78UMF+
FF1Nq9tb4jhFuqq4HWsBBjNnU6O0JhFTjKJU2nudmphXlpdLQfcKSIYMQe795GHL
izh8WsNTcTHNNBkjhi7y4c4RUqnJso0L6vrf0B3EB/9DDUJitrwfw+1/OrKOEVEP
624sEa802cHfb+BG9zKBXjFwzYCYF9gWey9yeA3UA7EYmPpqA1lqNv8m0r7YjZ4n
uGBDjs+AXaGtdqrW3IUtkUF2vWwNSRncbcXi3mNfzslrtPhsDVAFki4vDSw7yNht
2wIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAuKWRCTTgxPltfflWHdhu
2ITxWC/LTEl7OtatNWFhMFQZF2J5SN/45bjH6xIPTcDglTSl2/UMC1D/ugiq+j0z
dGSdE7xn3ZSzLTMCwgRkvXmd8aQgafBYbB7E6oAgus+6lRXZPwnMfZAe0yaJNHyt
1Wd8ZUlRY7BHSPPtmG1liVEzxoTb6urB6mK49r24+oC7xa65q5NSdlZWSTeaK4Xt
DVVDiwe+uubNTm59KnVAKgBMNd3qN942pH6fo/dBz++BzJVEG/qJewHUTGZAeIl+
CgqhSEbmEIgolsDgaKY99ZWa2FWJdo+ohYhmjc92TyB9kWw6yIwez+tlRUkssLGt
SwIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAt7XOTs6P2xB8v8/xWVdR
wVefphRDXSuv74RObtr0pwLTc7BytkcDw8r60BNPv9hGDpW2S1szxqS8x4EaOHP7
81qNpIUULlUdXxty1RvpSdfRb044kpwl7A/s4OEakkyJZF1ed+Qte1FqOFDDIZ+l
g+Co8FjOwWixoSyIlR22mEP7r6Y98GL5tnSohkVoGAgEipswWb6549mssjZmES+J
hB0axY6Dl/LlDYxN6jjUZwSIo7bw0GXGm9ScW2qTVaT1m2A9etpD6OIG+iQVLQqP
whVBs5q0o/EM4nBN88RBsF2OmfkcZPJ2NdX6o3qx+pCZ9NDgkHjGDZdnGEnM5Lu2
dwIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent(),
    """
-----BEGIN RSA PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAz/d5C5FpqlcF7NbUEvBN
fiDJWH0BF63PEwHPiX+cS6l+q4NqqYI167u1pGkZGJV1njgGYFTM08x2KO7/bk6o
CWcGuKWNM8Tp1+tv3XioNGVCnIpHmdUx5F9qcXlPtDx74wQk/+JZLQ/sLnLvHcV3
YTaz55fpyzVUHkgXusdVynSyAt3ywWWQRcjp3sspGa/udC0j6LCvrzqLACv3gMGA
Id0b6REzjSn03UzkwBIwSb8DszieeNhaCOK4M/TxPFNyrhQRYcAvhiZJu+tylqJs
VP+gaWFvElFeFkxcHvYXHdJPlJLjYeT51hm/pdll26yYLhpeBa0inHwSqv4D3jFZ
PQIDAQAB
-----END RSA PUBLIC KEY-----""".trimIndent()
)

private val WRITE_HKDF_SALT = byteArrayOf(
    0x9a.toByte(), 0x75.toByte(), 0x9c.toByte(), 0xf2.toByte(),
    0xc4.toByte(), 0xf7.toByte(), 0xca.toByte(), 0xff.toByte(),
    0x22.toByte(), 0x2c.toByte(), 0xb9.toByte(), 0x76.toByte(),
    0x9b.toByte(), 0x41.toByte(), 0xbc.toByte(), 0x96.toByte()
)
private val WRITE_INFO_A = "RFID-A\u0000".toByteArray(Charsets.US_ASCII)
private val WRITE_INFO_B = "RFID-B\u0000".toByteArray(Charsets.US_ASCII)

@Composable
private fun NoticeGuideDialog(
    onDismiss: () -> Unit,
    onGoToNotice: () -> Unit
) {
    com.m0h31h31.bamburfidreader.ui.components.AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            androidx.compose.material3.Text(
                text = androidx.compose.ui.res.stringResource(R.string.notice_guide_title)
            )
        },
        text = {
            androidx.compose.material3.Text(
                text = androidx.compose.ui.res.stringResource(R.string.notice_guide_message)
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onGoToNotice) {
                androidx.compose.material3.Text(
                    text = androidx.compose.ui.res.stringResource(R.string.notice_guide_go)
                )
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                androidx.compose.material3.Text(
                    text = androidx.compose.ui.res.stringResource(R.string.notice_guide_skip)
                )
            }
        }
    )
}

@Composable
private fun BoostReminderDialog(
    onDismiss: () -> Unit,
    onBoost: () -> Unit
) {
    com.m0h31h31.bamburfidreader.ui.components.AppDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.boost_reminder_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.boost_reminder_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text(stringResource(R.string.notice_guide_skip))
                    }
                    Button(onClick = onBoost) {
                        Text(stringResource(R.string.boost_action_go))
                    }
                }
            }
        }
    }
}

@Composable
private fun UserAgreementDialog(
    onDecline: () -> Unit,
    onAccept: () -> Unit
) {
    com.m0h31h31.bamburfidreader.ui.components.AppDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.user_agreement_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.user_agreement_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SelectionContainer {
                    Text(
                        text = stringResource(R.string.user_agreement_content),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                ) {
                    OutlinedButton(onClick = onDecline) {
                        Text(text = stringResource(R.string.user_agreement_decline))
                    }
                    Button(onClick = onAccept) {
                        Text(text = stringResource(R.string.user_agreement_accept))
                    }
                }
            }
        }
    }
}

private data class WriteResumePoint(
    val sector: Int,
    val blockOffset: Int
)

private enum class WritePrecheckAction {
    START_FROM_BEGINNING,
    RESUME_FROM_POINT,
    ALREADY_MATCHED,
    BLOCKED_CONFLICT,
    BLOCKED_UNREADABLE
}

private data class WritePrecheckResult(
    val action: WritePrecheckAction,
    val resumePoint: WriteResumePoint = WriteResumePoint(0, 0),
    val message: String = ""
)

private data class SelfTagPackageExport(
    val sourceDir: File,
    val files: List<File>,
    val zipName: String
)

class MainActivity : ComponentActivity() {
    private var appLanguage by mutableStateOf(AppLanguage.SYSTEM)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLanguage())
    }

    private fun setLanguage(language: AppLanguage) {
        if (language == appLanguage) return
        if (musicLinkResolution != null || readingInProgress.get() || hasPendingNfcWriteOrMaintenanceTask()) {
            miscStatusMessage = uiString(R.string.write_finish_current_task_first)
            return
        }
        changeLanguage(language)
        appLanguage = language
    }

    private enum class FeedbackTone {
        SUCCESS,
        FAILURE
    }

    private var preferNfcForegroundDispatch by mutableStateOf(false)
    private var discoveryStatus = NfcDiscoveryStatus.READY
    @Volatile private var nfcResumed = false
    private var refreshAfterTag = false
    private var pendingIntentTag: Tag? = null
    private var uiState by mutableStateOf(NfcUiState(status = ""))
    private var filamentDbHelper: FilamentDbHelper? = null
    private var voiceEnabled by mutableStateOf(false)
    private var uiStyle by mutableStateOf(DEFAULT_APP_UI_STYLE)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var colorPalette by mutableStateOf(ColorPalette.OCEAN)
    private var bambuTagEnabled by mutableStateOf(true) // 控制拓竹RFID页面显示
    private var crealityEnabled by mutableStateOf(false) // 控制创想三维RFID页面显示
    private var snapmakerTagEnabled by mutableStateOf(false) // 控制快造复制页面显示
    private var cloudConnectEnabled by mutableStateOf(true) // 控制拓竹云连接页面显示
    private var costEnabled by mutableStateOf(true) // 控制费用/报价页面显示
    private var ndefWriteEnabled by mutableStateOf(true)
    private var uiScale by mutableStateOf(1f) // 全局界面缩放比例
    private var snapmakerShareTagItems by mutableStateOf<List<SnapmakerShareTagItem>>(emptyList())
    private var snapmakerShareLoading by mutableStateOf(false)
    private var snapmakerWriteStatusMessage by mutableStateOf("")
    private var pendingSnapmakerWriteItem by mutableStateOf<SnapmakerShareTagItem?>(null)
    private var crealityStatusMessage by mutableStateOf("")
    private var crealityLastTagData by mutableStateOf<CrealityTagData?>(null)
    private var pendingCrealityWrite by mutableStateOf<CrealityWritePending?>(null)
    private var currentActiveRoute by mutableStateOf("reader")
    private var readAllSectors by mutableStateOf(false) // 控制是否读取全部扇区，默认关闭
    private var saveKeysToFile by mutableStateOf(false) // 控制是否额外导出秘钥文件
    private var forceOverwriteImport by mutableStateOf(false) // 控制导入标签包时是否覆盖同UID文件
    private var formatTagDebugEnabled by mutableStateOf(false) // 控制格式化标签调试弹窗
    private var inventoryEnabled by mutableStateOf(false) // 控制库存和数据页面显示
    private var autoDetectBrand by mutableStateOf(false)  // 自动识别RFID品牌并跳转
    private var globalNfcListenerEnabled by mutableStateOf(true) // 控制非识别页普通贴卡是否触发读卡
    private var autoShareTag by mutableStateOf(true)     // 读取完整数据后自动上传到共享服务器
    private var hideCopiedTags by mutableStateOf(true)   // 隐藏已复制标签
    private var dualTagMode by mutableStateOf(false)      // 双标签模式：复制2次才隐藏
    private var tagViewMode by mutableStateOf("category")     // 复制页视图：list/category
    private var readerBrand by mutableStateOf(ReaderBrand.BAMBU)   // 识别页品牌选择
    private var readerSnapmakerTagData by mutableStateOf<SnapmakerTagData?>(null)
    private var readerCrealityTagData by mutableStateOf<CrealityTagData?>(null)
    private var readerCrealityMaterial by mutableStateOf<CrealityMaterial?>(null)
    private var readerBrandStatus by mutableStateOf("")
    private var tts: TextToSpeech? = null
    private var ttsReady by mutableStateOf(false)
    private var ttsLocale by mutableStateOf<Locale?>(null)
    private var lastSpokenKey: String? = null
    private var shouldNavigateToReader by mutableStateOf(false)
    private var shouldNavigateToTag by mutableStateOf(false)
    private var shouldNavigateToMisc by mutableStateOf(false)
    private var shouldScrollToNotice by mutableStateOf(false)
    private var tagPreselectedFileName by mutableStateOf<String?>(null)
    // 原始读卡临时缓存：readTag 仅负责写入；解析函数从此读取。
    private var latestRawTagData: RawTagReadData? = null
    private var latestSnapmakerRawData: RawTagReadData? = null
    private var shareTagItems by mutableStateOf<List<ShareTagItem>>(emptyList())
    private var writeStatusMessage by mutableStateOf("")
    private var pendingWriteItem by mutableStateOf<ShareTagItem?>(null)
    private var pendingVerifyItem by mutableStateOf<ShareTagItem?>(null)
    private var pendingCModifyItem by mutableStateOf<ShareTagItem?>(null)
    private var cModifyRecoveryInfo by mutableStateOf<CModifyRecoveryInfo?>(null)
    private var pendingClearFuid by mutableStateOf(false)
    private var pendingCuidTest by mutableStateOf(false)
    private var pendingNfcCompatibilityTest by mutableStateOf<PendingNfcCompatibilityTest?>(null)
    private data class PendingNdefWrite(val type: NdefWriteType, val message: NdefMessage)

    private var pendingNdefWriteRequest by mutableStateOf<PendingNdefWrite?>(null)
    private var musicLinkResolution by mutableStateOf<Job?>(null)
    private val ndefWriteLock = Any()
    private var ndefWriteStarted = false
    private var shareLoading by mutableStateOf(false)
    private var shareRefreshStatusMessage by mutableStateOf("")
    private var shareRefreshStatusClearJob: Job? = null
    private var miscStatusMessage by mutableStateOf("")
    private var nfcCompatibilityConfig by mutableStateOf(NfcCompatibilityConfig.default())
    private var nfcCompatibilityStatusMessage by mutableStateOf("")
    private var lastWrittenSourceUidHex = ""
    private var anomalyUids by mutableStateOf<Map<String, Int>>(emptyMap())
    private var selectedTagUid: String? = null
    private var copyCountRequest: Job? = null
    private var selectedTagCopyCount by mutableStateOf<Int?>(null)
    private var pendingUpdateInfo by mutableStateOf<UpdateInfo?>(null)
    private var isDownloadingUpdate by mutableStateOf(false)
    private var updateDownloadProgress by mutableStateOf(0)
    private var writeToolStatusMessage by mutableStateOf("")
    private var selfTagCount by mutableStateOf(0)
    private var debugInfoDialog: android.app.AlertDialog? = null
    private val debugInfoBuffer = StringBuilder()
    private val debugInfoLock = Any()
    // 防止 readerCallback 并发触发导致 "Close other technology first!"。
    private val readingInProgress = AtomicBoolean(false)
    // 防止共享目录重复并发扫描。
    private var shareLoadJob: Job? = null
    private var shareReloadRequested = false
    private var snapmakerLoadJob: Job? = null
    private var toneGenerator: ToneGenerator? = null
    private var storageJob: Job? = null
    private val inventoryWrites = Dispatchers.IO.limitedParallelism(1)
    private val importTagPackageLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) {
                miscStatusMessage = uiString(R.string.misc_select_tag_package_canceled)
                return@registerForActivityResult
            }
            miscStatusMessage = uiString(R.string.misc_importing_tag_package)
            lifecycleScope.launch(Dispatchers.IO) {
                val message = importTagPackageFromZipUri(uri, snapmaker = false)
                withContext(Dispatchers.Main) { miscStatusMessage = message }
            }
        }
    private val importSnapmakerTagPackageLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) {
                miscStatusMessage = uiString(R.string.misc_select_tag_package_canceled)
                return@registerForActivityResult
            }
            miscStatusMessage = uiString(R.string.misc_importing_tag_package)
            lifecycleScope.launch(Dispatchers.IO) {
                val message = importTagPackageFromZipUri(uri, snapmaker = true)
                withContext(Dispatchers.Main) { miscStatusMessage = message }
            }
        }
    private val exportDatabaseLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) runStorageTask { backupDatabase(uri) }
        }
    private val importDatabaseLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) {
                miscStatusMessage = uiString(R.string.db_import_canceled)
                return@registerForActivityResult
            }
            runStorageTask {
                importDatabaseFromUri(uri)
            }
        }
    private val exportTagPackageLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument(SHARE_IMPORT_ZIP_MIME)) { uri: Uri? ->
            if (uri == null) {
                miscStatusMessage = uiString(R.string.misc_export_tag_canceled)
                return@registerForActivityResult
            }
            lifecycleScope.launch(Dispatchers.IO) {
                val result = exportSelfTagPackageToUri(uri)
                withContext(Dispatchers.Main) {
                    miscStatusMessage = result
                }
            }
        }

    private fun resetDebugInfoDialog(title: String = getString(R.string.debug_info_title)) {
        synchronized(debugInfoLock) {
            debugInfoBuffer.clear()
        }
        if (!formatTagDebugEnabled) {
            runOnUiThread {
                try {
                    debugInfoDialog?.dismiss()
                } catch (_: Exception) {
                }
                debugInfoDialog = null
            }
            return
        }
        runOnUiThread {
            try {
                debugInfoDialog?.dismiss()
            } catch (_: Exception) {
            }
            debugInfoDialog = android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage("")
                .setPositiveButton(getString(R.string.action_close), null)
                .create().also { it.show() }
        }
    }

    private fun appendDebugInfoDialog(message: String) {
        if (!formatTagDebugEnabled) return
        val text = synchronized(debugInfoLock) {
            if (debugInfoBuffer.isNotEmpty()) {
                debugInfoBuffer.insert(0, '\n')
            }
            debugInfoBuffer.insert(0, message)
            debugInfoBuffer.toString()
        }
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            val dialog = debugInfoDialog
            if (dialog == null || !dialog.isShowing) {
                debugInfoDialog = android.app.AlertDialog.Builder(this)
                    .setTitle(getString(R.string.debug_info_title))
                    .setMessage(text)
                    .setPositiveButton(getString(R.string.action_close), null)
                    .create().also { it.show() }
            } else {
                dialog.setMessage(text)
            }
        }
    }

    private val nfcDiagnostics = NfcDiagnosticController(this, ::nfcCompatibilityModeLabel)

    private val readerCallback = NfcAdapter.ReaderCallback { tag ->
        receiveNfcTag(tag, NfcDelivery.READER)
    }

    private fun receiveNfcTag(tag: Tag, source: NfcDelivery) {
        // 在投递 IO 任务前抢占，避免系统分发与 ReaderMode 重复排队处理同一张卡。
        if (!nfcResumed || !readingInProgress.compareAndSet(false, true)) return
        val dialog = nfcDiagnostics.state
        lifecycleScope.launch {
            if (dialog != null) {
                // 诊断弹窗独占本次贴卡。取消、显示结果时也不能落入普通识别或自动共享。
                if (nfcDiagnostics.state === dialog) {
                    nfcDiagnostics.read(tag, source) { sample, uid, config ->
                        testNfcCompatibilityMode(sample, uid, config, includeWrite = false)
                    }
                }
            } else {
                withContext(Dispatchers.IO) { processNfcTag(tag) }
            }
        }.invokeOnCompletion {
            // 包括任务尚未调度就随 Activity 取消的情况。先提交本次结果，再接受下一次贴卡。
            runOnUiThread {
                readingInProgress.set(false)
                if (refreshAfterTag) refreshNfcReaderMode(preserveResult = true)
            }
        }
    }

    private fun processNfcTag(tag: Tag) {
        logEvent("收到NFC标签回调")
        try {
            runOnUiThread {
                if (pendingWriteItem != null) {
                    writeStatusMessage = uiString(R.string.copy_write_in_progress)
                } else if (pendingVerifyItem != null) {
                    writeStatusMessage = uiString(R.string.copy_verify_in_progress)
                } else if (pendingCModifyItem != null) {
                    writeStatusMessage = uiString(R.string.tag_c_modify_in_progress)
                } else if (pendingClearFuid) {
                    miscStatusMessage = uiString(R.string.misc_status_formatting)
                } else if (pendingCuidTest) {
                    miscStatusMessage = uiString(R.string.misc_status_testing)
                } else if (pendingNfcCompatibilityTest != null) {
                    val message = uiString(R.string.nfc_compat_test_running)
                    nfcCompatibilityStatusMessage = message
                    miscStatusMessage = message
                } else if (pendingSnapmakerWriteItem != null) {
                    snapmakerWriteStatusMessage = uiString(R.string.snapmaker_write_in_progress_status)
                } else if (pendingCrealityWrite != null) {
                    crealityStatusMessage = uiString(R.string.creality_write_in_progress)
                }
            }
            if (pendingWriteItem != null) {
                val targetItem = pendingWriteItem
                val writeResult = if (targetItem != null) {
                    writeTagFromDump(tag, targetItem) { status ->
                        runOnUiThread { writeStatusMessage = status }
                    }
                } else {
                    NfcTaskResult(false, uiString(R.string.copy_write_task_empty))
                }
                if (writeResult.success) {
                    targetItem?.sourceUid?.let { rememberLastWrittenSourceUid(it) }
                    // 写入成功后自动校验（无需重复贴卡）
                    runOnUiThread { writeStatusMessage = uiString(R.string.copy_write_done_verifying) }
                    val verifyResult = if (targetItem != null) {
                        verifyTagAgainstDump(tag, targetItem)
                    } else NfcTaskResult(false, uiString(R.string.copy_verify_task_empty))
                    runOnUiThread {
                        if (verifyResult.success) {
                            playFeedbackTone(FeedbackTone.SUCCESS)
                            if (targetItem != null && targetItem.dbId > 0) {
                                filamentDbHelper?.writableDatabase?.let { db ->
                                    filamentDbHelper!!.incrementShareTagCopyCount(db, targetItem.dbId)
                                    filamentDbHelper!!.setShareTagVerified(db, targetItem.dbId, true)
                                }
                                shareTagItems = shareTagItems.map { si ->
                                    if (si.dbId == targetItem.dbId) si.copy(copyCount = si.copyCount + 1, verified = true) else si
                                }
                            }
                            pendingWriteItem = null
                            writeStatusMessage = uiString(R.string.copy_write_verify_success)
                            // 上报 UID 复制事件到后端，并刷新显示的复制人数
                            if (targetItem != null) {
                                val copiedUid = targetItem.sourceUid
                                lifecycleScope.launch(Dispatchers.IO) {
                                    val count = com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.reportUidCopy(applicationContext, copiedUid)
                                    withContext(Dispatchers.Main) {
                                        if (count != null && copiedUid == selectedTagUid) {
                                            copyCountRequest?.cancel()
                                            selectedTagCopyCount = count
                                        }
                                    }
                                }
                            }
                        } else {
                            // 校验失败但写入成功：递增次数，保留 pendingVerifyItem 供手动重试
                            playFeedbackTone(FeedbackTone.FAILURE)
                            if (targetItem != null && targetItem.dbId > 0) {
                                filamentDbHelper?.writableDatabase?.let { db ->
                                    filamentDbHelper!!.incrementShareTagCopyCount(db, targetItem.dbId)
                                }
                                shareTagItems = shareTagItems.map { si ->
                                    if (si.dbId == targetItem.dbId) si.copy(copyCount = si.copyCount + 1) else si
                                }
                            }
                            pendingWriteItem = null
                            pendingVerifyItem = targetItem
                            writeStatusMessage = uiString(R.string.write_success_verify_failed_format, verifyResult.message)
                            // 写入成功（即使校验失败）也上报复制事件
                            if (targetItem != null) {
                                val copiedUid = targetItem.sourceUid
                                lifecycleScope.launch(Dispatchers.IO) {
                                    val count = com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.reportUidCopy(applicationContext, copiedUid)
                                    withContext(Dispatchers.Main) {
                                        if (count != null && copiedUid == selectedTagUid) {
                                            copyCountRequest?.cancel()
                                            selectedTagCopyCount = count
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    runOnUiThread {
                        writeStatusMessage = writeResult.message
                        playFeedbackTone(FeedbackTone.FAILURE)
                    }
                }
            } else if (pendingVerifyItem != null) {
                val targetItem = pendingVerifyItem
                val result = if (targetItem != null) {
                    verifyTagAgainstDump(tag, targetItem)
                } else {
                    NfcTaskResult(false, uiString(R.string.copy_verify_task_empty))
                }
                runOnUiThread {
                    writeStatusMessage = result.message
                    if (result.success) {
                        playFeedbackTone(FeedbackTone.SUCCESS)
                        // 校验成功：标记已校验
                        if (targetItem != null && targetItem.dbId > 0) {
                            filamentDbHelper?.writableDatabase?.let { db ->
                                filamentDbHelper!!.setShareTagVerified(db, targetItem.dbId, true)
                            }
                            shareTagItems = shareTagItems.map { si ->
                                if (si.dbId == targetItem.dbId) si.copy(verified = true) else si
                            }
                        }
                        pendingVerifyItem = null
                    } else {
                        playFeedbackTone(FeedbackTone.FAILURE)
                    }
                }
            } else if (pendingCModifyItem != null) {
                val targetItem = pendingCModifyItem
                val result = if (targetItem != null) {
                    writeCModifyTag(tag, targetItem) { status ->
                        runOnUiThread { writeStatusMessage = status }
                    }
                } else {
                    NfcTaskResult(false, uiString(R.string.cmodify_task_empty))
                }
                runOnUiThread {
                    writeStatusMessage = result.message
                    if (result.success) {
                        playFeedbackTone(FeedbackTone.SUCCESS)
                        pendingCModifyItem = null
                    } else {
                        playFeedbackTone(FeedbackTone.FAILURE)
                    }
                }
            } else if (pendingNdefWriteRequest != null) {
                val request = synchronized(ndefWriteLock) {
                    if (ndefWriteStarted) return
                    pendingNdefWriteRequest?.also { ndefWriteStarted = true }
                } ?: return
                runOnUiThread { writeToolStatusMessage = uiString(R.string.copy_ndef_in_progress) }
                val result = try {
                    writeNdefData(tag, request)
                } catch (e: Exception) {
                    if (MifareClassicSession.isStaleTagException(e)) {
                        uiString(R.string.bambu_nfc_retap_format, failureReason(e))
                    } else {
                        uiString(R.string.ndef_write_failed_format, failureReason(e))
                    }
                }
                runOnUiThread {
                    synchronized(ndefWriteLock) {
                        pendingNdefWriteRequest = null
                        ndefWriteStarted = false
                    }
                    writeToolStatusMessage = result
                    refreshReaderModeForNdefWrite()
                    val success = result == uiString(R.string.ndef_write_standard_success) ||
                        result == uiString(R.string.ndef_write_m1_success)
                    if (success) {
                        playFeedbackTone(FeedbackTone.SUCCESS)
                    } else {
                        playFeedbackTone(FeedbackTone.FAILURE)
                    }
                }
            } else if (pendingClearFuid) {
                val result = clearFuidAndResetTag(tag) { status ->
                    runOnUiThread {
                        miscStatusMessage = status
                    }
                }
                runOnUiThread {
                    miscStatusMessage = result.message
                    if (result.success) {
                        playFeedbackTone(FeedbackTone.SUCCESS)
                        // 格式化成功：重置对应 share_tags 记录的复制次数和校验标记
                        val trayUid = uiState.trayUidHex
                        if (trayUid.isNotBlank()) {
                            filamentDbHelper?.writableDatabase?.let { db ->
                                filamentDbHelper!!.resetShareTagByTrayUid(db, trayUid)
                            }
                            shareTagItems = shareTagItems.map { si ->
                                if (si.trayUid == trayUid) si.copy(copyCount = 0, verified = false) else si
                            }
                        }
                    } else {
                        playFeedbackTone(FeedbackTone.FAILURE)
                    }
                    pendingClearFuid = false
                }
            } else if (pendingCuidTest) {
                val result = testCuidCard(tag) { status ->
                    runOnUiThread { miscStatusMessage = status }
                }
                runOnUiThread {
                    miscStatusMessage = result
                    if (result == uiString(R.string.misc_cuid_available)) {
                        playFeedbackTone(FeedbackTone.SUCCESS)
                    } else {
                        playFeedbackTone(FeedbackTone.FAILURE)
                    }
                    pendingCuidTest = false
                }
            } else if (pendingNfcCompatibilityTest != null) {
                val testKind = pendingNfcCompatibilityTest ?: return
                val outcome = runNfcCompatibilityTest(
                    tag = tag,
                    includeWrite = testKind == PendingNfcCompatibilityTest.WRITE_VERIFY
                ) { status ->
                    runOnUiThread {
                        if (pendingNfcCompatibilityTest != testKind) return@runOnUiThread
                        nfcCompatibilityStatusMessage = status
                        miscStatusMessage = status
                    }
                }
                runOnUiThread {
                    if (pendingNfcCompatibilityTest != testKind) return@runOnUiThread
                    outcome.recommended?.let {
                        nfcCompatibilityConfig = NfcCompatibilityPreferences.saveMode(this, it)
                        refreshNfcReaderMode()
                    }
                    nfcCompatibilityStatusMessage = outcome.message
                    miscStatusMessage = outcome.message
                    playFeedbackTone(if (outcome.recommended != null) FeedbackTone.SUCCESS else FeedbackTone.FAILURE)
                    pendingNfcCompatibilityTest = null
                }
                return
            } else if (pendingSnapmakerWriteItem != null) {
                val targetItem = pendingSnapmakerWriteItem ?: return
                val writeResult = writeSnapmakerTagFromDump(tag, targetItem) { status ->
                    runOnUiThread { snapmakerWriteStatusMessage = status }
                }
                runOnUiThread {
                    if (writeResult == uiString(R.string.snapmaker_write_success)) {
                        playFeedbackTone(FeedbackTone.SUCCESS)
                        if (targetItem.dbId > 0) {
                            filamentDbHelper?.writableDatabase?.let { db ->
                                filamentDbHelper!!.incrementSnapmakerShareTagCopyCount(db, targetItem.dbId)
                            }
                            snapmakerShareTagItems = snapmakerShareTagItems.map { si ->
                                if (si.dbId == targetItem.dbId) si.copy(copyCount = si.copyCount + 1) else si
                            }
                        }
                        pendingSnapmakerWriteItem = null
                        snapmakerWriteStatusMessage = uiString(R.string.snapmaker_write_success)
                    } else {
                        playFeedbackTone(FeedbackTone.FAILURE)
                        snapmakerWriteStatusMessage = writeResult
                    }
                }
            } else if (pendingCrealityWrite != null) {
                val target = pendingCrealityWrite ?: return
                val result = writeCrealityTag(tag, target)
                runOnUiThread {
                    crealityStatusMessage = result
                    if (result == uiString(R.string.creality_write_success)) {
                        playFeedbackTone(FeedbackTone.SUCCESS)
                        pendingCrealityWrite = null
                    } else {
                        playFeedbackTone(FeedbackTone.FAILURE)
                    }
                }
            } else if (!shouldHandlePassiveNfcRead(globalNfcListenerEnabled, currentActiveRoute)) {
                logEvent("普通NFC读卡被忽略：全局监听关闭，当前页面=$currentActiveRoute")
                return
            } else if (crealityEnabled && currentActiveRoute == "creality") {
                // On the Creality screen: only attempt Creality read, stay on current screen
                val crealityResult = readCrealityTag(tag)
                runOnUiThread {
                    if (crealityResult != null) {
                        crealityLastTagData = crealityResult
                        crealityStatusMessage = uiString(R.string.creality_read_success)
                        playFeedbackTone(FeedbackTone.SUCCESS)
                    } else {
                        crealityStatusMessage = uiString(R.string.creality_read_failed)
                        playFeedbackTone(FeedbackTone.FAILURE)
                    }
                }
            } else {
                // 自动品牌检测：派生秘钥认证sector0，切换品牌后读取
                if (autoDetectBrand) {
                    val detected = detectBrandBySector0(tag)
                    if (detected != null && detected != readerBrand) {
                        runOnUiThread {
                            readerBrand = detected
                            readerBrandStatus = if (detected == ReaderBrand.BAMBU) "" else uiString(R.string.status_waiting_tag)
                        }
                        Thread.sleep(100)
                    }
                }
                when (readerBrand) {
                    ReaderBrand.BAMBU -> {
                        val result = readTag(tag)
                        runOnUiThread {
                            uiState = result
                            shouldNavigateToReader = true
                            maybeSpeakResult(result)
                            // 识别页读卡提示音：读到数据（成功/部分）播成功音，否则播失败音。
                            val readOk = result.status == uiString(R.string.status_read_success) ||
                                result.status == uiString(R.string.status_read_partial)
                            playFeedbackTone(if (readOk) FeedbackTone.SUCCESS else FeedbackTone.FAILURE)
                        }
                        val rawSnapshot = latestRawTagData
                        if (autoShareTag && rawSnapshot != null &&
                            com.m0h31h31.bamburfidreader.utils.TagShareUploader.isComplete(rawSnapshot)
                        ) {
                            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                com.m0h31h31.bamburfidreader.utils.TagShareUploader.uploadRawTag(
                                    applicationContext, "bambu", rawSnapshot
                                )
                            }
                        }
                    }
                    ReaderBrand.CREALITY -> {
                        val result = readCrealityTag(tag)
                        val material = result?.let {
                            filamentDbHelper?.getCrealityMaterialById(
                                filamentDbHelper!!.readableDatabase, it.materialId
                            )
                        }
                        runOnUiThread {
                            if (result != null) {
                                readerCrealityTagData = result
                                readerCrealityMaterial = material
                                readerBrandStatus = uiString(R.string.status_read_success)
                                playFeedbackTone(FeedbackTone.SUCCESS)
                            } else {
                                readerBrandStatus = uiString(R.string.status_read_failed)
                                playFeedbackTone(FeedbackTone.FAILURE)
                            }
                        }
                    }
                    ReaderBrand.SNAPMAKER -> {
                        val result = readSnapmakerTag(tag)
                        runOnUiThread {
                            if (result != null) {
                                readerSnapmakerTagData = result
                                readerBrandStatus = uiString(R.string.status_read_success)
                                playFeedbackTone(FeedbackTone.SUCCESS)
                            } else {
                                readerBrandStatus = uiString(R.string.status_read_failed)
                                playFeedbackTone(FeedbackTone.FAILURE)
                            }
                        }
                        val snapRaw = latestSnapmakerRawData
                        if (autoShareTag && snapRaw != null &&
                            com.m0h31h31.bamburfidreader.utils.TagShareUploader.isComplete(snapRaw)
                        ) {
                            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                com.m0h31h31.bamburfidreader.utils.TagShareUploader.uploadRawTag(
                                    applicationContext, "snapmaker", snapRaw
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val stale = MifareClassicSession.isStaleTagException(e)
            logEvent("NFC 操作中断: ${MifareClassicSession.classifyError(e)}")
            runOnUiThread {
                val message = uiString(if (stale) R.string.status_nfc_retap else R.string.status_nfc_service_unavailable)
                when {
                    pendingWriteItem != null || pendingVerifyItem != null || pendingCModifyItem != null -> {
                        writeStatusMessage = message
                        pendingWriteItem = null
                        pendingVerifyItem = null
                        pendingCModifyItem = null
                    }
                    pendingNdefWriteRequest != null -> {
                        writeToolStatusMessage = message
                        synchronized(ndefWriteLock) {
                            pendingNdefWriteRequest = null
                            ndefWriteStarted = false
                        }
                        refreshReaderModeForNdefWrite()
                    }
                    pendingClearFuid || pendingCuidTest -> {
                        miscStatusMessage = message
                        pendingClearFuid = false
                        pendingCuidTest = false
                    }
                    pendingNfcCompatibilityTest != null -> {
                        miscStatusMessage = message
                        nfcCompatibilityStatusMessage = message
                        pendingNfcCompatibilityTest = null
                    }
                    pendingSnapmakerWriteItem != null -> {
                        snapmakerWriteStatusMessage = message
                        pendingSnapmakerWriteItem = null
                    }
                    pendingCrealityWrite != null -> {
                        crealityStatusMessage = message
                        pendingCrealityWrite = null
                    }
                    else -> {
                        uiState = NfcUiState(status = message, error = message)
                        readerBrandStatus = message
                        if (currentActiveRoute == "creality") crealityStatusMessage = message
                    }
                }
                playFeedbackTone(FeedbackTone.FAILURE)
            }
        }
    }

    /**
     * 检查并更新配置文件
     */
    private fun checkAndUpdateConfig() {
        lifecycleScope.launch {
            ConfigManager.checkAndUpdateConfig(this@MainActivity) { message, updateAction ->
                if (!isFinishing && !isDestroyed) {
                    android.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle(R.string.config_update_title)
                        .setMessage(message)
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_got_it) { _, _ ->
                            lifecycleScope.launch {
                                val result = try {
                                    withContext(Dispatchers.IO) { updateAction() }
                                    refreshShareTagItemsAsync()
                                    R.string.config_update_success
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    logDebug("Catalog update failed: ${e.message}")
                                    R.string.config_update_failed
                                }
                                if (!isFinishing && !isDestroyed) {
                                    android.app.AlertDialog.Builder(this@MainActivity)
                                        .setTitle(R.string.config_update_result_title)
                                        .setMessage(result)
                                        .setPositiveButton(R.string.action_got_it, null)
                                        .show()
                                }
                            }
                        }.show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appLanguage = selectedLanguage()
        // Keep non-Compose formatters and catalog lookups in sync on pre-Android 13 devices.
        if (Build.VERSION.SDK_INT < 33) {
            Locale.setDefault(resources.configuration.locales[0])
        }
        enableEdgeToEdge()
        val uiPrefs = getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)
        if (BuildConfig.VERSION_CODE == FORCE_MINIMAL_UI_STYLE_VERSION_CODE &&
            uiPrefs.getInt(KEY_UI_STYLE_FORCED_VERSION_CODE, 0) != FORCE_MINIMAL_UI_STYLE_VERSION_CODE
        ) {
            uiPrefs.edit()
                .putString(KEY_UI_STYLE, AppUiStyle.MODERN_WORKBENCH.name)
                .putInt(KEY_UI_STYLE_FORCED_VERSION_CODE, FORCE_MINIMAL_UI_STYLE_VERSION_CODE)
                .apply()
        }
        voiceEnabled = uiPrefs.getBoolean(KEY_VOICE_ENABLED, false)
        bambuTagEnabled = uiPrefs.getBoolean(KEY_BAMBU_TAG_ENABLED, true)
        crealityEnabled = uiPrefs.getBoolean(KEY_CREALITY_ENABLED, false)
        snapmakerTagEnabled = uiPrefs.getBoolean(KEY_SNAPMAKER_TAG_ENABLED, false)
        cloudConnectEnabled = uiPrefs.getBoolean(KEY_CLOUD_CONNECT_ENABLED, true)
        costEnabled = uiPrefs.getBoolean(KEY_COST_ENABLED, true)
        ndefWriteEnabled = uiPrefs.getBoolean(KEY_NDEF_WRITE_ENABLED, true)
        uiScale = uiPrefs.getFloat(KEY_UI_SCALE, 1f)
        inventoryEnabled = uiPrefs.getBoolean(KEY_INVENTORY_ENABLED, true)
        autoDetectBrand = uiPrefs.getBoolean(KEY_AUTO_DETECT_BRAND, false)
        globalNfcListenerEnabled = uiPrefs.getBoolean(KEY_GLOBAL_NFC_LISTENER, true)
        autoShareTag = uiPrefs.getBoolean(KEY_AUTO_SHARE_TAG, true)
        hideCopiedTags = uiPrefs.getBoolean(KEY_HIDE_COPIED_TAGS, true)
        dualTagMode = uiPrefs.getBoolean(KEY_DUAL_TAG_MODE, false)
        tagViewMode = uiPrefs.getString(KEY_TAG_VIEW_MODE, "category") ?: "category"
        nfcCompatibilityConfig = NfcCompatibilityPreferences.load(this)
        preferNfcForegroundDispatch = NfcCompatibilityPreferences.prefersForegroundDispatch(this)
        lastWrittenSourceUidHex = uiPrefs.getString(KEY_LAST_WRITTEN_SOURCE_UID, "").orEmpty()
        uiStyle = runCatching {
            AppUiStyle.valueOf(uiPrefs.getString(KEY_UI_STYLE, DEFAULT_APP_UI_STYLE.name).orEmpty())
        }.getOrDefault(DEFAULT_APP_UI_STYLE)
        themeMode = runCatching {
            ThemeMode.valueOf(uiPrefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name).orEmpty())
        }.getOrDefault(ThemeMode.SYSTEM)
        colorPalette = runCatching {
            ColorPalette.valueOf(uiPrefs.getString(KEY_COLOR_PALETTE, ColorPalette.OCEAN.name).orEmpty())
        }.getOrDefault(ColorPalette.OCEAN)
        var showUserAgreement by mutableStateOf(
            uiPrefs.getInt(KEY_USER_AGREEMENT_VERSION, 0) < CURRENT_USER_AGREEMENT_VERSION
        )
        val lastBoostRemind = uiPrefs.getLong(KEY_BOOST_REMIND_LAST_MS, 0L)
        var showBoostReminder by mutableStateOf(
            !showUserAgreement &&
            System.currentTimeMillis() - lastBoostRemind >= BOOST_REMIND_INTERVAL_MS
        )
        val noticeGuideShown = uiPrefs.getBoolean(KEY_NOTICE_GUIDE_SHOWN, false)
        var showNoticeGuide by mutableStateOf(false)
        LogCollector.init(this)
        filamentDbHelper = FilamentDbHelper(this)
        // 数据库同步和文件统计放到后台线程，避免阻塞首帧
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                filamentDbHelper?.let { syncCrealityMaterialDatabase(this@MainActivity, it) }
                CatalogNames.loadIfNeeded(this@MainActivity)
            } catch (e: Exception) {
                logDebug("Catalog initialization failed: ${e.message}")
                withContext(Dispatchers.Main) { miscStatusMessage = uiString(R.string.config_update_failed) }
            }
            refreshSelfTagCount()
        }
        syncAnomalyUidsAsync()
        ensureShareDirectory()
        preloadShareTagItemsInBackground()
        if (voiceEnabled) {
            initTts()
        }
        uiState = NfcUiState(status = uiString(R.string.status_waiting_tag))
        logEvent("应用启动")
        logDeviceInfo()
        lifecycleScope.launch(Dispatchers.IO) {
            AnalyticsReporter.reportInstallAndLaunch(this@MainActivity)
        }
        
        // 检查并更新配置文件
        checkAndUpdateConfig()

        // 检查在线更新
        checkForUpdateAsync()

        setContent {
            BambuRfidReaderTheme(themeMode = themeMode, uiStyle = uiStyle, colorPalette = colorPalette, uiScale = uiScale) {
                AppNavigation(
                    state = uiState,
                    voiceEnabled = voiceEnabled,
                    uiStyle = uiStyle,
                    readAllSectors = readAllSectors,
                    saveKeysToFile = saveKeysToFile,
                    formatTagDebugEnabled = formatTagDebugEnabled,
                    forceOverwriteImport = forceOverwriteImport,
                    nfcCompatibilityMode = nfcCompatibilityConfig.mode,
                    onNfcCompatibilityModeChange = { mode -> setNfcCompatibilityMode(mode) },
                    preferNfcForegroundDispatch = preferNfcForegroundDispatch,
                    onPreferNfcForegroundDispatchChange = ::setNfcDeliveryPreference,
                    onOpenNfcDiagnostics = {
                        if (canStartDiagnostic()) nfcDiagnostics.open()
                    },
                    nfcCompatibilityStatusMessage = nfcCompatibilityStatusMessage,
                    nfcCompatibilityTestInProgress = pendingNfcCompatibilityTest != null,
                    onStartNfcCompatibilityReadTest = { enqueueNfcCompatibilityTest(includeWrite = false) },
                    onStartNfcCompatibilityWriteTest = { enqueueNfcCompatibilityTest(includeWrite = true) },
                    onCancelNfcCompatibilityTest = { cancelNfcCompatibilityTest() },
                    ttsReady = ttsReady,
                    ttsLanguageReady = ttsLocale != null,
                    onVoiceEnabledChange = {
                        voiceEnabled = it
                        uiPrefs.edit().putBoolean(KEY_VOICE_ENABLED, it).apply()
                        if (!it) {
                            tts?.stop()
                        } else if (!ttsReady) {
                            initTts()
                        }
                    },
                    onUiStyleChange = {
                        uiStyle = it
                        uiPrefs.edit().putString(KEY_UI_STYLE, it.name).apply()
                    },
                    appLanguage = appLanguage,
                    onLanguageChange = ::setLanguage,
                    themeMode = themeMode,
                    onThemeModeChange = {
                        themeMode = it
                        uiPrefs.edit().putString(KEY_THEME_MODE, it.name).apply()
                    },
                    colorPalette = colorPalette,
                    onColorPaletteChange = {
                        colorPalette = it
                        uiPrefs.edit().putString(KEY_COLOR_PALETTE, it.name).apply()
                    },
                    onReadAllSectorsChange = {
                        readAllSectors = it
                    },
                    onSaveKeysToFileChange = {
                        saveKeysToFile = it
                    },
                    onFormatTagDebugEnabledChange = {
                        formatTagDebugEnabled = it
                        if (!it) {
                            try {
                                debugInfoDialog?.dismiss()
                            } catch (_: Exception) {
                            }
                            debugInfoDialog = null
                        }
                    },
                    onForceOverwriteImportChange = {
                        forceOverwriteImport = it
                    },
                    bambuTagEnabled = bambuTagEnabled,
                    onBambuTagEnabledChange = { enabled ->
                        bambuTagEnabled = enabled
                        uiPrefs.edit().putBoolean(KEY_BAMBU_TAG_ENABLED, enabled).apply()
                    },
                    crealityEnabled = crealityEnabled,
                    onCrealityEnabledChange = { enabled ->
                        crealityEnabled = enabled
                        uiPrefs.edit().putBoolean(KEY_CREALITY_ENABLED, enabled).apply()
                    },
                    snapmakerTagEnabled = snapmakerTagEnabled,
                    onSnapmakerTagEnabledChange = { enabled ->
                        snapmakerTagEnabled = enabled
                        uiPrefs.edit().putBoolean(KEY_SNAPMAKER_TAG_ENABLED, enabled).apply()
                    },
                    cloudConnectEnabled = cloudConnectEnabled,
                    onCloudConnectEnabledChange = { enabled ->
                        cloudConnectEnabled = enabled
                        uiPrefs.edit().putBoolean(KEY_CLOUD_CONNECT_ENABLED, enabled).apply()
                    },
                    costEnabled = costEnabled,
                    onCostEnabledChange = { enabled ->
                        costEnabled = enabled
                        uiPrefs.edit().putBoolean(KEY_COST_ENABLED, enabled).apply()
                    },
                    ndefWriteEnabled = ndefWriteEnabled,
                    onNdefWriteEnabledChange = { enabled ->
                        ndefWriteEnabled = enabled
                        uiPrefs.edit().putBoolean(KEY_NDEF_WRITE_ENABLED, enabled).apply()
                    },
                    uiScale = uiScale,
                    onUiScaleChange = { scale ->
                        uiScale = scale
                        uiPrefs.edit().putFloat(KEY_UI_SCALE, scale).apply()
                    },
                    snapmakerShareTagItems = snapmakerShareTagItems,
                    snapmakerShareLoading = snapmakerShareLoading,
                    snapmakerWriteStatusMessage = snapmakerWriteStatusMessage,
                    snapmakerWriteInProgress = pendingSnapmakerWriteItem != null,
                    onSnapmakerTagScreenEnter = { refreshSnapmakerShareTagItemsAsync() },
                    onStartWriteSnapmakerTag = { item -> enqueueSnapmakerWriteTask(item) },
                    onDeleteSnapmakerTagItem = { item -> deleteSnapmakerShareTagItem(item) },
                    onCancelSnapmakerWrite = {
                        pendingSnapmakerWriteItem = null
                        snapmakerWriteStatusMessage = ""
                    },
                    onSelectImportSnapmakerTagPackage = {
                        openSnapmakerTagPackagePicker()
                        val msg = uiString(R.string.misc_select_tag_package_prompt)
                        miscStatusMessage = msg
                        msg
                    },
                    crealityTagData = crealityLastTagData,
                    crealityStatusMessage = crealityStatusMessage,
                    crealityWriteInProgress = pendingCrealityWrite != null,
                    onCrealityPrepareWrite = { materialId, colorHex, weight ->
                        if (discoveryStatus.available) {
                            pendingCrealityWrite = CrealityWritePending(materialId, colorHex, weight)
                            crealityStatusMessage = uiString(R.string.creality_write_ready)
                        } else {
                            crealityStatusMessage = discoveryMessage()
                        }
                    },
                    onCrealityCancelWrite = {
                        pendingCrealityWrite = null
                        crealityStatusMessage = ""
                    },
                    onCrealityClearTagData = {
                        crealityLastTagData = null
                    },
                    onActiveRouteChange = { route ->
                        currentActiveRoute = route
                        if (route != NDEF_WRITE_ROUTE) cancelPendingNdefWrite()
                    },
                    readerBrand = readerBrand,
                    onReaderBrandChange = { brand ->
                        readerBrand = brand
                        readerBrandStatus = if (brand == ReaderBrand.BAMBU) "" else discoveryMessage()
                        readerCrealityTagData = null
                        readerCrealityMaterial = null
                        readerSnapmakerTagData = null
                    },
                    readerCrealityTagData = readerCrealityTagData,
                    readerCrealityMaterial = readerCrealityMaterial,
                    readerSnapmakerTagData = readerSnapmakerTagData,
                    readerBrandStatus = readerBrandStatus,
                    inventoryEnabled = inventoryEnabled,
                    onInventoryEnabledChange = { enabled ->
                        inventoryEnabled = enabled
                        uiPrefs.edit().putBoolean(KEY_INVENTORY_ENABLED, enabled).apply()
                    },
                    autoDetectBrand = autoDetectBrand,
                    onAutoDetectBrandChange = { enabled ->
                        autoDetectBrand = enabled
                        uiPrefs.edit().putBoolean(KEY_AUTO_DETECT_BRAND, enabled).apply()
                    },
                    globalNfcListenerEnabled = globalNfcListenerEnabled,
                    onGlobalNfcListenerEnabledChange = { enabled ->
                        globalNfcListenerEnabled = enabled
                        uiPrefs.edit().putBoolean(KEY_GLOBAL_NFC_LISTENER, enabled).apply()
                    },
                    autoShareTag = autoShareTag,
                    onAutoShareTagChange = { enabled ->
                        autoShareTag = enabled
                        uiPrefs.edit().putBoolean(KEY_AUTO_SHARE_TAG, enabled).apply()
                    },
                    onCheckDownloadPermission = {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            checkTagDownloadPermission()
                        }
                    },
                    onDownloadTagPackage = { brand, onProgress, onImportStatus ->
                        withContext(Dispatchers.IO) {
                            downloadAndImportTagPackage(brand, onProgress, onImportStatus)
                        }
                    },
                    onLoadMySharedUids = {
                        com.m0h31h31.bamburfidreader.utils.TagShareUploader.fetchMySharesWithTime(this@MainActivity)
                    },
                    hideCopiedTags = hideCopiedTags,
                    onHideCopiedTagsChange = { enabled ->
                        hideCopiedTags = enabled
                        uiPrefs.edit().putBoolean(KEY_HIDE_COPIED_TAGS, enabled).apply()
                    },
                    dualTagMode = dualTagMode,
                    onDualTagModeChange = { enabled ->
                        dualTagMode = enabled
                        uiPrefs.edit().putBoolean(KEY_DUAL_TAG_MODE, enabled).apply()
                    },
                    tagViewMode = tagViewMode,
                    onTagViewModeChange = { mode ->
                        tagViewMode = mode
                        uiPrefs.edit().putString(KEY_TAG_VIEW_MODE, mode).apply()
                    },
                    onNotesChange = { trayUid, originalMaterial, notes ->
                        updateTrayNotes(trayUid, originalMaterial, notes)
                    },
                    onTrayOutbound = { trayUid ->
                        removeTrayFromInventory(trayUid)
                    },
                    showRecoveryAction = uiState.status == uiString(R.string.status_read_partial) &&
                        uiState.uidHex.isNotBlank(),
                    onAttemptRecovery = { attemptRecoveryFromPartialRead() },
                    onRemainingChange = { trayUid, percent, grams ->
                        updateTrayRemaining(trayUid, percent, grams)
                    },
                    dbHelper = filamentDbHelper,
                    onBackupDatabase = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            runStorageTask { backupDatabase(null) }
                        } else {
                            exportDatabaseLauncher.launch(databaseBackupName())
                            uiString(R.string.tag_export_select_location)
                        }
                    },
                    onImportDatabase = { importDatabase() },
                    onClearFuid = { enqueueClearFuidTask() },
                    onCancelClearFuid = {
                        pendingClearFuid = false
                        miscStatusMessage = uiString(R.string.misc_cancel_format_task)
                        miscStatusMessage
                    },
                    onClearSelfTags = { runStorageTask { clearSelfTagFiles() } },
                    onClearShareTags = { runStorageTask { clearShareTagFiles() } },
                    onEnqueueCuidTest = { enqueueCuidTestTask() },
                    onCancelCuidTest = {
                        pendingCuidTest = false
                        val msg = uiString(R.string.misc_cuid_cancel)
                        miscStatusMessage = msg
                        msg
                    },
                    cuidTestInProgress = pendingCuidTest,
                    onResetDatabase = { runStorageTask { resetDatabase() } },
                    selfTagCount = selfTagCount,
                    miscStatusMessage = miscStatusMessage,
                    onExportTagPackage = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            miscStatusMessage = uiString(R.string.misc_exporting_tag_package)
                            lifecycleScope.launch(Dispatchers.IO) {
                                val result = exportSelfTagPackageToDownloads()
                                withContext(Dispatchers.Main) {
                                    miscStatusMessage = result
                                }
                            }
                            uiString(R.string.misc_exporting_tag_package)
                        } else {
                            val result = exportSelfTagPackageToDownloads()
                            miscStatusMessage = result
                            result
                        }
                    },
                    onSelectImportTagPackage = {
                        openTagPackagePicker()
                        val message = uiString(R.string.misc_select_tag_package_prompt)
                        miscStatusMessage = message
                        message
                    },
                    navigateToReader = shouldNavigateToReader,
                    navigateToTag = shouldNavigateToTag,
                    navigateToMisc = shouldNavigateToMisc,
                    scrollToNotice = shouldScrollToNotice,
                    onScrollToNoticeDone = { shouldScrollToNotice = false },
                    shareTagItems = shareTagItems,
                    tagPreselectedFileName = tagPreselectedFileName,
                    shareLoading = shareLoading,
                    writeStatusMessage = writeStatusMessage,
                    writeToolStatusMessage = writeToolStatusMessage,
                    ndefWritePending = pendingNdefWriteRequest != null || musicLinkResolution != null,
                    writeInProgress = pendingWriteItem != null || pendingVerifyItem != null,
                    cModifyInProgress = pendingCModifyItem != null,
                    formatInProgress = pendingClearFuid,
                    anomalyUids = anomalyUids,
                    onReportAnomaly = { cardUid ->
                        withContext(Dispatchers.IO) {
                            com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.reportAnomaly(applicationContext, cardUid)
                        }
                    },
                    onTagScreenEnter = {
                        refreshShareTagItemsAsync()
                        syncAnomalyUidsAsync()
                    },
                    onTagSelected = { uid ->
                        selectedTagUid = uid
                        selectedTagCopyCount = null
                        copyCountRequest?.cancel()
                        copyCountRequest = lifecycleScope.launch(Dispatchers.IO) {
                            val count = com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.fetchUidCopyCount(applicationContext, uid)
                            withContext(Dispatchers.Main) { if (uid == selectedTagUid) selectedTagCopyCount = count }
                        }
                    },
                    selectedTagCopyCount = selectedTagCopyCount,
                    onStartWriteTag = { item ->
                        enqueueWriteTask(item)
                    },
                    onDeleteTagItem = { item ->
                        deleteShareTagItem(item)
                    },
                    onCancelWriteTag = {
                        pendingWriteItem = null
                        pendingVerifyItem = null
                        pendingCModifyItem = null
                        writeStatusMessage = uiString(R.string.copy_write_stopped_leave_page)
                    },
                    onStartCModifyTag = { item ->
                        enqueueCModifyTask(item)
                    },
                    cModifyRecoveryInfo = cModifyRecoveryInfo,
                    onDismissCModifyRecovery = { cModifyRecoveryInfo = null },
                    onStartNdefWrite = { request ->
                        enqueueNdefWriteTask(request)
                    },
                    pendingUpdateInfo = pendingUpdateInfo,
                    isDownloadingUpdate = isDownloadingUpdate,
                    updateDownloadProgress = updateDownloadProgress,
                    onStartUpdate = { info -> startUpdate(info) },
                    onDismissUpdate = { pendingUpdateInfo = null }
                )
                // 重置导航标志
                if (shouldNavigateToReader) {
                    shouldNavigateToReader = false
                }
                if (shouldNavigateToTag) {
                    shouldNavigateToTag = false
                }
                if (shouldNavigateToMisc) {
                    shouldNavigateToMisc = false
                }
                nfcDiagnostics.state?.let { diagnostic ->
                    NfcDiagnosticsDialog(
                        state = diagnostic,
                        onStart = {
                            if (canStartDiagnostic()) {
                                if (!discoveryStatus.available) refreshNfcReaderMode()
                                nfcDiagnostics.start(discoveryStatus, preferNfcForegroundDispatch)
                            }
                        },
                        onDismiss = nfcDiagnostics::close,
                        onSubmit = nfcDiagnostics::submit
                    )
                }
                if (showUserAgreement) {
                    UserAgreementDialog(
                        onDecline = {
                            finishAffinity()
                        },
                        onAccept = {
                            uiPrefs.edit()
                                .putInt(KEY_USER_AGREEMENT_VERSION, CURRENT_USER_AGREEMENT_VERSION)
                                .apply()
                            showUserAgreement = false
                            if (System.currentTimeMillis() - lastBoostRemind < BOOST_REMIND_INTERVAL_MS
                                && !noticeGuideShown) {
                                showNoticeGuide = true
                            }
                        }
                    )
                }
                if (showBoostReminder) {
                    BoostReminderDialog(
                        onDismiss = {
                            uiPrefs.edit()
                                .putLong(KEY_BOOST_REMIND_LAST_MS, System.currentTimeMillis())
                                .apply()
                            showBoostReminder = false
                            if (!noticeGuideShown) showNoticeGuide = true
                        },
                        onBoost = {
                            uiPrefs.edit()
                                .putLong(KEY_BOOST_REMIND_LAST_MS, System.currentTimeMillis())
                                .apply()
                            showBoostReminder = false
                            if (!noticeGuideShown) showNoticeGuide = true
                            runCatching {
                                startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(BOOST_DESIGN_URI)
                                    )
                                )
                            }
                        }
                    )
                }
                if (showNoticeGuide) {
                    NoticeGuideDialog(
                        onDismiss = {
                            uiPrefs.edit().putBoolean(KEY_NOTICE_GUIDE_SHOWN, true).apply()
                            showNoticeGuide = false
                        },
                        onGoToNotice = {
                            uiPrefs.edit().putBoolean(KEY_NOTICE_GUIDE_SHOWN, true).apply()
                            showNoticeGuide = false
                            shouldNavigateToMisc = true
                            shouldScrollToNotice = true
                        }
                    )
                }
            }
        }
    }

    private fun enqueueWriteTask(item: ShareTagItem) {
        if (!discoveryStatus.available) {
            writeStatusMessage = discoveryMessage()
            return
        }
        if (pendingClearFuid || pendingCuidTest || pendingNdefWriteRequest != null) {
            writeStatusMessage = uiString(R.string.copy_finish_current_task_first)
            return
        }
        val trayUid = item.trayUid.trim()
        if (trayUid.isNotBlank() && isTrayUidExists(trayUid)) {
            android.app.AlertDialog.Builder(this@MainActivity)
                .setTitle(uiString(R.string.copy_duplicate_tray_title))
                .setMessage(uiString(R.string.copy_duplicate_tray_message, trayUid))
                .setPositiveButton(uiString(R.string.copy_continue)) { _, _ ->
                    if (!discoveryStatus.available) {
                        writeStatusMessage = discoveryMessage()
                        return@setPositiveButton
                    }
                    pendingWriteItem = item
                    pendingVerifyItem = null
                    writeStatusMessage = uiString(R.string.copy_write_ready)
                }
                .setNegativeButton(uiString(R.string.action_cancel)) { _, _ ->
                    writeStatusMessage = uiString(R.string.copy_duplicate_canceled)
                }
                .show()
        } else {
            pendingWriteItem = item
            pendingVerifyItem = null
            writeStatusMessage = uiString(R.string.copy_write_ready)
        }
    }

    private fun enqueueCModifyTask(item: ShareTagItem) {
        if (!discoveryStatus.available) {
            writeStatusMessage = discoveryMessage()
            return
        }
        if (pendingWriteItem != null || pendingVerifyItem != null || pendingClearFuid || pendingCuidTest || pendingNdefWriteRequest != null) {
            writeStatusMessage = uiString(R.string.copy_finish_current_task_first)
            return
        }
        pendingCModifyItem = item
        writeStatusMessage = uiString(R.string.tag_c_modify_ready)
    }

    private fun attemptRecoveryFromPartialRead() {
        val uid = uiState.uidHex.trim().uppercase(Locale.US)
        if (uid.isBlank()) {
            writeStatusMessage = uiString(R.string.copy_recovery_uid_missing)
            return
        }
        writeStatusMessage = uiString(R.string.copy_recovery_searching)
        lifecycleScope.launch(Dispatchers.IO) {
            val loaded = try {
                shareTagItems.ifEmpty { loadShareTagItems() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { writeStatusMessage = failureReason(e) }
                return@launch
            }
            val matched = loaded.firstOrNull { it.sourceUid.uppercase(Locale.US) == uid }
            withContext(Dispatchers.Main) {
                shareTagItems = loaded
                shouldNavigateToTag = true
                if (matched != null) {
                    tagPreselectedFileName = matched.fileName
                    enqueueWriteTask(matched)
                    if (discoveryStatus.available) writeStatusMessage = uiString(
                        R.string.copy_recovery_found,
                        matched.fileName.removeSuffix(".txt")
                    )
                } else {
                    tagPreselectedFileName = null
                    writeStatusMessage = uiString(R.string.copy_recovery_not_found, uid)
                }
            }
        }
    }

    private fun canStartDiagnostic(): Boolean {
        if (musicLinkResolution == null && !readingInProgress.get() && !hasPendingNfcWriteOrMaintenanceTask()) return true
        Toast.makeText(this, R.string.nfc_diag_busy, Toast.LENGTH_SHORT).show()
        return false
    }

    private val nfcDiscovery by lazy {
        AndroidNfcDiscovery(this, readerCallback) { refreshNfcReaderMode() }
    }

    private fun refreshNfcReaderMode(preserveResult: Boolean = false) {
        if (!nfcResumed) return
        if (readingInProgress.get()) {
            refreshAfterTag = true
            return
        }
        refreshAfterTag = false
        discoveryStatus = nfcDiscovery.restart(
            preferNfcForegroundDispatch, nfcCompatibilityConfig, checkNdef = pendingNdefWriteRequest != null
        )
        nfcDiagnostics.onDiscoveryChanged(discoveryStatus, preferNfcForegroundDispatch)
        logEvent("NFC 接收状态=$discoveryStatus, 优先系统分发=$preferNfcForegroundDispatch")
        if (!preserveResult || !discoveryStatus.available) {
            val message = discoveryMessage()
            uiState = uiState.copy(status = message)
            readerBrandStatus = message
        }
    }

    private fun discoveryMessage(): String = uiString(
        when (discoveryStatus) {
            NfcDiscoveryStatus.NO_ADAPTER -> R.string.status_device_no_nfc
            NfcDiscoveryStatus.DISABLED -> R.string.status_nfc_disabled
            NfcDiscoveryStatus.UNAVAILABLE -> R.string.status_nfc_service_unavailable
            NfcDiscoveryStatus.READY -> R.string.status_waiting_tag
            NfcDiscoveryStatus.FALLBACK_DISPATCH -> R.string.status_nfc_dispatch_fallback
            NfcDiscoveryStatus.FALLBACK_READER -> R.string.status_nfc_reader_fallback
        }
    )

    private fun setNfcDeliveryPreference(preferred: Boolean) {
        preferNfcForegroundDispatch = preferred
        NfcCompatibilityPreferences.saveForegroundDispatch(this, preferred)
        refreshNfcReaderMode()
        val message = if (discoveryStatus == NfcDiscoveryStatus.READY || refreshAfterTag) {
            uiString(R.string.nfc_dispatch_preference_saved)
        } else {
            discoveryMessage()
        }
        nfcCompatibilityStatusMessage = message
        miscStatusMessage = message
    }

    private fun setNfcCompatibilityMode(mode: NfcCompatibilityMode) {
        nfcCompatibilityConfig = NfcCompatibilityPreferences.saveMode(this, mode)
        val message = uiString(R.string.nfc_compat_mode_changed_format, nfcCompatibilityModeLabel(mode))
        nfcCompatibilityStatusMessage = message
        miscStatusMessage = message
        refreshNfcReaderMode()
    }

    private fun nfcCompatibilityModeLabel(mode: NfcCompatibilityMode): String {
        return when (mode) {
            NfcCompatibilityMode.FAST -> uiString(R.string.nfc_compat_mode_fast)
            NfcCompatibilityMode.BALANCED -> uiString(R.string.nfc_compat_mode_balanced)
            NfcCompatibilityMode.STABLE -> uiString(R.string.nfc_compat_mode_stable)
        }
    }

    private fun enqueueNfcCompatibilityTest(includeWrite: Boolean): String {
        if (!discoveryStatus.available) {
            val message = discoveryMessage()
            nfcCompatibilityStatusMessage = message
            miscStatusMessage = message
            return message
        }
        if (readingInProgress.get() || hasPendingNfcWriteOrMaintenanceTask()) {
            return uiString(R.string.nfc_task_waiting)
        }
        pendingNfcCompatibilityTest = if (includeWrite) {
            PendingNfcCompatibilityTest.WRITE_VERIFY
        } else {
            PendingNfcCompatibilityTest.READ_ONLY
        }
        val message = if (includeWrite) {
            uiString(R.string.nfc_compat_write_ready)
        } else {
            uiString(R.string.nfc_compat_read_ready)
        }
        nfcCompatibilityStatusMessage = message
        miscStatusMessage = message
        return message
    }

    private fun cancelNfcCompatibilityTest(): String {
        pendingNfcCompatibilityTest = null
        val message = uiString(R.string.nfc_compat_cancelled)
        nfcCompatibilityStatusMessage = message
        miscStatusMessage = message
        return message
    }

    private fun hasPendingNfcWriteOrMaintenanceTask(): Boolean {
        return pendingWriteItem != null ||
            pendingVerifyItem != null ||
            pendingCModifyItem != null ||
            pendingClearFuid ||
            pendingCuidTest ||
            pendingNdefWriteRequest != null ||
            pendingSnapmakerWriteItem != null ||
            pendingCrealityWrite != null ||
            pendingNfcCompatibilityTest != null
    }

    private fun rememberLastWrittenSourceUid(uidHex: String) {
        val normalized = uidHex.filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
            .uppercase(Locale.US)
        if (normalized.isBlank()) return
        lastWrittenSourceUidHex = normalized
        getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_WRITTEN_SOURCE_UID, normalized)
            .apply()
    }

    override fun onResume() {
        super.onResume()
        appLanguage = selectedLanguage()
        logEvent("应用进入前台")
        if (voiceEnabled && !ttsReady) {
            initTts()
        }
        nfcResumed = true
        nfcDiscovery.watchAdapter()
        // 系统已分发的标签先处理，避免重新开启轮询使当前连接失效。
        val launchTag = pendingIntentTag ?: intent?.consumeNfcTag()
        pendingIntentTag = null
        if (launchTag != null) receiveNfcTag(launchTag, NfcDelivery.FOREGROUND_DISPATCH)
        refreshNfcReaderMode()
    }

    override fun onPause() {
        nfcResumed = false
        refreshAfterTag = false
        nfcDiscovery.stop()
        super.onPause()
        logEvent("应用进入后台，已关闭 NFC 监听")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // singleTop 的新 Intent 会在下一次 onResume 之前送达。
        pendingIntentTag = intent.consumeNfcTag()
    }

    override fun onStop() {
        nfcDiagnostics.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        nfcDiagnostics.close()
        super.onDestroy()
        logEvent("Activity destroyed")
        debugInfoDialog?.dismiss()
        debugInfoDialog = null
        val helper = filamentDbHelper
        val app = applicationContext
        val archive = isFinishing && !isChangingConfigurations
        // Close only after lifecycle jobs (including queued edits) have released SQLite.
        lifecycleScope.coroutineContext[Job]?.invokeOnCompletion {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { helper?.close() }.onFailure { logDebug("Database close failed: ${it.message}") }
                if (archive) runCatching { LogCollector.packageLogs(app, automatic = true) }
            }
        }
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
        ttsLocale = null
        toneGenerator?.release()
        toneGenerator = null
    }

    private fun saveTrayChange(
        uid: String,
        remove: Boolean = false,
        change: (FilamentDbHelper, SQLiteDatabase) -> Unit,
        onSuccess: () -> Unit
    ) {
        val helper = filamentDbHelper ?: return
        lifecycleScope.launch {
            try {
                // Keep changes in input order. A delayed note must never recreate an outbound tray.
                withContext(inventoryWrites + NonCancellable) { change(helper, helper.writableDatabase) }
                if (uiState.trayUidHex == uid) onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = failureReason(e)
                if (uiState.trayUidHex == uid) {
                    uiState = uiState.copy(status = if (remove) {
                        uiString(R.string.inventory_outbound_failed_detail, reason)
                    } else reason)
                }
            }
        }
    }

    private fun updateTrayRemaining(trayUidHex: String, percent: Float, grams: Int? = null) {
        if (trayUidHex.isBlank() || !percent.isFinite()) return
        val updatedPercent = percent.coerceIn(0f, 100f)
        saveTrayChange(trayUidHex, change = { helper, db ->
            helper.upsertTrayRemaining(db, trayUidHex, updatedPercent, grams)
        }) {
            uiState = uiState.copy(remainingPercent = updatedPercent, remainingGrams = grams ?: uiState.remainingGrams)
        }
    }

    private fun updateTrayNotes(trayUidHex: String, originalMaterial: String, notes: String) {
        if (trayUidHex.isBlank()) return
        saveTrayChange(trayUidHex, change = { helper, db ->
            helper.upsertTrayNotes(db, trayUidHex, originalMaterial, notes)
        }) {
            uiState = uiState.copy(originalMaterial = originalMaterial, notes = notes)
        }
    }

    private fun removeTrayFromInventory(trayUidHex: String) {
        if (trayUidHex.isBlank()) {
            uiState = uiState.copy(status = uiString(R.string.inventory_outbound_failed_uid_missing))
            return
        }
        if (filamentDbHelper == null) {
            uiState = uiState.copy(status = uiString(R.string.inventory_outbound_failed_db_unavailable))
            return
        }
        saveTrayChange(trayUidHex, remove = true, change = { helper, db ->
            helper.deleteTrayInventory(db, trayUidHex)
        }) {
            uiState = NfcUiState(status = uiString(R.string.inventory_outbound_success))
            logDebug("出库成功: $trayUidHex")
        }
    }

    private fun logEvent(message: String) {
        logDebug(message)
    }

    private fun uiString(@StringRes id: Int, vararg args: Any): String {
        return if (args.isEmpty()) getString(id) else getString(id, *args)
    }

    // Platform and library messages stay in diagnostics. The UI uses the current app language.
    private fun failureReason(error: Throwable): String {
        logDebug("Operation failed (${error.javaClass.simpleName}): ${error.message}")
        val label = when (error) {
            is java.util.zip.ZipException, is net.lingala.zip4j.exception.ZipException,
            is javax.crypto.AEADBadTagException -> R.string.failure_invalid_archive
            is java.io.FileNotFoundException -> R.string.failure_file_unavailable
            is android.database.sqlite.SQLiteFullException -> R.string.failure_storage_full
            is android.database.sqlite.SQLiteException -> R.string.failure_database
            is SecurityException -> if (MifareClassicSession.isStaleTagException(error)) {
                R.string.bambu_nfc_cause_tag_out_of_date
            } else R.string.failure_permission
            is IllegalArgumentException -> R.string.failure_invalid_data
            else -> when (MifareClassicSession.classifyError(error)) {
                MifareClassicSession.NfcErrorKind.TAG_LOST -> R.string.bambu_nfc_cause_tag_lost
                MifareClassicSession.NfcErrorKind.TAG_OUT_OF_DATE -> R.string.bambu_nfc_cause_tag_out_of_date
                MifareClassicSession.NfcErrorKind.TRANSCEIVE_FAILED -> R.string.bambu_nfc_cause_transceive
                MifareClassicSession.NfcErrorKind.IO_ERROR -> R.string.bambu_nfc_cause_io
                MifareClassicSession.NfcErrorKind.OTHER -> R.string.bambu_nfc_cause_unknown
            }
        }
        return uiString(label)
    }

    private fun playFeedbackTone(type: FeedbackTone) {
        val generator = toneGenerator ?: runCatching {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
        }.getOrNull()?.also { toneGenerator = it } ?: return

        when (type) {
            FeedbackTone.SUCCESS -> generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 120)
            FeedbackTone.FAILURE -> generator.startTone(ToneGenerator.TONE_PROP_NACK, 220)
        }
    }

    private fun logDeviceInfo() {
        logDebug(
            "设备信息: 品牌=${Build.BRAND}, 型号=${Build.MODEL}, 制造商=${Build.MANUFACTURER}"
        )
        logDebug(
            "系统信息: Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), " +
                    "构建=${Build.DISPLAY}"
        )
        logDebug("内核版本: ${System.getProperty("os.version").orEmpty()}")
        val pm = packageManager
        val hasNfc = pm.hasSystemFeature("android.hardware.nfc")
        val hasHce = pm.hasSystemFeature("android.hardware.nfc.hce")
        val hasNfcF = pm.hasSystemFeature("android.hardware.nfc.hcef")
        logDebug("NFC硬件特性: NFC=$hasNfc, HCE=$hasHce, HCEF=$hasNfcF")
    }

    private fun runStorageTask(task: () -> String): String {
        if (storageJob?.isActive == true) return uiString(R.string.storage_working)
        val progress = uiString(R.string.storage_working)
        miscStatusMessage = progress
        storageJob = lifecycleScope.launch {
            miscStatusMessage = try {
                withContext(Dispatchers.IO) { task() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failureReason(e)
            }
        }
        return progress
    }

    private fun databaseBackupName() =
        "filaments_backup_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.db"

    private fun backupDatabase(destination: Uri?): String {
        val helper = filamentDbHelper ?: return uiString(R.string.db_unavailable)
        val tmp = File.createTempFile("db_backup_", ".db", cacheDir)
        return try {
            DatabaseBackup.export(helper, tmp)
            fun write(uri: Uri) {
                val stream = contentResolver.openOutputStream(uri) ?: throw IOException("Cannot open backup")
                stream.use { out -> tmp.inputStream().use { it.copyTo(out) } }
            }
            if (destination != null) {
                write(destination)
                uiString(R.string.db_backup_success)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val fileName = databaseBackupName()
                saveToDownloads(fileName, "application/octet-stream", ::write)
                uiString(R.string.db_backup_success_download_format, fileName)
            } else {
                uiString(R.string.db_backup_failed)
            }
        } catch (e: Exception) {
            logDebug("数据库备份失败: ${e.message}")
            uiString(R.string.db_backup_failed)
        } finally {
            SQLiteDatabase.deleteDatabase(tmp)
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToDownloads(name: String, mimeType: String, write: (Uri) -> Unit) {
        val values = ContentValues().apply {
            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
            put(android.provider.MediaStore.Downloads.MIME_TYPE, mimeType)
            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Cannot create download")
        try {
            write(uri)
            values.clear()
            values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
            if (contentResolver.update(uri, values, null, null) == 0) throw IOException("Cannot publish download")
        } catch (e: Exception) {
            runCatching { contentResolver.delete(uri, null, null) }
            throw e
        }
    }

    /** 让用户从文件中选择备份导入(不再使用默认位置)。 */
    private fun importDatabase(): String {
        importDatabaseLauncher.launch(
            arrayOf(
                "application/octet-stream",
                "application/x-sqlite3",
                "application/vnd.sqlite3",
                "*/*"
            )
        )
        return uiString(R.string.db_import_select_file)
    }

    private fun importDatabaseFromUri(uri: Uri): String {
        val helper = filamentDbHelper ?: return uiString(R.string.db_unavailable)
        val tmp = File.createTempFile("db_import_", ".db", cacheDir)
        return try {
            val stream = contentResolver.openInputStream(uri) ?: return uiString(R.string.db_import_failed)
            stream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            CostController.withDatabaseRestore { DatabaseBackup.restore(helper, tmp, helper.writableDatabase) }
            refreshAfterDatabaseChange()
            uiString(R.string.db_import_success)
        } catch (e: IllegalArgumentException) {
            uiString(R.string.db_import_invalid_file)
        } catch (e: Exception) {
            logDebug("数据库导入失败: ${e.message}")
            uiString(R.string.db_import_failed)
        } finally {
            SQLiteDatabase.deleteDatabase(tmp)
        }
    }

    private fun resetDatabase(): String {
        val helper = filamentDbHelper ?: return uiString(R.string.db_unavailable)
        return try {
            CostController.withDatabaseRestore { DatabaseBackup.reset(helper) }
            refreshAfterDatabaseChange()
            uiString(R.string.db_reset_success)
        } catch (e: Exception) {
            logDebug("数据库重置失败: ${e.message}")
            uiString(R.string.db_reset_failed)
        }
    }

    private fun refreshAfterDatabaseChange() {
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            uiState = NfcUiState(status = discoveryMessage())
            shareTagItems = emptyList()
            snapmakerShareTagItems = emptyList()
            refreshShareTagItemsAsync()
            if (snapmakerTagEnabled) refreshSnapmakerShareTagItemsAsync()
            syncAnomalyUidsAsync()
        }
    }

    private fun openTagPackagePicker() {
        importTagPackageLauncher.launch(
            arrayOf(
                SHARE_IMPORT_ZIP_MIME,
                "application/x-zip-compressed",
                "application/octet-stream",
                "*/*"
            )
        )
    }

    private fun exportSelfTagPackageToDownloads(): String {
        val (export, errorMessage) = prepareSelfTagPackageExport()
        if (export == null) return errorMessage ?: uiString(R.string.tag_export_prepare_failed)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToDownloads(export.zipName, SHARE_IMPORT_ZIP_MIME) { uri ->
                    writeSelfTagPackageToUri(uri, export) ?: throw IOException("Cannot write tag archive")
                }
            } else {
                exportTagPackageLauncher.launch(export.zipName)
                return uiString(R.string.tag_export_select_location)
            }
            uiString(R.string.tag_export_success_download_format, export.zipName)
        } catch (e: Exception) {
            logDebug("标签数据打包失败: ${e.message}")
            uiString(R.string.tag_export_failed_format, failureReason(e))
        }
    }

    private fun exportSelfTagPackageToUri(uri: Uri): String {
        val (export, errorMessage) = prepareSelfTagPackageExport()
        if (export == null) return errorMessage ?: uiString(R.string.tag_export_prepare_failed)
        return try {
            writeSelfTagPackageToUri(uri, export) ?: return uiString(R.string.tag_export_open_uri_failed)
            uiString(R.string.tag_export_success_format, export.zipName)
        } catch (e: Exception) {
            logDebug("标签数据打包失败: ${e.message}")
            uiString(R.string.tag_export_failed_format, failureReason(e))
        }
    }

    private fun prepareSelfTagPackageExport(): Pair<SelfTagPackageExport?, String?> {
        val externalDir = getExternalFilesDir(null)
            ?: return null to uiString(R.string.tag_export_app_dir_unavailable)
        val sourceDir = File(externalDir, "rfid_files/self_${getDeviceIdSuffix()}")
        if (!sourceDir.exists() || !sourceDir.isDirectory) {
            return null to uiString(R.string.tag_export_no_dir_format, sourceDir.name)
        }
        val files = sourceDir.walkTopDown().filter { it.isFile }.toList()
        if (files.isEmpty()) {
            return null to uiString(R.string.tag_export_dir_empty)
        }
        val zipName =
            "tag_package_${sourceDir.name}_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.zip"
        return SelfTagPackageExport(
            sourceDir = sourceDir,
            files = files,
            zipName = zipName
        ) to null
    }

    private fun writeSelfTagPackageToUri(uri: Uri, export: SelfTagPackageExport): Uri? {
        val resolver = contentResolver
        resolver.openOutputStream(uri)?.use { output ->
            ZipOutputStream(output.buffered()).use { zip ->
                export.files.forEach { file ->
                    val relative = file.relativeTo(export.sourceDir).invariantSeparatorsPath
                    zip.putNextEntry(ZipEntry("${export.sourceDir.name}/$relative"))
                    file.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } ?: return null
        return uri
    }

    /** 计算标签包 ZIP 密码（与服务器算法一致：SHA-256(install_id:TAG_PACKAGE_KEY)[:16]）*/
    private fun computeTagZipPassword(): String {
        val installId = com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.getInstallId(this)
        val raw = "$installId:${BuildConfig.TAG_PACKAGE_KEY}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun importTagPackageFromZipUri(uri: Uri, snapmaker: Boolean): String {
        return try {
            val tmp = File.createTempFile("import_", ".zip", cacheDir)
            try {
                val input = contentResolver.openInputStream(uri) ?: return uiString(R.string.tag_import_invalid_zip)
                input.use { from -> tmp.outputStream().use { to -> from.copyTo(to) } }
                importTagPackageFromZipFile(tmp, snapmaker, localImport = true)
            } finally {
                tmp.delete()
            }
        } catch (e: Exception) {
            uiString(if (snapmaker) R.string.snapmaker_import_failed_format else R.string.tag_import_failed_format, failureReason(e))
        }
    }

    // ── 在线下载权限检查 ──────────────────────────────────────────────────────

    /** 检查当前设备是否有资格下载标签包。IO 线程调用。返回 null 表示允许，非 null 为拒绝原因。 */
    private fun checkTagDownloadPermission(): String? {
        val installId = com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.getInstallId(this)
        val endpoint = com.m0h31h31.bamburfidreader.utils.ConfigManager.getTagCanDownloadEndpoint(this)
        return try {
            val url = java.net.URL("$endpoint?install_id=${java.net.URLEncoder.encode(installId, "UTF-8")}")
            val conn = url.openConnection() as java.net.HttpURLConnection
            try {
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.use { NetworkUtils.readInputStream(it, 64 * 1024) }
                val json = body?.let { org.json.JSONObject(it.toString(Charsets.UTF_8)) }
                if (code in 200..299 && json?.optBoolean("allowed", false) == true) null
                else getString(tagDownloadFailure(code, json?.optString("reason").orEmpty(), checkingAccess = true))
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            logDebug("checkTagDownloadPermission error: ${e.message}")
            getString(R.string.download_tag_package_failed)
        }
    }

    // ── 在线下载并导入标签包 ──────────────────────────────────────────────────

    /**
     * 下载指定品牌的标签包并导入（suspend）。
     * onProgress(0..100) 在 IO 线程回调，调用方用 withContext(Main) 更新 UI。
     */
    private suspend fun downloadAndImportTagPackage(
        brand: String,
        onProgress: (Int) -> Unit,
        onImportStatus: (String) -> Unit
    ): String {
        val t0 = System.currentTimeMillis()
        logDebug("DL_IMPORT[$brand] ── 开始")
        val installId = com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.getInstallId(this)
        val endpoint = com.m0h31h31.bamburfidreader.utils.ConfigManager.getTagDownloadEndpoint(this)
        val payload = org.json.JSONObject().apply {
            put("install_id", installId)
            put("brand", brand)
        }
        val tmp = java.io.File(cacheDir, "dl_${brand}_${System.currentTimeMillis()}.zip")
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        return try {
            logDebug("DL_IMPORT[$brand] ── 开始下载 endpoint=$endpoint")
            val tDl = System.currentTimeMillis()
            val result = com.m0h31h31.bamburfidreader.utils.NetworkUtils.postJsonDownloadToFile(
                endpoint, payload, tmp, onProgress = { value -> mainHandler.post { onProgress(value) } }
            ) ?: return getString(R.string.download_tag_package_failed)
            logDebug("DL_IMPORT[$brand] ── 下载完成 size=${tmp.length()}B 耗时=${System.currentTimeMillis()-tDl}ms")

            val (code, errBody) = result
            if (code !in 200..299) {
                val detail = try {
                    org.json.JSONObject(errBody?.toString(Charsets.UTF_8).orEmpty()).optString("detail", "")
                } catch (_: Exception) { "" }
                return getString(tagDownloadFailure(code, detail, checkingAccess = false))
            }
            logDebug("DL_IMPORT[$brand] ── 开始导入 file=${tmp.name}")
            val tImp = System.currentTimeMillis()
            val msg = importTagPackageFromZipFile(tmp, snapmaker = brand == "snapmaker") { cur, total ->
                mainHandler.post {
                    val pct = if (total > 0) minOf((cur * 100L / total).toInt(), 99) else 0
                    onProgress(pct)
                    onImportStatus(uiString(R.string.tag_import_progress_format, cur, total))
                }
            }
            logDebug("DL_IMPORT[$brand] ── 导入完成 耗时=${System.currentTimeMillis()-tImp}ms 总耗时=${System.currentTimeMillis()-t0}ms 结果=$msg")
            msg
        } finally {
            tmp.delete()
        }
    }

    private fun openSnapmakerTagPackagePicker() {
        importSnapmakerTagPackageLauncher.launch(
            arrayOf(
                SHARE_IMPORT_ZIP_MIME,
                "application/x-zip-compressed",
                "application/octet-stream",
                "*/*"
            )
        )
    }

    private fun importTagPackageFromZipFile(
        zipFile: File,
        snapmaker: Boolean,
        localImport: Boolean = false,
        onProgress: ((cur: Int, total: Int) -> Unit)? = null
    ): String {
        val helper = filamentDbHelper ?: return uiString(R.string.db_unavailable)
        val overwrite = !snapmaker && forceOverwriteImport
        var imported = 0
        var skipped = 0
        var invalid = 0
        var overwritten = 0
        try {
            val reader = TagPackageReader(zipFile, computeTagZipPassword().toCharArray())
            reader.read { total, entries ->
                val db = helper.writableDatabase
                val reportEvery = maxOf(1, total / 200)
                val filamentCache = HashMap<String, List<FilamentColorEntry>>()
                logDebug("DL_IMPORT archive ready snapmaker=$snapmaker total=$total")
                // Keep ZIP reads inside the transaction. A late CRC/MAC failure rolls
                // back earlier rows, including any replaced by force-overwrite.
                db.transaction {
                    val known = helper.getShareTagUids(db, snapmaker)
                    var processed = 0
                    for ((name, content) in entries) {
                        val uid = File(name).nameWithoutExtension.uppercase(Locale.US)
                        val exists = uid in known
                        if (exists && !overwrite) {
                            skipped++
                        } else {
                            val blocks = content?.let(::parseHexTagFileStrict)
                            when {
                                blocks == null || uid.isBlank() -> invalid++
                                localImport && !(if (snapmaker) isValidSnapmakerTag(blocks) else isImportableBambuTag(blocks)) -> invalid++
                                else -> {
                                    val normalized = content.lineSequence().map { it.trim() }
                                        .filter { it.isNotEmpty() }.joinToString("\n")
                                    val rowId = if (snapmaker) {
                                        val fields = parseSnapmakerShareFields(blocks)
                                        helper.insertSnapmakerShareTag(
                                            db, uid, fields.vendor, fields.manufacturer, fields.mainType,
                                            fields.diameter, fields.weight, fields.rgb1, fields.mfDate, normalized
                                        )
                                    } else {
                                        if (exists) helper.deleteShareTagByFileUid(db, uid)
                                        insertImportedBambuTag(helper, db, uid, blocks, normalized, filamentCache)
                                    }
                                    if (rowId >= 0) {
                                        if (exists) overwritten++
                                        known.add(uid)
                                        imported++
                                    } else if (exists) {
                                        throw android.database.sqlite.SQLiteException("Could not replace existing tag")
                                    } else {
                                        skipped++
                                    }
                                }
                            }
                        }
                        processed++
                        if (processed % reportEvery == 0 || processed == total) onProgress?.invoke(processed, total)
                    }
                    if (processed != total) throw java.util.zip.ZipException("Tag count mismatch")
                }
            }
        } catch (e: Exception) {
            val message = when {
                !localImport -> R.string.tag_import_failed_general_format
                snapmaker -> R.string.snapmaker_import_failed_format
                else -> R.string.tag_import_failed_format
            }
            return uiString(message, failureReason(e))
        }

        logDebug("DL_IMPORT committed snapmaker=$snapmaker imported=$imported skipped=$skipped invalid=$invalid")
        if (imported > 0) {
            runOnUiThread {
                if (!isDestroyed) {
                    if (snapmaker) refreshSnapmakerShareTagItemsAsync() else refreshShareTagItemsAsync()
                }
            }
        }
        return when {
            imported == 0 && skipped == 0 && invalid == 0 ->
                uiString(if (localImport) R.string.tag_import_no_txt_data else R.string.tag_import_no_data)
            imported == 0 -> uiString(R.string.tag_import_zero_format, invalid, skipped)
            snapmaker -> uiString(
                if (localImport) R.string.snapmaker_import_success_format else R.string.snapmaker_import_dl_success_format,
                imported, invalid, skipped
            )
            overwrite -> uiString(
                if (localImport) R.string.tag_import_success_overwrite_format else R.string.bambu_import_success_overwrite_format,
                imported, overwritten, invalid, skipped
            )
            else -> uiString(
                if (localImport) R.string.tag_import_success_format else R.string.bambu_import_success_format,
                imported, invalid, skipped
            )
        }
    }

    private fun insertImportedBambuTag(
        helper: FilamentDbHelper,
        db: SQLiteDatabase,
        uid: String,
        blocks: List<ByteArray?>,
        normalized: String,
        filamentCache: HashMap<String, List<FilamentColorEntry>>
    ): Long {
        val preview = NfcTagProcessor.parseForPreview(this, blocks, helper, filamentCache) {}
        val display = preview.displayData
        return helper.insertShareTag(
            db, fileUid = uid, trayUid = preview.trayUidHex.trim().ifBlank { null },
            materialId = preview.materialId.ifBlank { null },
            materialType = display.type.ifBlank { null },
            materialDetailedType = display.detailedType.ifBlank { null },
            colorUid = display.colorCode.ifBlank { null },
            filaColorCode = display.filaColorCode.ifBlank { null },
            colorName = display.colorName.ifBlank { null },
            colorNameEn = display.colorNameEn.ifBlank { null },
            colorType = display.colorType.ifBlank { null },
            colorValues = display.colorValues.joinToString(",").ifBlank { null },
            rawData = normalized, productionDate = extractProductionDate(blocks)
        )
    }

    private data class SnapmakerShareFields(
        val vendor: String,
        val manufacturer: String,
        val mainType: Int,
        val subType: Int,
        val diameter: Int,
        val weight: Int,
        val rgb1: Int,
        val mfDate: String
    )

    private fun parseSnapmakerShareFields(rawBlocks: List<ByteArray?>): SnapmakerShareFields {
        fun le16(block: ByteArray?, offset: Int): Int {
            if (block == null || offset + 1 >= block.size) return 0
            return ((block[offset + 1].toInt() and 0xFF) shl 8) or (block[offset].toInt() and 0xFF)
        }
        fun readRgb(block: ByteArray?, offset: Int): Int {
            if (block == null || offset + 2 >= block.size) return 0
            return ((block[offset].toInt() and 0xFF) shl 16) or
                   ((block[offset + 1].toInt() and 0xFF) shl 8) or
                   (block[offset + 2].toInt() and 0xFF)
        }

        val block1 = rawBlocks.getOrNull(1)  // sector0 block1: vendor
        val block2 = rawBlocks.getOrNull(2)  // sector0 block2: manufacturer
        val block4 = rawBlocks.getOrNull(4)  // sector1 block0: mainType/subType/colors
        val block5 = rawBlocks.getOrNull(5)  // sector1 block1: rgb values
        val block8 = rawBlocks.getOrNull(8)  // sector2 block0: diameter/weight
        val block10 = rawBlocks.getOrNull(10) // sector2 block2: mfDate

        val vendor = block1?.let { String(it, 0, minOf(16, it.size), Charsets.US_ASCII).trimEnd('\u0000') }.orEmpty()
        val manufacturer = block2?.let { String(it, 0, minOf(16, it.size), Charsets.US_ASCII).trimEnd('\u0000') }.orEmpty()
        val mainType = le16(block4, 2)
        val subType = le16(block4, 4)
        val diameter = le16(block8, 0)
        val weight = le16(block8, 2)
        val rgb1 = readRgb(block5, 0)
        val mfDate = block10?.let { String(it, 0, minOf(8, it.size), Charsets.US_ASCII).trimEnd('\u0000') }.orEmpty()

        return SnapmakerShareFields(vendor, manufacturer, mainType, subType, diameter, weight, rgb1, mfDate)
    }

    private fun isValidSnapmakerTag(rawBlocks: List<ByteArray?>): Boolean {
        // 校验 1：所有 16 个扇区的 trailer 权限位必须为 87 87 87 69
        for (sector in 0 until 16) {
            val trailer = rawBlocks.getOrNull(sector * 4 + 3) ?: return false
            if (trailer.size < 16) return false
            if (trailer[6] != 0x87.toByte() ||
                trailer[7] != 0x87.toByte() ||
                trailer[8] != 0x87.toByte() ||
                trailer[9] != 0x69.toByte()
            ) return false
        }

        // 校验 2：使用 UID 派生快造密钥，逐扇区比对 KeyA 和 KeyB
        val block0 = rawBlocks.getOrNull(0) ?: return false
        if (block0.size < 4) return false
        val uid = block0.copyOfRange(0, 4)
        val (expectedKeysA, expectedKeysB) = try {
            deriveSnapmakerKeys(uid)
        } catch (_: Exception) {
            return false
        }
        for (sector in 0 until 16) {
            val trailer = rawBlocks[sector * 4 + 3]!!
            val actualKeyA = trailer.copyOfRange(0, 6)
            val actualKeyB = trailer.copyOfRange(10, 16)
            if (!actualKeyA.contentEquals(expectedKeysA.getOrNull(sector) ?: return false)) return false
            if (!actualKeyB.contentEquals(expectedKeysB.getOrNull(sector) ?: return false)) return false
        }
        return true
    }

    private fun refreshSnapmakerShareTagItemsAsync() {
        val helper = filamentDbHelper ?: return
        val previous = snapmakerLoadJob
        previous?.cancel()
        snapmakerLoadJob = lifecycleScope.launch {
            previous?.join()
            snapmakerShareLoading = true
            try {
                snapmakerShareTagItems = withContext(Dispatchers.IO) {
                    helper.getSnapmakerShareTagItems(helper.readableDatabase)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snapmakerWriteStatusMessage = uiString(R.string.share_refresh_failed_format, failureReason(e))
            } finally {
                snapmakerShareLoading = false
            }
        }
    }

    private fun deleteSnapmakerShareTagItem(item: SnapmakerShareTagItem): String {
        val dbHelper = filamentDbHelper ?: return uiString(R.string.db_unavailable)
        dbHelper.deleteSnapmakerShareTagByUid(dbHelper.writableDatabase, item.uid)
        snapmakerShareTagItems = snapmakerShareTagItems.filter { it.uid != item.uid }
        return uiString(R.string.snapmaker_item_deleted)
    }

    private fun enqueueSnapmakerWriteTask(item: SnapmakerShareTagItem) {
        if (!discoveryStatus.available) {
            snapmakerWriteStatusMessage = discoveryMessage()
            return
        }
        pendingSnapmakerWriteItem = item
        snapmakerWriteStatusMessage = uiString(R.string.snapmaker_write_place_blank_card)
    }

    private fun writeSnapmakerTagFromDump(
        tag: Tag,
        item: SnapmakerShareTagItem,
        onStatusUpdate: ((String) -> Unit)? = null
    ): String {
        val mifare = MifareClassic.get(tag) ?: return uiString(R.string.snapmaker_write_failed_no_mifare)
        val sourceBlocks = resolveShareTagBlocks(item.dbId, item.uid, snapmaker = true)
            ?: return uiString(R.string.snapmaker_write_failed_empty)

        val uid = tag.id ?: return uiString(R.string.snapmaker_write_failed_no_uid)
        val ffKey = ByteArray(6) { 0xFF.toByte() }
        val targetSectorCount = minOf(16, mifare.sectorCount)
        val fullFfTrailer = ByteArray(16).apply {
            for (i in 0..5) this[i] = 0xFF.toByte()
            this[6] = 0xFF.toByte(); this[7] = 0x07.toByte()
            this[8] = 0x80.toByte(); this[9] = 0x69.toByte()
            for (i in 10..15) this[i] = 0xFF.toByte()
        }

        return try {
            mifare.connect()
            Thread.sleep(700)

            // Phase 0: 检测卡片状态——先尝试 FF 秘钥，再尝试快造派生秘钥
            val (snapKeysA, snapKeysB) = deriveSnapmakerKeys(uid)
            val sector0FfAuth = authenticateSectorWithRetry(mifare, 0, listOf(ffKey), listOf(ffKey))

            if (!sector0FfAuth) {
                // 非空白卡，检查是否为已写入的快造卡
                reconnectMifareClassic(mifare)
                val sector0DerivedAuth = authenticateSectorWithRetry(
                    mifare, 0, listOf(snapKeysA[0]), listOf(snapKeysB[0])
                )
                if (!sector0DerivedAuth) {
                    return uiString(R.string.snapmaker_write_failed_auth)
                }

                // Phase 1: 将所有扇区从派生秘钥重置为全 FF
                onStatusUpdate?.invoke(uiString(R.string.snapmaker_write_detected_resetting))
                for (sector in 0 until targetSectorCount) {
                    onStatusUpdate?.invoke(uiString(R.string.snapmaker_write_resetting_format, sector + 1, targetSectorCount))
                    val trailerBlock = mifare.sectorToBlock(sector) + 3
                    val curKeyA = snapKeysA[sector]
                    val curKeyB = snapKeysB[sector]

                    // 步骤1：仅用派生 KeyB 认证，将权限位改为 FF078069（保留派生秘钥）
                    reconnectMifareClassic(mifare)
                    if (!authenticateSectorWithRetry(mifare, sector, emptyList(), listOf(curKeyB))) {
                        return uiString(R.string.snapmaker_write_reset_failed_auth_format, sector)
                    }
                    val step1Trailer = ByteArray(16).apply {
                        System.arraycopy(curKeyA, 0, this, 0, 6)
                        this[6] = 0xFF.toByte(); this[7] = 0x07.toByte()
                        this[8] = 0x80.toByte(); this[9] = 0x69.toByte()
                        System.arraycopy(curKeyB, 0, this, 10, 6)
                    }
                    if (!writeBlockWithRetry(mifare, trailerBlock, step1Trailer)) {
                        return uiString(R.string.snapmaker_write_reset_failed_perms_format, sector)
                    }
                    Thread.sleep(15)

                    // 步骤2：权限位已是 FF078069，将 KeyA/B 改为 FF
                    if (!authenticateSectorWithRetry(mifare, sector, listOf(curKeyA, ffKey), listOf(curKeyB, ffKey))) {
                        return uiString(R.string.snapmaker_write_reset_failed_step2_format, sector)
                    }
                    if (!writeBlockWithRetry(mifare, trailerBlock, fullFfTrailer)) {
                        return uiString(R.string.snapmaker_write_reset_failed_ff_format, sector)
                    }
                    Thread.sleep(15)

                    // 验证 FF 秘钥可用
                    if (!authenticateSectorWithRetry(mifare, sector, listOf(ffKey), listOf(ffKey))) {
                        return uiString(R.string.snapmaker_write_reset_verify_failed_format, sector)
                    }
                }
                onStatusUpdate?.invoke(uiString(R.string.snapmaker_write_reset_done))
                Thread.sleep(100)
            }

            // Phase 2: 使用 FF 秘钥写入源数据
            for (sector in 0 until targetSectorCount) {
                reconnectMifareClassic(mifare)
                val trailerData = sourceBlocks.getOrNull(sector * 4 + 3)
                val sourceKeyA = trailerData?.takeIf { it.size == 16 }?.copyOfRange(0, 6)
                val sourceKeyB = trailerData?.takeIf { it.size == 16 }?.copyOfRange(10, 16)
                val authenticated = authenticateSectorWithRetry(
                    mifare = mifare,
                    sectorIndex = sector,
                    keysA = listOf(ffKey, sourceKeyA),
                    keysB = listOf(ffKey, sourceKeyB)
                )
                if (!authenticated) return uiString(R.string.snapmaker_write_failed_sector_auth_format, sector)

                onStatusUpdate?.invoke(uiString(R.string.snapmaker_write_sector_format, sector + 1, targetSectorCount))
                val startBlock = mifare.sectorToBlock(sector)
                for (offset in 0 until 4) {
                    val blockIndex = startBlock + offset
                    val targetData = sourceBlocks.getOrNull(blockIndex)
                        ?: return uiString(R.string.snapmaker_write_failed_block_missing_format, blockIndex)
                    if (targetData.size != 16) return uiString(R.string.snapmaker_write_failed_block_size_format, blockIndex)
                    if (!writeBlockWithRetry(mifare, blockIndex, targetData)) {
                        return uiString(R.string.snapmaker_write_failed_block_error_format, blockIndex)
                    }
                    Thread.sleep(20)
                }
            }
            uiString(R.string.snapmaker_write_success)
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) return uiString(R.string.status_nfc_retap)
            uiString(R.string.snapmaker_write_failed_format, failureReason(e))
        } finally {
            try { mifare.close() } catch (_: Exception) {}
        }
    }

    /**
     * 保存全部扇区数据到文件
     */
    private fun saveAllSectorsData(uidHex: String, rawBlocks: List<ByteArray?>, sectorKeys: List<Pair<ByteArray?, ByteArray?>>) {
        try {
            val rfidFilesDir = resolveSelfRfidDirectory()
            if (rfidFilesDir == null) {
                val message = getString(R.string.error_save_sector_no_dir)
                logDebug(message)
                LogCollector.append(this, "E", message)
                return
            }

            val outputFile = File(rfidFilesDir, "${uidHex}.txt")
            val accessBitsHex = "87878769"

            // 仅输出原始16进制文本：
            // 1. 每行一个区块（共64行）
            // 2. 无任何结构化说明文字
            // 3. 每个扇区尾块（sector*4+3）写入 KeyA + 87878769 + KeyB
            outputFile.bufferedWriter().use { writer ->
                for (sector in 0 until 16) {
                    for (block in 0 until 4) {
                        val blockIndex = sector * 4 + block
                        val lineHex = if (block == 3 && sector < sectorKeys.size) {
                            val keyAHex = sectorKeys[sector].first?.toHex()
                            val keyBHex = sectorKeys[sector].second?.toHex()
                            if (!keyAHex.isNullOrBlank() && !keyBHex.isNullOrBlank()) {
                                keyAHex + accessBitsHex + keyBHex
                            } else {
                                rawBlocks.getOrNull(blockIndex)?.toHex().orEmpty()
                            }
                        } else {
                            rawBlocks.getOrNull(blockIndex)?.toHex().orEmpty()
                        }
                        writer.write(lineHex)
                        writer.newLine()
                    }
                }
            }

            logDebug("全部扇区数据已保存到: ${outputFile.absolutePath}")
            LogCollector.append(this, "I", "全部扇区数据已保存到: ${outputFile.absolutePath}")
            refreshSelfTagCount()
        } catch (e: Exception) {
            logDebug("保存扇区数据失败: ${e.message}\n${Log.getStackTraceString(e)}")
            LogCollector.append(this, "E", "保存扇区数据失败: ${e.message}")
        }
    }

    private fun enqueueNdefWriteTask(request: NdefWriteRequest, resolvedMusic: NdefMusicTag? = null) {
        if (!discoveryStatus.available) {
            writeToolStatusMessage = discoveryMessage()
            return
        }
        if (musicLinkResolution != null || readingInProgress.get() || hasPendingNfcWriteOrMaintenanceTask()) {
            writeToolStatusMessage = uiString(R.string.write_finish_current_task_first)
            return
        }

        val validationError = validateNdefWriteRequest(request)
        if (validationError != null) {
            writeToolStatusMessage = validationError
            return
        }

        val music = if (request.type == NdefWriteType.MUSIC) {
            resolvedMusic ?: NdefMusicTag.parseInput(request.musicPlatform, request.musicInput) ?: run {
                val link = NdefMusicTag.findShortLink(request.musicPlatform, request.musicInput)
                if (link != null) {
                    resolveMusicLinkForWrite(request, link)
                } else {
                    writeToolStatusMessage = uiString(R.string.ndef_validate_music_invalid)
                }
                return
            }
        } else {
            null
        }
        val message = try {
            buildNdefMessage(request, music)
        } catch (e: Exception) {
            writeToolStatusMessage = uiString(R.string.ndef_write_failed_generate_format, failureReason(e))
            return
        }
        synchronized(ndefWriteLock) { pendingNdefWriteRequest = PendingNdefWrite(request.type, message) }
        writeToolStatusMessage = uiString(R.string.write_standard_ndef_ready)
        refreshReaderModeForNdefWrite()
    }

    private fun resolveMusicLinkForWrite(request: NdefWriteRequest, link: URI) {
        writeToolStatusMessage = uiString(R.string.ndef_music_resolving)
        musicLinkResolution = lifecycleScope.launch {
            val song = withContext(Dispatchers.IO) { NdefMusicTag.resolveShortLink(request.musicPlatform, link) }
            musicLinkResolution = null
            if (currentActiveRoute != NDEF_WRITE_ROUTE) return@launch
            if (song == null) {
                writeToolStatusMessage = uiString(R.string.ndef_music_resolve_failed)
            } else {
                enqueueNdefWriteTask(request, song)
            }
        }
    }

    private fun cancelPendingNdefWrite() {
        musicLinkResolution?.let { resolution ->
            resolution.cancel()
            musicLinkResolution = null
            writeToolStatusMessage = ""
        }
        synchronized(ndefWriteLock) {
            if (ndefWriteStarted || pendingNdefWriteRequest == null) return
            pendingNdefWriteRequest = null
        }
        writeToolStatusMessage = ""
        refreshReaderModeForNdefWrite()
    }

    private fun refreshReaderModeForNdefWrite() {
        if (lifecycle.currentState == Lifecycle.State.RESUMED) {
            refreshNfcReaderMode()
        }
    }

    private fun validateNdefWriteRequest(request: NdefWriteRequest): String? {
        return when (request.type) {
            NdefWriteType.URL -> {
                if (request.url.isBlank()) getString(R.string.ndef_validate_url_empty) else null
            }
            NdefWriteType.PHONE -> {
                if (request.phone.isBlank()) getString(R.string.ndef_validate_phone_empty) else null
            }
            NdefWriteType.APP -> {
                if (normalizeNdefAppPackageName(request.appPackageName) == null) {
                    getString(R.string.ndef_validate_app_package_invalid)
                } else {
                    null
                }
            }
            NdefWriteType.DEEP_LINK -> {
                if (normalizeNdefDeepLink(request.deepLink) == null) {
                    getString(R.string.ndef_validate_deep_link_invalid)
                } else {
                    null
                }
            }
            NdefWriteType.MUSIC -> null
            NdefWriteType.WIFI -> {
                when (validateWifiNdefCredentials(request.wifiSsid, request.wifiPassword, request.wifiSecurity)) {
                    WifiNdefInputError.SSID -> getString(R.string.ndef_validate_wifi_ssid_invalid)
                    WifiNdefInputError.PASSWORD -> getString(R.string.ndef_validate_wifi_password_invalid)
                    null -> null
                }
            }
        }
    }

    private fun enqueueClearFuidTask(): String {
        if (!discoveryStatus.available) return discoveryMessage().also { miscStatusMessage = it }
        if (pendingWriteItem != null || pendingVerifyItem != null || pendingCuidTest || pendingNdefWriteRequest != null) {
            return uiString(R.string.misc_finish_current_write_verify)
        }
        resetDebugInfoDialog(getString(R.string.format_tag_debug_title))
        appendDebugInfoDialog(getString(R.string.format_tag_wait_state))
        pendingClearFuid = true
        miscStatusMessage = uiString(R.string.misc_format_ready)
        return miscStatusMessage
    }

    private fun enqueueCuidTestTask(): String {
        if (!discoveryStatus.available) return discoveryMessage().also { miscStatusMessage = it }
        if (pendingWriteItem != null || pendingVerifyItem != null || pendingClearFuid || pendingNdefWriteRequest != null) {
            return uiString(R.string.misc_finish_current_write_verify)
        }
        pendingCuidTest = true
        miscStatusMessage = uiString(R.string.misc_cuid_test_ready)
        return miscStatusMessage
    }

    private fun testCuidCard(
        tag: Tag,
        onStatusUpdate: ((String) -> Unit)? = null
    ): String {
        val mifare = MifareClassic.get(tag)
            ?: return uiString(R.string.misc_cuid_test_failed, getString(R.string.cuid_detail_no_mifare))
        val ffKey = ByteArray(6) { 0xFF.toByte() }
        return try {
            mifare.connect()
            onStatusUpdate?.invoke(uiString(R.string.misc_cuid_detecting))

            // Step 1: Authenticate sector 0 with FF key
            val authOk = authenticateSectorWithRetry(
                mifare = mifare,
                sectorIndex = 0,
                keysA = listOf(ffKey),
                keysB = listOf(ffKey)
            )
            if (!authOk) {
                return uiString(R.string.misc_cuid_format_first)
            }

            // Step 2: Read block 0 (save original)
            val originalBlock0 = readBlockWithRetry(mifare, 0)
                ?: return uiString(R.string.misc_cuid_test_failed, getString(R.string.cuid_detail_read_block0_failed))

            // Step 3: Read sector 0 trailer (block 3, save original)
            val trailerBlock = mifare.sectorToBlock(0) + 3
            val originalTrailer = readBlockWithRetry(mifare, trailerBlock)
                ?: return uiString(R.string.misc_cuid_test_failed, getString(R.string.cuid_detail_read_perms_failed))

            // Step 4: Modify sector 0 access bits to 878787 — must use Key B to write trailer
            val newTrailer = ByteArray(16).apply {
                for (i in 0..5) this[i] = 0xFF.toByte()       // KeyA: FF*6
                this[6] = 0x87.toByte()
                this[7] = 0x87.toByte()
                this[8] = 0x87.toByte()
                this[9] = originalTrailer[9]                   // preserve user data byte
                for (i in 10..15) this[i] = 0xFF.toByte()     // KeyB: FF*6
            }
            val authKeyBStep4 = authenticateSectorWithRetry(
                mifare = mifare,
                sectorIndex = 0,
                keysA = emptyList(),
                keysB = listOf(ffKey)
            )
            if (!authKeyBStep4 || !writeBlockWithRetry(mifare, trailerBlock, newTrailer)) {
                return uiString(R.string.misc_cuid_test_failed, getString(R.string.cuid_detail_modify_perms_failed))
            }

            // Step 5: Re-authenticate after trailer change
            val reAuthOk = authenticateSectorWithRetry(
                mifare = mifare,
                sectorIndex = 0,
                keysA = listOf(ffKey),
                keysB = listOf(ffKey)
            )
            if (!reAuthOk) {
                return uiString(R.string.misc_cuid_test_failed, getString(R.string.cuid_detail_auth_after_modify_failed))
            }

            // Step 6: Try to write block 0 with test data using KeyA FF
            val testData = hexToBytes("11223344440804006263646566676869")
            val writeOk = writeBlockWithRetry(mifare, 0, testData)

            // Step 7: Restore block 0 if it was modified
            if (writeOk) {
                authenticateSectorWithRetry(
                    mifare = mifare,
                    sectorIndex = 0,
                    keysA = listOf(ffKey),
                    keysB = listOf(ffKey)
                )
                writeBlockWithRetry(mifare, 0, originalBlock0)
            }

            // Step 8: Restore sector 0 trailer to default FF078069 — must use Key B to write trailer
            val defaultTrailer = ByteArray(16).apply {
                for (i in 0..5) this[i] = 0xFF.toByte()    // KeyA: FF*6
                val access = hexToBytes("FF078069")
                System.arraycopy(access, 0, this, 6, 4)    // Access: FF 07 80 69
                for (i in 10..15) this[i] = 0xFF.toByte()  // KeyB: FF*6
            }
            authenticateSectorWithRetry(
                mifare = mifare,
                sectorIndex = 0,
                keysA = emptyList(),
                keysB = listOf(ffKey)
            )
            writeBlockWithRetry(mifare, trailerBlock, defaultTrailer)

            if (writeOk) uiString(R.string.misc_cuid_not_available)
            else uiString(R.string.misc_cuid_available)
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) return uiString(R.string.status_nfc_retap)
            uiString(R.string.misc_cuid_test_failed, failureReason(e))
        } finally {
            try { mifare.close() } catch (_: Exception) {}
        }
    }

    private fun resolveSelfRfidDirectory(): File? {
        val deviceIdSuffix = getDeviceIdSuffix()
        val relativePath = "rfid_files/self_$deviceIdSuffix"
        val externalDir = getExternalFilesDir(null)
        val candidates = buildList {
            if (externalDir != null) add(File(externalDir, relativePath))
            add(File(filesDir, relativePath))
        }
        candidates.forEach { dir ->
            logDebug("尝试创建 self 目录: ${dir.absolutePath}")
            if (ensureDirectoryWritable(dir)) {
                logDebug("self 目录可用: ${dir.absolutePath}")
                return dir
            }
            logDebug("self 目录不可用: ${dir.absolutePath}")
        }
        return null
    }

    private fun countSelfTagFiles(): Int {
        val dir = resolveSelfRfidDirectory() ?: return 0
        return dir.walkTopDown()
            .count { it.isFile && it.extension.equals("txt", ignoreCase = true) }
    }

    private fun refreshSelfTagCount() {
        selfTagCount = countSelfTagFiles()
    }

    private fun clearSelfTagFiles(): String {
        val dir = resolveSelfRfidDirectory() ?: return uiString(R.string.self_tags_not_found)
        return try {
            var deleted = 0
            dir.walkTopDown()
                .filter { it.isFile }
                .forEach { file ->
                    if (file.delete()) {
                        deleted++
                    }
                }
            refreshSelfTagCount()
            uiString(R.string.self_tags_cleared_format, deleted)
        } catch (e: Exception) {
            logDebug("清空自有标签失败: ${e.message}")
            uiString(R.string.self_tags_clear_failed_format, failureReason(e))
        }
    }

    private fun clearShareTagFiles(): String {
        val helper = filamentDbHelper ?: return uiString(R.string.db_unavailable)
        return try {
            val deleted = helper.writableDatabase.transaction {
                val count = helper.clearShareTagsTable(this) + helper.clearSnapmakerShareTagsTable(this)
                helper.deleteMetaValue(this, "share_disk_migration_v1")
                count
            }
            runOnUiThread {
                shareLoadJob?.cancel()
                snapmakerLoadJob?.cancel()
                shareTagItems = emptyList()
                snapmakerShareTagItems = emptyList()
            }
            val shareDir = File(getExternalFilesDir(null) ?: filesDir, "rfid_files/share")
            if (shareDir.exists()) {
                shareDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    if (!file.delete() && file.exists()) throw IOException("Cannot delete shared file")
                }
            }
            uiString(R.string.share_db_cleared_format, deleted)
        } catch (e: Exception) {
            logDebug("清空标签数据库失败: ${e.message}")
            uiString(R.string.share_db_clear_failed_format, failureReason(e))
        }
    }

    private fun ensureDirectoryWritable(dir: File): Boolean {
        return try {
            if (dir.exists()) {
                if (!dir.isDirectory) {
                    logDebug("路径存在但不是目录: ${dir.absolutePath}")
                    return false
                }
            } else {
                val created = dir.mkdirs()
                if (!created && !dir.exists()) {
                    logDebug("创建目录失败: ${dir.absolutePath}")
                    return false
                }
            }
            if (!dir.canWrite()) {
                logDebug("目录不可写: ${dir.absolutePath}")
                return false
            }
            true
        } catch (e: Exception) {
            logDebug("目录检查失败: ${dir.absolutePath}, err=${e.message}")
            false
        }
    }

    /**
     * 保存秘钥到文件：
     * - 路径：rfid_files/keys
     * - 命名：UID.txt
     * - 格式：每行一个秘钥（按扇区顺序：KeyA、KeyB）
     */
    private fun saveSectorKeysToFile(
        uidHex: String,
        sectorKeys: List<Pair<ByteArray?, ByteArray?>>
    ) {
        try {
            val externalDir = getExternalFilesDir(null)
            if (externalDir == null) {
                logDebug("无法访问存储目录，秘钥文件未保存")
                return
            }
            val keysDir = File(externalDir, "rfid_files/keys")
            if (!keysDir.exists()) {
                keysDir.mkdirs()
            }
            val outputFile = File(keysDir, "${uidHex}.txt")
            outputFile.bufferedWriter().use { writer ->
                for (sector in 0 until WRITE_SECTOR_COUNT) {
                    val keyAHex = sectorKeys.getOrNull(sector)?.first?.toHex().orEmpty()
                    val keyBHex = sectorKeys.getOrNull(sector)?.second?.toHex().orEmpty()
                    writer.write(keyAHex)
                    writer.newLine()
                    writer.write(keyBHex)
                    writer.newLine()
                }
            }
            logDebug("秘钥已保存到: ${outputFile.absolutePath}")
            LogCollector.append(this, "I", "秘钥已保存到: ${outputFile.absolutePath}")
        } catch (e: Exception) {
            logDebug("保存秘钥失败: ${e.message}")
            LogCollector.append(this, "E", "保存秘钥失败: ${e.message}")
        }
    }

    /**
     * 获取用于文件夹后缀的设备唯一ID（优先 ANDROID_ID）。
     * 仅用于本地目录命名，做最小化清洗避免路径非法字符。
     */
    private fun getDeviceIdSuffix(): String {
        val rawId = com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.getInstallId(this)

        return rawId
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_-]"), "_")
            .take(32)
            .ifBlank { "unknown" }
    }

    private fun ensureShareDirectory() {
        val externalDir = getExternalFilesDir(null) ?: return
        val shareDir = File(externalDir, "rfid_files/share")
        if (!shareDir.exists()) {
            shareDir.mkdirs()
        }
    }

    /**
     * 首次安装后自动把 assets/rfid_data.zip 解压到 rfid_files/share。
     * 已有 txt 数据或已写入标记时不会重复解压，避免覆盖用户内容。
     */
    private fun ensureBundledShareDataExtracted() {
        val externalDir = getExternalFilesDir(null) ?: return
        val shareDir = File(externalDir, "rfid_files/share")
        if (!shareDir.exists()) {
            shareDir.mkdirs()
        }

        val markerFile = File(shareDir, SHARE_EXTRACT_MARKER_FILE)
        if (markerFile.exists()) return
        val hasTxtFiles = shareDir.walkTopDown().any { file ->
            file.isFile && file.extension.equals("txt", ignoreCase = true)
        }
        if (hasTxtFiles) {
            return
        }

        try {
            assets.open(SHARE_BUNDLE_ZIP_NAME).use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        unzipEntryToDir(zip, entry, shareDir)
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }
            markerFile.writeText(
                "extracted_at=${System.currentTimeMillis()}",
                Charsets.UTF_8
            )
            logDebug("基础共享数据已解压到: ${shareDir.absolutePath}")
        } catch (e: Exception) {
            // 允许 assets 中不存在该 zip，不阻塞应用启动。
            logDebug("基础共享数据解压跳过/失败: ${e.message}")
        }
    }

    private fun unzipEntryToDir(zip: ZipInputStream, entry: ZipEntry, targetDir: File) {
        val outFile = File(targetDir, entry.name)
        val targetPath = targetDir.canonicalPath
        val outPath = outFile.canonicalPath
        if (!outPath.startsWith("$targetPath${File.separator}") && outPath != targetPath) {
            throw java.util.zip.ZipException("Invalid archive path: ${entry.name}")
        }
        if (entry.isDirectory) {
            outFile.mkdirs()
            return
        }
        outFile.parentFile?.mkdirs()
        outFile.outputStream().use { output ->
            zip.copyTo(output)
        }
    }

    private fun loadShareTagItems(): List<ShareTagItem> {
        val dbHelper = filamentDbHelper ?: return emptyList()
        return dbHelper.getShareTagItems(dbHelper.readableDatabase)
    }

    /**
     * 将磁盘上的 share 目录 txt 文件迁移到 DB（含 raw_data）。
     * 仅在首次升级/安装后运行一次，之后由 DB meta key 标记跳过。
     */
    private fun migrateDiskFilesToDb() {
        val dbHelper = filamentDbHelper ?: return
        val db = dbHelper.writableDatabase
        if (dbHelper.getMetaValue(db, "share_disk_migration_v1") != null) return

        val externalDir = getExternalFilesDir(null)
        val shareDir = externalDir?.let { File(it, "rfid_files/share") }
        if (shareDir == null || !shareDir.exists()) {
            dbHelper.setMetaValue(db, "share_disk_migration_v1", "done")
            return
        }

        val existingDbUids = dbHelper.getShareTagUids(db)

        shareDir.walkTopDown()
            .filter { it.isFile && it.extension.equals("txt", ignoreCase = true) }
            .forEach { file ->
                val fileUid = file.nameWithoutExtension.uppercase(Locale.US)
                try {
                    val content = file.readText(Charsets.UTF_8)
                    val rawBlocks = parseHexTagFileStrict(content) ?: return@forEach
                    val normalized = content.trim().lines()
                        .map { it.trim() }.filter { it.isNotBlank() }.take(64).joinToString("\n")
                    if (fileUid in existingDbUids) {
                        // Update raw_data for existing DB rows that lack it
                        dbHelper.updateShareTagRawData(db, fileUid, normalized)
                    } else {
                        val preview = NfcTagProcessor.parseForPreview(this@MainActivity, rawBlocks, filamentDbHelper) {}
                        val trayUid = preview.trayUidHex.trim()
                        dbHelper.insertShareTag(
                            db,
                            fileUid = fileUid,
                            trayUid = trayUid.ifBlank { null },
                            materialId = preview.materialId.ifBlank { null },
                            materialType = preview.displayData.type.ifBlank { null },
                            materialDetailedType = preview.displayData.detailedType.ifBlank { null },
                            colorUid = preview.displayData.colorCode.ifBlank { null },
                            filaColorCode = preview.displayData.filaColorCode.ifBlank { null },
                            colorName = preview.displayData.colorName.ifBlank { null },
                            colorNameEn = preview.displayData.colorNameEn.ifBlank { null },
                            colorType = preview.displayData.colorType.ifBlank { null },
                            colorValues = preview.displayData.colorValues.joinToString(",").ifBlank { null },
                            rawData = normalized
                        )
                    }
                } catch (e: Exception) {
                    logDebug("迁移标签文件失败 ${file.name}: ${e.message}")
                }
            }
        dbHelper.setMetaValue(db, "share_disk_migration_v1", "done")
    }

    private fun deleteShareTagItem(item: ShareTagItem): String {
        return try {
            filamentDbHelper?.writableDatabase?.let { db ->
                filamentDbHelper!!.deleteShareTagByFileUid(db, item.sourceUid.uppercase(Locale.US))
            }
            // 同时尝试删除磁盘文件（兼容旧版迁移数据）
            try {
                val externalDir = getExternalFilesDir(null)
                val shareDir = externalDir?.let { File(it, "rfid_files/share") }
                if (shareDir != null) {
                    shareDir.walkTopDown()
                        .filter { it.isFile && it.nameWithoutExtension.equals(item.sourceUid, ignoreCase = true) }
                        .forEach { it.delete() }
                }
            } catch (_: Exception) { }
            shareTagItems = shareTagItems.filterNot { it.relativePath == item.relativePath }
            uiString(R.string.share_tag_delete_success_format, item.sourceUid)
        } catch (e: Exception) {
            logDebug("删除共享标签失败: ${e.message}")
            uiString(R.string.share_tag_delete_failed_format, failureReason(e))
        }
    }

    private fun preloadShareTagItemsInBackground() = loadShareTagItemsInBackground(showStatus = false)

    private fun refreshShareTagItemsAsync() = loadShareTagItemsInBackground(showStatus = true)

    // Requests arrive on Main. If a download commits while preload is reading an older
    // snapshot, read again before publishing instead of silently losing the refresh.
    private fun loadShareTagItemsInBackground(showStatus: Boolean) {
        if (showStatus) {
            shareLoading = true
            shareRefreshStatusClearJob?.cancel()
            shareRefreshStatusMessage = uiString(R.string.share_refreshing)
        }
        if (shareLoadJob?.isActive == true) {
            shareReloadRequested = true
            return
        }
        shareLoadJob = lifecycleScope.launch {
            try {
                do {
                    shareReloadRequested = false
                    val loaded = withContext(Dispatchers.IO) {
                        ensureBundledShareDataExtracted()
                        migrateDiskFilesToDb()
                        loadShareTagItems()
                    }
                    if (!shareReloadRequested) shareTagItems = loaded
                } while (shareReloadRequested)
                if (shareLoading) {
                    shareRefreshStatusMessage = uiString(R.string.share_refreshed_format, shareTagItems.size)
                    scheduleClearShareRefreshStatusMessage()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                shareRefreshStatusMessage = uiString(R.string.share_refresh_failed_format, failureReason(e))
                scheduleClearShareRefreshStatusMessage()
            } finally {
                shareLoading = false
            }
        }
    }

    private fun syncAnomalyUidsAsync() {
        val dbHelper = filamentDbHelper ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // 先加载本地缓存，网络同步成功后再覆盖
                val cached = dbHelper.getAnomalyUids(dbHelper.readableDatabase)
                if (cached.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        anomalyUids = cached
                    }
                }
                val uids = com.m0h31h31.bamburfidreader.utils.AnalyticsReporter.fetchAnomalyUids(applicationContext)
                if (uids != null) {
                    dbHelper.saveAnomalyUids(dbHelper.writableDatabase, uids)
                    withContext(Dispatchers.Main) {
                        anomalyUids = uids
                    }
                }
            } catch (_: Exception) {
                // 静默失败，不影响主流程
            }
        }
    }

    // ── 在线更新 ──────────────────────────────────────────────────────────────

    private fun checkForUpdateAsync() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val info = AnalyticsReporter.checkForUpdate(applicationContext) ?: return@launch
                withContext(Dispatchers.Main) {
                    pendingUpdateInfo = info
                    startUpdate(info)   // 检测到新版本立即自动下载
                }
            } catch (_: Exception) {}
        }
    }

    fun startUpdate(info: UpdateInfo) {
        if (!packageManager.canRequestPackageInstalls()) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                .setData(android.net.Uri.parse("package:$packageName"))
            runCatching { startActivity(intent) }.onFailure {
                Toast.makeText(this, R.string.update_download_failed, Toast.LENGTH_LONG).show()
            }
            return
        }
        startApkDownload(info.downloadUrl)
    }

    /** 内置下载器:HTTP 拉取 APK 到应用私有目录,带进度,完成后调用安装(不依赖系统 DownloadManager)。 */
    private fun startApkDownload(downloadUrl: String) {
        if (isDownloadingUpdate) return
        isDownloadingUpdate = true
        updateDownloadProgress = 0
        Toast.makeText(this, getString(R.string.update_downloading), Toast.LENGTH_SHORT).show()
        logDebug("Update download start url=$downloadUrl")
        lifecycleScope.launch(Dispatchers.IO) {
            val dest = File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "BambuRfidReader_update.apk")
            val ok = runCatching { downloadApkTo(downloadUrl, dest) }.getOrElse {
                logDebug("Update download failed: ${it.message}")
                false
            }
            withContext(Dispatchers.Main) {
                isDownloadingUpdate = false
                if (ok && dest.exists() && dest.length() > 0) {
                    installDownloadedApk(dest)
                } else {
                    Toast.makeText(this@MainActivity, getString(R.string.update_download_failed), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    /** 下载到 dest,手动跟随重定向(兼容跨协议跳转);更新进度。返回是否成功。 */
    private suspend fun downloadApkTo(urlStr: String, dest: File): Boolean {
        if (dest.exists()) dest.delete()
        dest.parentFile?.mkdirs()
        var current = urlStr
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
            }
            try {
                conn.connect()
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: return false
                    current = URL(URL(current), loc).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) return false
                val total = conn.contentLengthLong
                var downloaded = 0L
                var lastPct = -1
                conn.inputStream.use { input ->
                    dest.outputStream().use { out ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            out.write(buf, 0, read)
                            downloaded += read
                            if (total > 0) {
                                val pct = (downloaded * 100 / total).toInt()
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { updateDownloadProgress = pct }
                                }
                            }
                        }
                    }
                }
                return downloaded > 0 && (total < 0 || total == downloaded)
            } finally {
                conn.disconnect()
            }
        }
        return false
    }

    private fun installDownloadedApk(apkFile: File) {
        if (!apkFile.exists()) { logDebug("APK not found: ${apkFile.absolutePath}"); return }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.update_provider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            startActivity(intent)
        } catch (e: Exception) {
            logDebug("Install intent failed: ${e.message}")
            Toast.makeText(this, R.string.update_download_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun scheduleClearShareRefreshStatusMessage() {
        shareRefreshStatusClearJob?.cancel()
        shareRefreshStatusClearJob = lifecycleScope.launch(Dispatchers.Main) {
            delay(3000)
            shareRefreshStatusMessage = ""
        }
    }

    private fun isTrayUidExists(trayUid: String): Boolean {
        val db = filamentDbHelper?.readableDatabase ?: return false
        val cursor = db.query(
            TRAY_UID_TABLE,
            arrayOf("tray_uid"),
            "tray_uid = ?",
            arrayOf(trayUid),
            null,
            null,
            null,
            "1"
        )
        cursor.use {
            return it.moveToFirst()
        }
    }

    /**
     * 从 block12 提取耗材生产日期，返回 yy-mm-dd 格式，无法解析时返回 null。
     * block12 原始内容为 ASCII 字符串，格式 YYYY_MM_DD_HH_MM。
     */
    private fun extractProductionDate(rawBlocks: List<ByteArray?>): String? {
        val block = rawBlocks.getOrNull(12) ?: return null
        if (block.size < 3) return null
        val trimmed = block.dropLastWhile { it == 0.toByte() || it == 0x20.toByte() }.toByteArray()
        if (trimmed.isEmpty()) return null
        if (!trimmed.all { it in 0x20..0x7E }) return null
        val raw = String(trimmed, Charsets.US_ASCII).trim()
        val parts = raw.split('_')
        if (parts.size < 3) return null
        val year = parts[0]; val month = parts[1]; val day = parts[2]
        if (!listOf(year, month, day).all { s -> s.all(Char::isDigit) }) return null
        if (year.length < 2) return null
        return "${year.takeLast(2)}-${month.padStart(2, '0')}-${day.padStart(2, '0')}"
    }

    /** 严格校验：必须恰好 64 行，每行恰好 32 个十六进制字符（空格会被跳过计数外）。 */
    /**
     * 校验标签合法性：
     * 1. 所有扇区尾块权限位 + 用户数据字节必须为 87878769。
     * 2. 使用 block0 前 4 字节作为 UID 派生密钥，校验每个扇区的 KeyA / KeyB。
     * 尾块布局：KeyA(6B) + AccessBits(3B) + UserByte(1B) + KeyB(6B)
     */
    private fun isValidBambuTag(rawBlocks: List<ByteArray?>): Boolean {
        // 校验 1：权限位和用户数据
        for (sector in 0 until 16) {
            val trailer = rawBlocks.getOrNull(sector * 4 + 3) ?: return false
            if (trailer.size < 16) return false
            if (trailer[6] != 0x87.toByte() ||
                trailer[7] != 0x87.toByte() ||
                trailer[8] != 0x87.toByte() ||
                trailer[9] != 0x69.toByte()
            ) return false
        }

        // 校验 2：使用 UID 派生密钥，逐扇区比对 KeyA 和 KeyB
        val block0 = rawBlocks.getOrNull(0) ?: return false
        if (block0.size < 4) return false
        val uid = block0.copyOfRange(0, 4)
        val expectedKeys = deriveBambuKeys(uid)
        for (sector in 0 until 16) {
            val trailer = rawBlocks[sector * 4 + 3]!!
            val (expectedKeyA, expectedKeyB) = expectedKeys.getOrNull(sector) ?: return false
            val actualKeyA = trailer.copyOfRange(0, 6)
            val actualKeyB = trailer.copyOfRange(10, 16)
            if (!actualKeyA.contentEquals(expectedKeyA)) return false
            if (!actualKeyB.contentEquals(expectedKeyB)) return false
        }
        return true
    }

    /**
     * 导入用宽松校验：只校验权限位 87878769，不校验密钥（因为第三方工具读取的真实标签
     * 会因 Mifare Classic 硬件屏蔽导致 KeyA 全零，无法通过密钥派生校验）。
     */
    private fun isImportableBambuTag(rawBlocks: List<ByteArray?>): Boolean {
        for (sector in 0 until 16) {
            val trailer = rawBlocks.getOrNull(sector * 4 + 3) ?: return false
            if (trailer.size < 16) return false
            if (trailer[6] != 0x87.toByte() ||
                trailer[7] != 0x87.toByte() ||
                trailer[8] != 0x87.toByte() ||
                trailer[9] != 0x69.toByte()
            ) return false
        }
        return true
    }

    private fun parseHexTagFileStrict(content: String): List<ByteArray?>? = TagDump.parse(content)

    private fun parseHexDumpFile(file: File): List<ByteArray?>? {
        val lines = file.readLines(Charsets.UTF_8)
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return null
        }
        val blocks = MutableList<ByteArray?>(64) { null }
        lines.take(64).forEachIndexed { index, line ->
            val hex = line.replace(" ", "").uppercase(Locale.US)
            if (hex.length == 32 && hex.all { it in '0'..'9' || it in 'A'..'F' }) {
                blocks[index] = hexToBytes(hex)
            }
        }
        return blocks
    }

    private fun resolveShareTagBlocks(item: ShareTagItem): List<ByteArray?>? =
        resolveShareTagBlocks(item.dbId, item.sourceUid, snapmaker = false)

    private fun resolveShareTagBlocks(dbId: Long, uid: String, snapmaker: Boolean): List<ByteArray?>? {
        val helper = filamentDbHelper ?: return null
        return try {
            val raw = helper.getShareTagRawData(helper.readableDatabase, dbId, uid, snapmaker) ?: return null
            parseHexTagFileStrict(raw)
        } catch (e: Exception) {
            logDebug("Failed to load tag data for row $dbId: ${e.message}")
            null
        }
    }

    // Localized display text must never determine whether a write or verification succeeded.
    private data class NfcTaskResult(val success: Boolean, val message: String)

    private fun BambuNfcResult.asTaskResult(unexpectedRead: () -> String): NfcTaskResult = when (this) {
        is BambuNfcResult.Message -> NfcTaskResult(success, message)
        is BambuNfcResult.Failure -> NfcTaskResult(false, message)
        is BambuNfcResult.RawRead -> NfcTaskResult(false, unexpectedRead())
    }

    private fun writeTagFromDump(tag: Tag, item: ShareTagItem, onStatusUpdate: ((String) -> Unit)? = null): NfcTaskResult {
        val sourceBlocks = resolveShareTagBlocks(item)
            ?: return NfcTaskResult(false, uiString(R.string.write_failed_empty_data))
        return BambuMifareOperator.run(
            tag = tag,
            config = nfcCompatibilityConfig,
            operation = BambuNfcOperation.WriteDumpWithFf(sourceBlocks),
            context = this,
            logger = ::logDebug,
            appendLog = { level, message -> LogCollector.append(applicationContext, level, message) },
            onStatus = { status -> onStatusUpdate?.invoke(status) }
        ).asTaskResult {
            uiString(R.string.write_failed_format, uiString(R.string.bambu_nfc_unexpected_read_result))
        }
    }

    /**
     * CUID改写三阶段流程（集成校验，无需重复贴卡）：
     * Phase 1 — 用穷举密钥将所有扇区 Trailer 重置为全FF（FF*6 | FF078069 | FF*6），
     *           每扇区最多重试5次，写后立即用FF密钥回读权限位校验。
     * Phase 2 — 全部 Trailer 重置完成后，使用FF密钥逐扇区写入源数据，每扇区最多重试5次。
     * Phase 3 — 重连，使用源数据密钥全量回读校验，Trailer 仅比较访问位。
     */
    private fun writeCModifyTag(
        tag: Tag,
        item: ShareTagItem,
        onStatusUpdate: ((String) -> Unit)? = null
    ): NfcTaskResult {
        val sourceBlocks = resolveShareTagBlocks(item)
            ?: return NfcTaskResult(false, uiString(R.string.cmodify_failed_empty_data))
        return BambuMifareOperator.run(
            tag = tag,
            config = nfcCompatibilityConfig,
            operation = BambuNfcOperation.FormatThenWriteDump(sourceBlocks),
            context = this,
            logger = ::logDebug,
            appendLog = { level, message -> LogCollector.append(applicationContext, level, message) },
            onStatus = { status -> onStatusUpdate?.invoke(status) }
        ).asTaskResult {
            uiString(R.string.cmodify_failed_format, uiString(R.string.bambu_nfc_unexpected_read_result), uiString(R.string.cmodify_retry_hint))
        }
    }

    private fun clearFuidAndResetTag(
        tag: Tag,
        onStatusUpdate: ((String) -> Unit)? = null
    ): NfcTaskResult {
        val brand = detectFormatTagBrand(tag) ?: return NfcTaskResult(false, uiString(R.string.format_failed_sector0_all_failed))
        val detectedMessage = uiString(R.string.format_detected_brand_format, formatTagBrandLabel(brand))
        logDebug(detectedMessage)
        LogCollector.append(applicationContext, "I", detectedMessage)
        onStatusUpdate?.invoke(detectedMessage)
        if (brand != FormatTagBrand.BAMBU) {
            val message = formatNonBambuTagToDefaultFf(tag, brand, onStatusUpdate)
            return NfcTaskResult(message == uiString(R.string.format_success), message)
        }
        return BambuMifareOperator.run(
            tag = tag,
            config = nfcCompatibilityConfig,
            operation = BambuNfcOperation.FormatToDefaultFf,
            context = this,
            logger = ::logDebug,
            appendLog = { level, message -> LogCollector.append(applicationContext, level, message) },
            onStatus = { status -> onStatusUpdate?.invoke(status) }
        ).asTaskResult {
            uiString(R.string.format_failed_format, uiString(R.string.bambu_nfc_unexpected_read_result))
        }
    }

    private data class FormatSectorKeys(
        val keysA: List<ByteArray?>,
        val keysB: List<ByteArray?>
    )

    private fun detectFormatTagBrand(tag: Tag): FormatTagBrand? {
        val mifare = MifareClassic.get(tag) ?: return null
        return try {
            mifare.connect()
            MifareClassicSession.applyTimeout(mifare, nfcCompatibilityConfig.mifareTimeoutMs)
            if (nfcCompatibilityConfig.postConnectDelayMs > 0) {
                Thread.sleep(nfcCompatibilityConfig.postConnectDelayMs)
            }
            val uid = tag.id ?: return null
            val ffKey = ByteArray(6) { 0xFF.toByte() }
            val bambuKeys = runCatching { deriveBambuKeys(uid) }.getOrNull().orEmpty()
            val snapmakerKeys = runCatching { deriveSnapmakerKeys(uid) }.getOrElse { Pair(emptyList(), emptyList()) }
            val crealityKey = runCatching { deriveCrealityKeyA(uid) }.getOrNull()

            val bambuAuth = listOf(0, 1).any { sector ->
                val keyB = bambuKeys.getOrNull(sector)?.second ?: return@any false
                reconnectMifareClassic(mifare)
                authenticateSectorWithRetry(mifare, sector, emptyList(), listOf(keyB))
            }

            val snapmakerAuth = listOf(0, 1).any { sector ->
                val keyB = snapmakerKeys.second.getOrNull(sector) ?: return@any false
                reconnectMifareClassic(mifare)
                authenticateSectorWithRetry(mifare, sector, emptyList(), listOf(keyB))
            }

            val crealitySector = if (mifare.sectorCount > 1) 1 else 0
            val crealityAuth = crealityKey?.let { key ->
                reconnectMifareClassic(mifare)
                authenticateSectorWithRetry(
                    mifare = mifare,
                    sectorIndex = crealitySector,
                    keysA = listOf(key),
                    keysB = listOf(key, ffKey)
                )
            } ?: false

            val ffAuth = run {
                reconnectMifareClassic(mifare)
                authenticateSectorWithRetry(mifare, 0, listOf(ffKey), listOf(ffKey))
            }

            val result = FormatTagBrandDetector.choose(
                bambuAuth = bambuAuth,
                snapmakerAuth = snapmakerAuth,
                crealityAuth = crealityAuth,
                ffAuth = ffAuth
            )
            logFormatEvent("Format brand detect bambu=$bambuAuth snapmaker=$snapmakerAuth creality=$crealityAuth ff=$ffAuth result=$result")
            result
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) throw e
            LogCollector.append(applicationContext, "E", "Format brand detect failed: ${e.javaClass.simpleName}")
            null
        } finally {
            try { mifare.close() } catch (_: Exception) {}
        }
    }

    private fun formatTagBrandLabel(brand: FormatTagBrand): String {
        return when (brand) {
            FormatTagBrand.BAMBU -> uiString(R.string.format_brand_bambu)
            FormatTagBrand.SNAPMAKER -> uiString(R.string.format_brand_snapmaker)
            FormatTagBrand.CREALITY -> uiString(R.string.format_brand_creality)
            FormatTagBrand.DEFAULT_FF -> uiString(R.string.format_brand_ff)
        }
    }

    private fun formatSectorKeys(
        brand: FormatTagBrand,
        uid: ByteArray,
        sector: Int,
        ffKey: ByteArray,
        snapmakerKeys: Pair<List<ByteArray>, List<ByteArray>>,
        crealityKey: ByteArray?
    ): FormatSectorKeys {
        return when (brand) {
            FormatTagBrand.SNAPMAKER -> FormatSectorKeys(
                keysA = listOf(snapmakerKeys.first.getOrNull(sector), ffKey),
                keysB = listOf(snapmakerKeys.second.getOrNull(sector), ffKey)
            )
            FormatTagBrand.CREALITY -> FormatSectorKeys(
                keysA = listOf(crealityKey, ffKey),
                keysB = listOf(crealityKey, ffKey)
            )
            FormatTagBrand.DEFAULT_FF -> FormatSectorKeys(
                keysA = listOf(ffKey),
                keysB = listOf(ffKey)
            )
            FormatTagBrand.BAMBU -> {
                val bambuKeys = deriveBambuKeys(uid).getOrNull(sector)
                FormatSectorKeys(
                    keysA = listOf(bambuKeys?.first, ffKey),
                    keysB = listOf(bambuKeys?.second, ffKey)
                )
            }
        }
    }

    private fun formatNonBambuTagToDefaultFf(
        tag: Tag,
        brand: FormatTagBrand,
        onStatusUpdate: ((String) -> Unit)? = null
    ): String {
        val mifare = MifareClassic.get(tag) ?: return uiString(R.string.format_failed_no_mifare)
        val uid = tag.id ?: return uiString(R.string.format_failed_no_uid)
        val ffKey = ByteArray(6) { 0xFF.toByte() }
        val zeroBlock = ByteArray(16)
        val defaultTrailer = ByteArray(16).apply {
            for (i in 0..5) this[i] = 0xFF.toByte()
            this[6] = 0xFF.toByte()
            this[7] = 0x07.toByte()
            this[8] = 0x80.toByte()
            this[9] = 0x69.toByte()
            for (i in 10..15) this[i] = 0xFF.toByte()
        }
        val snapmakerKeys = runCatching { deriveSnapmakerKeys(uid) }.getOrElse { Pair(emptyList(), emptyList()) }
        val crealityKey = runCatching { deriveCrealityKeyA(uid) }.getOrNull()

        return try {
            mifare.connect()
            MifareClassicSession.applyTimeout(mifare, nfcCompatibilityConfig.mifareTimeoutMs)
            if (nfcCompatibilityConfig.postConnectDelayMs > 0) {
                Thread.sleep(nfcCompatibilityConfig.postConnectDelayMs)
            }
            val targetSectorCount = minOf(16, mifare.sectorCount)
            if (targetSectorCount <= 0) {
                return uiString(R.string.format_failed_sector_count_format, mifare.sectorCount)
            }
            val originalBlock0 = run {
                val keys = formatSectorKeys(brand, uid, 0, ffKey, snapmakerKeys, crealityKey)
                if (!authenticateSectorWithRetry(mifare, 0, keys.keysA, keys.keysB)) {
                    return uiString(R.string.format_failed_sector0_all_failed)
                }
                readBlockWithRetry(mifare, 0) ?: return uiString(R.string.format_failed_read_block0)
            }

            for (sector in 0 until targetSectorCount) {
                onStatusUpdate?.invoke(uiString(R.string.bambu_nfc_format_trailer_status_format, sector + 1, targetSectorCount))
                val trailerBlock = mifare.sectorToBlock(sector) + mifare.getBlockCountInSector(sector) - 1
                if (!resetNonBambuTrailerToDefaultFf(
                        mifare = mifare,
                        brand = brand,
                        uid = uid,
                        sector = sector,
                        trailerBlock = trailerBlock,
                        defaultTrailer = defaultTrailer,
                        ffKey = ffKey,
                        snapmakerKeys = snapmakerKeys,
                        crealityKey = crealityKey
                    )
                ) {
                    return formatTrailerResetFailedMessage(brand, sector)
                }
                reconnectMifareClassic(mifare)
                if (!authenticateSectorWithRetry(mifare, sector, listOf(ffKey), listOf(ffKey))) {
                    return uiString(R.string.format_failed_ff_auth_format, sector)
                }
            }

            for (sector in 0 until targetSectorCount) {
                onStatusUpdate?.invoke(uiString(R.string.bambu_nfc_format_clearing_status_format, sector + 1, targetSectorCount))
                reconnectMifareClassic(mifare)
                if (!authenticateSectorWithRetry(mifare, sector, listOf(ffKey), listOf(ffKey))) {
                    return uiString(R.string.format_failed_ff_auth_format, sector)
                }
                val startBlock = mifare.sectorToBlock(sector)
                val blockCount = mifare.getBlockCountInSector(sector)
                for (offset in 0 until blockCount) {
                    val blockIndex = startBlock + offset
                    val isTrailer = offset == blockCount - 1
                    if (blockIndex == 0 || isTrailer) continue
                    if (!writeBlockWithRetry(mifare, blockIndex, zeroBlock)) {
                        return uiString(R.string.format_failed_block_write_format, blockIndex)
                    }
                }
            }

            for (sector in 0 until targetSectorCount) {
                reconnectMifareClassic(mifare)
                if (!authenticateSectorWithRetry(mifare, sector, listOf(ffKey), listOf(ffKey))) {
                    return uiString(R.string.format_failed_ff_auth_format, sector)
                }
                val startBlock = mifare.sectorToBlock(sector)
                val blockCount = mifare.getBlockCountInSector(sector)
                for (offset in 0 until blockCount) {
                    val blockIndex = startBlock + offset
                    val isTrailer = offset == blockCount - 1
                    if (isTrailer) continue
                    val block = readBlockWithRetry(mifare, blockIndex)
                        ?: return uiString(R.string.bambu_nfc_format_verify_read_failed_format, blockIndex)
                    if (blockIndex == 0 && !block.contentEquals(originalBlock0)) {
                        return uiString(R.string.bambu_nfc_format_verify_block0_changed)
                    }
                    if (blockIndex != 0 && !block.all { it == 0.toByte() }) {
                        return uiString(R.string.bambu_nfc_format_verify_block_not_zero_format, blockIndex)
                    }
                }
            }
            uiString(R.string.format_success)
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) return uiString(R.string.status_nfc_retap)
            uiString(R.string.format_failed_format, failureReason(e))
        } finally {
            try { mifare.close() } catch (_: Exception) {}
        }
    }

    private fun resetNonBambuTrailerToDefaultFf(
        mifare: MifareClassic,
        brand: FormatTagBrand,
        uid: ByteArray,
        sector: Int,
        trailerBlock: Int,
        defaultTrailer: ByteArray,
        ffKey: ByteArray,
        snapmakerKeys: Pair<List<ByteArray>, List<ByteArray>>,
        crealityKey: ByteArray?
    ): Boolean {
        logFormatEvent("Format trailer reset brand=$brand sector=$sector trailerBlock=$trailerBlock")
        return when (brand) {
            FormatTagBrand.SNAPMAKER -> {
                val keyA = snapmakerKeys.first.getOrNull(sector) ?: return false
                val keyB = snapmakerKeys.second.getOrNull(sector) ?: return false
                reconnectMifareClassic(mifare)
                val step1Auth = authenticateSectorWithRetry(mifare, sector, emptyList(), listOf(keyB))
                logFormatEvent("Snapmaker sector=$sector step1 derived KeyB auth=$step1Auth")
                if (!step1Auth) {
                    reconnectMifareClassic(mifare)
                    val ffAuth = authenticateSectorWithRetry(mifare, sector, listOf(ffKey), listOf(ffKey))
                    logFormatEvent("Snapmaker sector=$sector FF fallback auth=$ffAuth")
                    if (!ffAuth) return false
                    val ffWrite = writeBlockWithRetry(mifare, trailerBlock, defaultTrailer)
                    logFormatEvent("Snapmaker sector=$sector FF fallback trailer write=$ffWrite")
                    return ffWrite
                }
                val step1Trailer = ByteArray(16).apply {
                    System.arraycopy(keyA, 0, this, 0, 6)
                    this[6] = 0xFF.toByte()
                    this[7] = 0x07.toByte()
                    this[8] = 0x80.toByte()
                    this[9] = 0x69.toByte()
                    System.arraycopy(keyB, 0, this, 10, 6)
                }
                if (!writeBlockWithRetry(mifare, trailerBlock, step1Trailer)) {
                    logFormatEvent("Snapmaker sector=$sector step1 trailer write failed")
                    return false
                }
                if (nfcCompatibilityConfig.writeInterBlockDelayMs > 0) {
                    Thread.sleep(nfcCompatibilityConfig.writeInterBlockDelayMs)
                }
                reconnectMifareClassic(mifare)
                val step2Auth = authenticateSectorWithRetry(
                    mifare = mifare,
                    sectorIndex = sector,
                    keysA = listOf(keyA, ffKey),
                    keysB = listOf(keyB, ffKey)
                )
                logFormatEvent("Snapmaker sector=$sector step2 derived/FF auth=$step2Auth")
                if (!step2Auth) return false
                val step2Write = writeBlockWithRetry(mifare, trailerBlock, defaultTrailer)
                logFormatEvent("Snapmaker sector=$sector step2 default trailer write=$step2Write")
                step2Write
            }

            FormatTagBrand.CREALITY -> {
                val key = crealityKey ?: return false
                reconnectMifareClassic(mifare)
                val derivedAuth = authenticateSectorWithRetry(
                    mifare = mifare,
                    sectorIndex = sector,
                    keysA = listOf(key),
                    keysB = listOf(key, ffKey)
                )
                logFormatEvent("Creality sector=$sector derived/FF auth=$derivedAuth")
                if (derivedAuth && writeBlockWithRetry(mifare, trailerBlock, defaultTrailer)) {
                    logFormatEvent("Creality sector=$sector default trailer write=true")
                    return true
                }
                reconnectMifareClassic(mifare)
                val ffAuth = authenticateSectorWithRetry(mifare, sector, listOf(ffKey), listOf(ffKey))
                logFormatEvent("Creality sector=$sector FF fallback auth=$ffAuth")
                if (!ffAuth) return false
                val ffWrite = writeBlockWithRetry(mifare, trailerBlock, defaultTrailer)
                logFormatEvent("Creality sector=$sector FF fallback trailer write=$ffWrite")
                ffWrite
            }

            FormatTagBrand.DEFAULT_FF -> {
                reconnectMifareClassic(mifare)
                val ffAuth = authenticateSectorWithRetry(mifare, sector, listOf(ffKey), listOf(ffKey))
                logFormatEvent("FF sector=$sector auth=$ffAuth")
                if (!ffAuth) return false
                val write = writeBlockWithRetry(mifare, trailerBlock, defaultTrailer)
                logFormatEvent("FF sector=$sector default trailer write=$write")
                write
            }

            FormatTagBrand.BAMBU -> {
                val keys = formatSectorKeys(brand, uid, sector, ffKey, snapmakerKeys, crealityKey)
                reconnectMifareClassic(mifare)
                val auth = authenticateSectorWithRetry(mifare, sector, keys.keysA, keys.keysB)
                logFormatEvent("Bambu fallback sector=$sector auth=$auth")
                if (!auth) return false
                val write = writeBlockWithRetry(mifare, trailerBlock, defaultTrailer)
                logFormatEvent("Bambu fallback sector=$sector default trailer write=$write")
                write
            }
        }
    }

    private fun logFormatEvent(message: String) {
        logDebug(message)
        LogCollector.append(applicationContext, "D", message)
    }

    private fun formatTrailerResetFailedMessage(brand: FormatTagBrand, sector: Int): String {
        return when (brand) {
            FormatTagBrand.SNAPMAKER -> uiString(R.string.format_failed_snapmaker_trailer_reset_format, sector)
            FormatTagBrand.CREALITY -> uiString(R.string.format_failed_creality_trailer_reset_format, sector)
            FormatTagBrand.BAMBU -> uiString(R.string.format_failed_bambu_trailer_reset_format, sector)
            FormatTagBrand.DEFAULT_FF -> uiString(R.string.format_failed_ff_auth_format, sector)
        }
    }

    private fun writeNdefData(tag: Tag, request: PendingNdefWrite): String {
        val message = request.message
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return writeStandardNdef(ndef, message)
        }

        val acceptsRawMifare = when (request.type) {
            NdefWriteType.URL, NdefWriteType.PHONE -> true
            NdefWriteType.APP, NdefWriteType.DEEP_LINK, NdefWriteType.WIFI, NdefWriteType.MUSIC -> false
        }
        if (acceptsRawMifare) {
            val mifare = MifareClassic.get(tag)
            if (mifare != null) {
                try {
                    return writeNdefByMifareClassicMappingAndVerify(mifare, message.toByteArray())
                } finally {
                    runCatching { mifare.close() }
                }
            }
        }

        val formatable = NdefFormatable.get(tag)
            ?: return uiString(R.string.ndef_write_requires_compatible_tag)
        formatable.use {
            it.connect()
            it.format(message)
        }
        return uiString(R.string.ndef_write_standard_success)
    }

    private fun writeStandardNdef(ndef: Ndef, message: NdefMessage): String {
        if (!ndef.isWritable) return uiString(R.string.ndef_write_standard_read_only)

        val expectedBytes = message.toByteArray()
        if (expectedBytes.size > ndef.maxSize) {
            return uiString(R.string.ndef_write_standard_capacity_format, expectedBytes.size, ndef.maxSize)
        }
        ndef.use {
            it.connect()
            it.writeNdefMessage(message)
            if (it.ndefMessage?.toByteArray()?.contentEquals(expectedBytes) != true) {
                return uiString(R.string.ndef_write_standard_verify_mismatch)
            }
        }
        return uiString(R.string.ndef_write_standard_success)
    }

    private fun writeNdefByMifareClassicMappingAndVerify(
        mifare: MifareClassic,
        ndefPayload: ByteArray
    ): String {
        if (mifare.sectorCount <= 1) {
            return uiString(R.string.ndef_write_m1_failed_sectors)
        }

        val ffKeys = listOf(MifareClassic.KEY_DEFAULT)
        val blocks = buildList {
            for (sector in 1 until mifare.sectorCount) {
                val startBlock = mifare.sectorToBlock(sector)
                val dataBlockCount = mifare.getBlockCountInSector(sector) - 1
                for (offset in 0 until dataBlockCount) {
                    add(MifareNdefBlock(sector, startBlock + offset))
                }
            }
        }
        val tlv = buildNdefTlv(ndefPayload)
        val result = writeMifareNdefTlv(
            tlv = tlv,
            blocks = blocks,
            authenticateSector = { sector ->
                val authentication = MifareClassicSession.authenticateSectorWithRetryDetailed(
                    mifare = mifare,
                    sectorIndex = sector,
                    keysA = ffKeys,
                    keysB = ffKeys,
                    retryCount = nfcCompatibilityConfig.authRetryCount,
                    reconnectDelayMs = nfcCompatibilityConfig.reconnectDelayMs,
                    keyOrder = MifareClassicSession.KeyOrder.ALL_A_THEN_ALL_B,
                    ensureConnectedBeforeAttempt = true,
                    mifareTimeoutMs = nfcCompatibilityConfig.mifareTimeoutMs,
                    postConnectDelayMs = nfcCompatibilityConfig.postConnectDelayMs,
                    throwOnStaleTag = true
                )
                with(MifareClassicSession) { authentication.successOrThrowIfStale() }
            },
            writeBlock = { block, data, authenticate ->
                writeBlockWithRetry(mifare, block, data, prepareBlock = authenticate)
            },
            readBlock = { block, authenticate ->
                readBlockWithRetry(mifare, block, prepareBlock = authenticate)
            }
        )
        return when (result) {
            MifareNdefWriteResult.Success -> uiString(R.string.ndef_write_m1_success)
            is MifareNdefWriteResult.InsufficientCapacity ->
                uiString(R.string.ndef_write_m1_failed_capacity_format, tlv.size, result.capacity)
            is MifareNdefWriteResult.AuthenticationFailed ->
                uiString(R.string.ndef_write_m1_failed_auth_format, result.sector)
            is MifareNdefWriteResult.BlockWriteFailed ->
                uiString(R.string.ndef_write_m1_failed_block_format, result.block)
            is MifareNdefWriteResult.BlockReadFailed ->
                uiString(R.string.ndef_write_m1_failed_verify_read_format, result.block)
            MifareNdefWriteResult.VerifyMismatch -> uiString(R.string.ndef_write_m1_failed_verify_mismatch)
        }
    }

    private fun buildNdefTlv(payload: ByteArray): ByteArray {
        if (payload.size <= 0xFE) {
            return ByteArray(payload.size + 3).apply {
                this[0] = 0x03.toByte()
                this[1] = payload.size.toByte()
                System.arraycopy(payload, 0, this, 2, payload.size)
                this[lastIndex] = 0xFE.toByte()
            }
        }
        return ByteArray(payload.size + 5).apply {
            this[0] = 0x03.toByte()
            this[1] = 0xFF.toByte()
            this[2] = ((payload.size shr 8) and 0xFF).toByte()
            this[3] = (payload.size and 0xFF).toByte()
            System.arraycopy(payload, 0, this, 4, payload.size)
            this[lastIndex] = 0xFE.toByte()
        }
    }

    private fun buildNdefMessage(request: NdefWriteRequest, music: NdefMusicTag?): NdefMessage {
        val record = when (request.type) {
            NdefWriteType.URL -> {
                val raw = request.url.trim()
                val normalized = if (
                    raw.startsWith("http://", ignoreCase = true) ||
                    raw.startsWith("https://", ignoreCase = true)
                ) raw else "https://$raw"
                NdefRecord.createUri(Uri.parse(normalized))
            }
            NdefWriteType.PHONE -> {
                val raw = request.phone.trim()
                val normalized = if (raw.startsWith("tel:", ignoreCase = true)) raw else "tel:$raw"
                NdefRecord.createUri(Uri.parse(normalized))
            }
            NdefWriteType.APP -> createNdefAppRecord(request.appPackageName)
            NdefWriteType.DEEP_LINK -> return createNdefDeepLinkMessage(request.deepLink)
            NdefWriteType.MUSIC -> return requireNotNull(music).toNdefMessage()
            NdefWriteType.WIFI -> createWifiNdefRecord(
                request.wifiSsid,
                request.wifiPassword,
                request.wifiSecurity
            )
        }
        return NdefMessage(arrayOf(record))
    }

    private fun verifyTagAgainstDump(tag: Tag, item: ShareTagItem): NfcTaskResult {
        val sourceBlocks = resolveShareTagBlocks(item)
            ?: return NfcTaskResult(false, uiString(R.string.verify_failed_insufficient_blocks))
        return BambuMifareOperator.run(
            tag = tag,
            config = nfcCompatibilityConfig,
            operation = BambuNfcOperation.VerifyDump(sourceBlocks),
            context = this,
            logger = ::logDebug,
            appendLog = { level, message -> LogCollector.append(applicationContext, level, message) }
        ).asTaskResult {
            uiString(R.string.verify_failed_format, uiString(R.string.bambu_nfc_unexpected_read_result))
        }
    }

    /**
     * 断线后用"源标签密钥"探测写入进度，返回应继续写入的扇区/区块位置。
     * 规则：
     * 1) 优先用源 trailer 里的 KeyA/KeyB 认证；
     * 2) 对已可读扇区逐块比较目标内容（trailer 仅比较访问位 6..9）；
     * 3) 返回第一个不一致块作为续写起点。
     */
    private fun detectWriteResumePoint(
        tag: Tag,
        sourceBlocks: List<ByteArray?>
    ): WriteResumePoint? {
        val mifare = MifareClassic.get(tag) ?: return null
        return try {
            mifare.connect()
            val targetSectorCount = minOf(WRITE_SECTOR_COUNT, mifare.sectorCount)
            for (sector in 0 until targetSectorCount) {
                val trailerIndex = sector * 4 + 3
                val trailerData = sourceBlocks.getOrNull(trailerIndex) ?: return WriteResumePoint(sector, 0)
                if (trailerData.size != 16) return WriteResumePoint(sector, 0)
                val sourceKeyA = trailerData.copyOfRange(0, 6)
                val sourceKeyB = trailerData.copyOfRange(10, 16)

                val authBySourceKey = authenticateSectorWithRetry(
                    mifare = mifare,
                    sectorIndex = sector,
                    keysA = listOf(sourceKeyA),
                    keysB = listOf(sourceKeyB)
                )
                if (!authBySourceKey) {
                    // 该扇区大概率尚未写到 trailer（或写入未完成），从此扇区起继续。
                    return WriteResumePoint(sector, 0)
                }

                val startBlock = mifare.sectorToBlock(sector)
                for (offset in 0 until 4) {
                    val blockIndex = startBlock + offset
                    val expected = sourceBlocks.getOrNull(blockIndex) ?: return WriteResumePoint(sector, offset)
                    if (expected.size != 16) return WriteResumePoint(sector, offset)
                    val actual = readBlockWithRetry(mifare, blockIndex) ?: return WriteResumePoint(sector, offset)

                    if (!isBlockEquivalentForResume(blockIndex, expected, actual)) {
                        return WriteResumePoint(sector, offset)
                    }
                }
            }
            WriteResumePoint(targetSectorCount, 0)
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) throw e
            null
        } finally {
            try {
                mifare.close()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 写入前预检查：
     * - 空白卡：从头写；
     * - 已部分写入且前缀内容一致：从断点续写；
     * - 已写入其他内容/不可识别：阻止写入。
     */
    private fun precheckBeforeWrite(
        mifare: MifareClassic,
        sourceBlocks: List<ByteArray?>
    ): WritePrecheckResult {
        val ffKey = ByteArray(6) { 0xFF.toByte() }
        var resumePoint: WriteResumePoint? = null
        var matchedAnyBlock = false

        val targetSectorCount = minOf(WRITE_SECTOR_COUNT, mifare.sectorCount)
        for (sector in 0 until targetSectorCount) {
            val trailerIndex = sector * 4 + 3
            val trailerData = sourceBlocks.getOrNull(trailerIndex)
                ?: return WritePrecheckResult(
                    action = WritePrecheckAction.BLOCKED_CONFLICT,
                    message = getString(R.string.write_precheck_missing_trailer, sector)
                )
            if (trailerData.size != 16) {
                return WritePrecheckResult(
                    action = WritePrecheckAction.BLOCKED_CONFLICT,
                    message = getString(R.string.write_precheck_invalid_trailer, sector)
                )
            }
            val sourceKeyA = trailerData.copyOfRange(0, 6)
            val sourceKeyB = trailerData.copyOfRange(10, 16)
            val authBySource = authenticateSectorWithRetry(
                mifare = mifare,
                sectorIndex = sector,
                keysA = listOf(sourceKeyA),
                keysB = listOf(sourceKeyB)
            )
            val authByFF = if (!authBySource) {
                authenticateSectorWithRetry(
                    mifare = mifare,
                    sectorIndex = sector,
                    keysA = listOf(ffKey),
                    keysB = listOf(ffKey)
                )
            } else {
                false
            }

            if (!authBySource && !authByFF) {
                return WritePrecheckResult(
                    action = WritePrecheckAction.BLOCKED_UNREADABLE,
                    message = getString(R.string.write_precheck_auth_failed, sector)
                )
            }

            val startBlock = mifare.sectorToBlock(sector)
            for (offset in 0 until 4) {
                val blockIndex = startBlock + offset
                val expected = sourceBlocks.getOrNull(blockIndex)
                    ?: return WritePrecheckResult(
                        action = WritePrecheckAction.BLOCKED_CONFLICT,
                        message = getString(R.string.write_precheck_missing_block, blockIndex)
                    )
                if (expected.size != 16) {
                    return WritePrecheckResult(
                        action = WritePrecheckAction.BLOCKED_CONFLICT,
                        message = getString(R.string.write_precheck_invalid_block, blockIndex)
                    )
                }
                val actual = readBlockWithRetry(mifare, blockIndex)
                    ?: return WritePrecheckResult(
                        action = WritePrecheckAction.BLOCKED_UNREADABLE,
                        message = getString(R.string.write_precheck_read_failed, blockIndex)
                    )

                val matched = isBlockEquivalentForResume(blockIndex, expected, actual)
                val blankLike = isBlankLikeBlock(blockIndex, actual)
                if (matched) {
                    matchedAnyBlock = true
                    continue
                }
                if (blankLike) {
                    if (resumePoint == null) {
                        resumePoint = WriteResumePoint(sector, offset)
                    }
                    // 第一个空白断点之后不再强制要求连续匹配，续写将覆盖后续。
                    break
                }
                if (authByFF) {
                    // 该扇区仍可用默认 FF 密钥认证，按可覆盖区处理，不再阻止写入。
                    if (resumePoint == null) {
                        resumePoint = WriteResumePoint(sector, offset)
                    }
                    break
                }
                return WritePrecheckResult(
                    action = WritePrecheckAction.BLOCKED_CONFLICT,
                    message = getString(R.string.write_precheck_conflict, blockIndex)
                )
            }
            if (resumePoint != null) {
                break
            }
        }

        return when {
            resumePoint != null && (resumePoint.sector > 0 || resumePoint.blockOffset > 0) ->
                WritePrecheckResult(
                    action = WritePrecheckAction.RESUME_FROM_POINT,
                    resumePoint = resumePoint
                )
            matchedAnyBlock && resumePoint == null ->
                WritePrecheckResult(action = WritePrecheckAction.ALREADY_MATCHED)
            else ->
                WritePrecheckResult(action = WritePrecheckAction.START_FROM_BEGINNING)
        }
    }

    private fun isBlockEquivalentForResume(
        blockIndex: Int,
        expected: ByteArray,
        actual: ByteArray
    ): Boolean {
        if (blockIndex % 4 != 3) {
            return expected.contentEquals(actual)
        }
        // trailer：很多设备无法读出密钥位，仅比较访问控制位 6..9。
        for (i in 6..9) {
            if (expected[i] != actual[i]) return false
        }
        return true
    }

    private fun isBlankLikeBlock(blockIndex: Int, block: ByteArray): Boolean {
        if (block.all { it == 0.toByte() } || block.all { it == 0xFF.toByte() }) {
            return true
        }
        if (blockIndex % 4 != 3) {
            return false
        }
        // 常见空白 trailer: FFFFFFFFFFFF + FF078069 + FFFFFFFFFFFF
        val keyAAllFF = (0..5).all { block[it] == 0xFF.toByte() }
        val acDefault = block[6] == 0xFF.toByte() &&
            block[7] == 0x07.toByte() &&
            block[8] == 0x80.toByte() &&
            block[9] == 0x69.toByte()
        val keyBAllFF = (10..15).all { block[it] == 0xFF.toByte() }
        return keyAAllFF && acDefault && keyBAllFF
    }

    // ── 创想三维 Creality RFID ──────────────────────────────────────────────────

    private fun deriveCrealityKeyA(uid: ByteArray): ByteArray {
        val input = ByteArray(16) { uid[it % 4] }
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(CREALITY_KEY_DERIVE, "AES"))
        return cipher.doFinal(input).copyOfRange(0, 6)
    }

    private fun encryptCrealityData48(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(CREALITY_KEY_DATA, "AES"))
        return cipher.doFinal(data)
    }

    private fun decryptCrealityData48(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(CREALITY_KEY_DATA, "AES"))
        return cipher.doFinal(data)
    }

    private fun buildCrealityTagBytes(materialId: String, colorHex: String, weight: String, serial: String = "000001"): ByteArray {
        val lengthCode = CREALITY_WEIGHT_TO_LENGTH[weight] ?: "0330"
        val raw = "AB124" +
            "0276" +
            "A2" +
            "1" + materialId.uppercase(Locale.US).padStart(5, '0') +
            "0" + colorHex.uppercase(Locale.US).trimStart('#').padStart(6, '0') +
            lengthCode +
            serial.padStart(6, '0') +
            "00000000000000"
        return raw.padEnd(48, ' ').toByteArray(Charsets.UTF_8)
    }

    private fun parseCrealityTagString(raw: String, uidHex: String = ""): CrealityTagData? {
        if (raw.length < 48) return null
        val serial = raw.substring(28, 34).trim().trimStart('0').ifEmpty { "" }
        val vendorId = raw.substring(5, 9).trim()
        // 尾部14字节可能含生产日期（写入端填充全零时不显示）
        val tailRaw = raw.substring(34).trim().trimEnd('\u0000', ' ')
        val mfDate = if (tailRaw.all { it == '0' }) "" else tailRaw
        return CrealityTagData(
            materialId = raw.substring(12, 17).trim(),
            colorHex = raw.substring(18, 24).trim(),
            weight = CREALITY_LENGTH_TO_WEIGHT[raw.substring(24, 28)] ?: getString(R.string.label_unknown),
            serial = serial,
            vendorId = vendorId,
            batch = "",
            lengthCode = raw.substring(24, 28),
            rawPlaintext = raw,
            uidHex = uidHex,
            mfDate = mfDate
        )
    }

    private fun readCrealityTag(tag: Tag): CrealityTagData? {
        val mifare = MifareClassic.get(tag) ?: return null
        return try {
            if (!mifare.isConnected) mifare.connect()
            Thread.sleep(300)
            val uid = tag.id ?: return null
            val derivedKey = deriveCrealityKeyA(uid)
            val ffKey = ByteArray(6) { 0xFF.toByte() }
            val authenticated = authenticateSectorWithRetry(
                mifare = mifare, sectorIndex = 1,
                keysA = listOf(derivedKey, ffKey),
                keysB = listOf(derivedKey, ffKey)
            )
            if (!authenticated) return null
            val b4 = readBlockWithRetry(mifare, 4) ?: return null
            val b5 = readBlockWithRetry(mifare, 5) ?: return null
            val b6 = readBlockWithRetry(mifare, 6) ?: return null
            val decrypted = decryptCrealityData48(b4 + b5 + b6)
            val uidHex = uid.joinToString("") { "%02X".format(it) }
            parseCrealityTagString(String(decrypted, Charsets.UTF_8), uidHex)
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) throw e
            logDebug("Creality read failed: ${MifareClassicSession.classifyError(e)}")
            null
        } finally {
            try { mifare.close() } catch (_: Exception) {}
        }
    }

    private fun writeCrealityTag(tag: Tag, pending: CrealityWritePending): String {
        val mifare = MifareClassic.get(tag) ?: return uiString(R.string.creality_write_failed_no_mifare)
        return try {
            if (!mifare.isConnected) mifare.connect()
            Thread.sleep(300)
            val uid = tag.id ?: return uiString(R.string.creality_write_failed_no_uid)
            val derivedKey = deriveCrealityKeyA(uid)
            val ffKey = ByteArray(6) { 0xFF.toByte() }
            val authenticated = authenticateSectorWithRetry(
                mifare = mifare, sectorIndex = 1,
                keysA = listOf(derivedKey, ffKey),
                keysB = listOf(derivedKey, ffKey)
            )
            if (!authenticated) return uiString(R.string.creality_write_failed_auth)
            val plaintext = buildCrealityTagBytes(pending.materialId, pending.colorHex, pending.weight)
            val encrypted = encryptCrealityData48(plaintext)
            val b4ok = writeBlockWithRetry(mifare, 4, encrypted.copyOfRange(0, 16))
            val b5ok = writeBlockWithRetry(mifare, 5, encrypted.copyOfRange(16, 32))
            val b6ok = writeBlockWithRetry(mifare, 6, encrypted.copyOfRange(32, 48))
            if (!b4ok || !b5ok || !b6ok) return uiString(R.string.creality_write_failed_blocks)
            // Update trailer: KeyA=derived, access bits=FF078069, KeyB=FF×6
            val trailer = derivedKey +
                byteArrayOf(0xFF.toByte(), 0x07.toByte(), 0x80.toByte(), 0x69.toByte()) +
                ffKey
            writeBlockWithRetry(mifare, 7, trailer)
            uiString(R.string.creality_write_success)
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) return uiString(R.string.status_nfc_retap)
            uiString(R.string.creality_write_failed_format, failureReason(e))
        } finally {
            try { mifare.close() } catch (_: Exception) {}
        }
    }

    // ── End Creality ─────────────────────────────────────────────────────────

    // ── 自动品牌检测 ──────────────────────────────────────────────────────────

    /**
     * 通过扇区0秘钥认证判断卡片品牌：
     * 1. 拓竹：UID派生KeyA/B（deriveWriteKeys）
     * 2. 创想：AES派生KeyA（deriveCrealityKeyA），KeyB=FF
     * 3. 快造：HKDF派生KeyA/B（deriveSnapmakerKeys）
     * 4. 空白/未知：FF秘钥
     * 返回检测到的 ReaderBrand，或 null 表示无法判断（FF / 未知）
     */
    private fun detectBrandBySector0(tag: Tag): ReaderBrand? {
        val mifare = MifareClassic.get(tag) ?: return null
        return try {
            mifare.connect()
            Thread.sleep(200)
            val uid = tag.id ?: return null
            val ffKey = ByteArray(6) { 0xFF.toByte() }

            val bambuKeysA = try { deriveWriteKeys(uid, WRITE_INFO_A) } catch (_: Exception) { emptyList() }
            val bambuKeysB = try { deriveWriteKeys(uid, WRITE_INFO_B) } catch (_: Exception) { emptyList() }
            val crealityKey = try { deriveCrealityKeyA(uid) } catch (_: Exception) { null }
            val (snapKeysA, snapKeysB) = try { deriveSnapmakerKeys(uid) } catch (_: Exception) { Pair(emptyList(), emptyList()) }

            when {
                bambuKeysA.isNotEmpty() && bambuKeysB.isNotEmpty() &&
                authenticateSectorWithRetry(mifare, 0, listOf(bambuKeysA[0]), listOf(bambuKeysB[0])) ->
                    ReaderBrand.BAMBU

                crealityKey != null &&
                authenticateSectorWithRetry(mifare, 0, listOf(crealityKey), listOf(ffKey)) ->
                    ReaderBrand.CREALITY

                snapKeysA.isNotEmpty() && snapKeysB.isNotEmpty() &&
                authenticateSectorWithRetry(mifare, 0, listOf(snapKeysA[0]), listOf(snapKeysB[0])) ->
                    ReaderBrand.SNAPMAKER

                else -> null
            }
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) throw e
            null
        } finally {
            try { mifare.close() } catch (_: Exception) {}
        }
    }

    // ── 快造 (Snapmaker) RFID ─────────────────────────────────────────────────

    /** HKDF-SHA256 单块派生：Extract (HMAC(salt, ikm)) 然后 Expand 取 length 字节 */
    private fun snapmakerHkdfDerive(ikm: ByteArray, salt: ByteArray, context: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        mac.update(context)
        mac.update(0x01.toByte())
        return mac.doFinal().copyOf(length)
    }

    /** 为 16 个扇区分别派生 KeyA / KeyB */
    private fun deriveSnapmakerKeys(uid: ByteArray): Pair<List<ByteArray>, List<ByteArray>> {
        val keysA = (0 until 16).map { i ->
            snapmakerHkdfDerive(uid, SNAPMAKER_SALT_A, "key_a_$i".toByteArray(Charsets.US_ASCII), 6)
        }
        val keysB = (0 until 16).map { i ->
            snapmakerHkdfDerive(uid, SNAPMAKER_SALT_B, "key_b_$i".toByteArray(Charsets.US_ASCII), 6)
        }
        return Pair(keysA, keysB)
    }

    /** 读取 Snapmaker 标签，返回解析结果；认证或解析失败返回 null */
    private fun readSnapmakerTag(tag: Tag): SnapmakerTagData? {
        latestSnapmakerRawData = null
        val mifare = MifareClassic.get(tag) ?: return null
        return try {
            if (!mifare.isConnected) mifare.connect()
            Thread.sleep(300)
            val uid = tag.id ?: return null
            val (keysA, keysB) = deriveSnapmakerKeys(uid)

            // 组装 1024 字节缓冲区：16 扇区 × 4 块 × 16 字节（含 trailer 占位）
            val dataBuf = ByteArray(1024)
            var anySuccess = false
            for (sector in 0 until 16) {
                val authenticated = authenticateSectorWithRetry(
                    mifare = mifare,
                    sectorIndex = sector,
                    keysA = listOf(keysA[sector]),
                    keysB = listOf(keysB[sector])
                )
                if (!authenticated) continue
                val firstBlock = mifare.sectorToBlock(sector)
                for (blockInSector in 0 until 4) {
                    val block = readBlockWithRetry(mifare, firstBlock + blockInSector)
                    if (block != null) {
                        block.copyInto(dataBuf, sector * 64 + blockInSector * 16)
                        if (blockInSector < 3) anySuccess = true
                    }
                }
            }
            if (!anySuccess) return null

            // 捕获原始块数据和密钥，供自动共享上传使用（与拓竹格式一致）
            val uidHexSnap = uid.joinToString("") { "%02X".format(it) }
            val rawBlocksSnap: List<ByteArray?> = (0 until 64).map { blockIndex ->
                val sector = blockIndex / 4
                val blockInSector = blockIndex % 4
                if (blockInSector == 3) {
                    // 重建 trailer 块：KeyA(6) + 访问字节(4) + KeyB(6)
                    val trailerOffset = sector * 64 + 48
                    val accessBytes = dataBuf.copyOfRange(trailerOffset + 6, trailerOffset + 10)
                    keysA[sector] + accessBytes + keysB[sector]
                } else {
                    val offset = sector * 64 + blockInSector * 16
                    dataBuf.copyOfRange(offset, offset + 16)
                }
            }
            latestSnapmakerRawData = RawTagReadData(
                uidHex   = uidHexSnap,
                keyA0Hex = keysA[0].joinToString("") { "%02x".format(it) },
                keyB0Hex = keysB[0].joinToString("") { "%02x".format(it) },
                keyA1Hex = keysA[1].joinToString("") { "%02x".format(it) },
                keyB1Hex = keysB[1].joinToString("") { "%02x".format(it) },
                sectorKeys = (0 until 16).map { i ->
                    Pair(keysA[i] as ByteArray?, keysB[i] as ByteArray?)
                },
                rawBlocks = rawBlocksSnap,
                errors    = emptyList()
            )

            parseSnapmakerData(dataBuf, uid)
        } catch (e: Exception) {
            if (MifareClassicSession.isStaleTagException(e)) throw e
            logDebug("Snapmaker read failed: ${MifareClassicSession.classifyError(e)}")
            null
        } finally {
            try { mifare.close() } catch (_: Exception) {}
        }
    }

    /** 将 dataBuf 解析为 SnapmakerTagData（偏移量来自 M1 协议规范） */
    private fun parseSnapmakerData(dataBuf: ByteArray, uid: ByteArray): SnapmakerTagData? {
        if (dataBuf.size != 1024) return null

        fun le16(offset: Int) = ((dataBuf[offset + 1].toInt() and 0xFF) shl 8) or (dataBuf[offset].toInt() and 0xFF)
        fun readRgb(offset: Int) = ((dataBuf[offset].toInt() and 0xFF) shl 16) or
                ((dataBuf[offset + 1].toInt() and 0xFF) shl 8) or
                (dataBuf[offset + 2].toInt() and 0xFF)

        // RSA 密钥版本: sector2 block2 bytes 8-9 → offset 168
        val rsaKeyVer = le16(168)

        // RSA 签名验证（可选，不影响数据展示）
        val isOfficial = tryVerifySnapmakerSignature(dataBuf, rsaKeyVer)

        val vendor = String(dataBuf, 16, 16, Charsets.US_ASCII).trimEnd('\u0000')        // sector0 block1
        val manufacturer = String(dataBuf, 32, 16, Charsets.US_ASCII).trimEnd('\u0000') // sector0 block2

        val mainTypeCode = le16(66)   // sector1 block0 bytes2-3
        val subTypeCode  = le16(68)   // sector1 block0 bytes4-5
        val colorNums    = dataBuf[72].toInt() and 0xFF                                 // sector1 block0 byte8

        val rgb1 = readRgb(80); val rgb2 = readRgb(83); val rgb3 = readRgb(86)
        val rgb4 = readRgb(89); val rgb5 = readRgb(92)

        val diameter    = le16(128)  // sector2 block0 bytes0-1
        val weight      = le16(130)  // sector2 block0 bytes2-3
        val dryingTemp  = le16(144)  // sector2 block1 bytes0-1
        val dryingTime  = le16(146)  // sector2 block1 bytes2-3
        val hotendMax   = le16(148)  // sector2 block1 bytes4-5
        val hotendMin   = le16(150)  // sector2 block1 bytes6-7
        val bedTemp     = le16(154)  // sector2 block1 bytes10-11
        val mfDate = String(dataBuf, 160, 8, Charsets.US_ASCII).trimEnd('\u0000')       // sector2 block2 bytes0-7

        return SnapmakerTagData(
            vendor       = vendor.ifBlank { "-" },
            manufacturer = manufacturer.ifBlank { "-" },
            mainType     = snapmakerMainTypeName(mainTypeCode),
            subType      = snapmakerSubTypeName(subTypeCode),
            colorCount   = colorNums,
            rgb1 = rgb1, rgb2 = rgb2, rgb3 = rgb3, rgb4 = rgb4, rgb5 = rgb5,
            diameter     = diameter,
            weight       = weight,
            dryingTemp   = dryingTemp,
            dryingTime   = dryingTime,
            hotendMaxTemp = hotendMax,
            hotendMinTemp = hotendMin,
            bedTemp      = bedTemp,
            mfDate       = mfDate.ifBlank { "-" },
            isOfficial   = isOfficial,
            uidHex       = uid.joinToString("") { "%02X".format(it) },
            rsaKeyVersion = rsaKeyVer
        )
    }

    /** 将 PKCS#1 PEM 转换为 Java PublicKey（动态构造 SubjectPublicKeyInfo 包装） */
    private fun loadSnapmakerRsaPublicKey(pem: String): java.security.PublicKey? {
        return try {
            val base64 = pem
                .replace("-----BEGIN RSA PUBLIC KEY-----", "")
                .replace("-----END RSA PUBLIC KEY-----", "")
                .replace("\\s+".toRegex(), "")
            val pkcs1 = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)

            fun derLen(n: Int): ByteArray = when {
                n < 128 -> byteArrayOf(n.toByte())
                n < 256 -> byteArrayOf(0x81.toByte(), n.toByte())
                else    -> byteArrayOf(0x82.toByte(), (n shr 8).toByte(), (n and 0xFF).toByte())
            }
            val algId = byteArrayOf(
                0x30, 0x0d,
                0x06, 0x09, 0x2a, 0x86.toByte(), 0x48, 0x86.toByte(), 0xf7.toByte(), 0x0d, 0x01, 0x01, 0x01,
                0x05, 0x00
            )
            val bsContent = byteArrayOf(0x00) + pkcs1
            val bitStr    = byteArrayOf(0x03) + derLen(bsContent.size) + bsContent
            val seqBody   = algId + bitStr
            val spki      = byteArrayOf(0x30) + derLen(seqBody.size) + seqBody

            java.security.KeyFactory.getInstance("RSA")
                .generatePublic(java.security.spec.X509EncodedKeySpec(spki))
        } catch (e: Exception) {
            logDebug("Snapmaker: RSA key load failed: ${e.message}")
            null
        }
    }

    /** 验证 Snapmaker 标签的 RSA-PKCS1v15-SHA256 签名；验证失败不影响解析 */
    private fun tryVerifySnapmakerSignature(dataBuf: ByteArray, keyVersion: Int): Boolean {
        if (keyVersion < 0 || keyVersion >= SNAPMAKER_RSA_KEYS.size) return false
        val pubKey = loadSnapmakerRsaPublicKey(SNAPMAKER_RSA_KEYS[keyVersion]) ?: return false
        return try {
            // 从 sector10-15 各取前 48 字节（3个数据块）拼成签名，取前 256 字节
            val sigCollected = ByteArray(288)
            for (i in 0 until 6) {
                dataBuf.copyInto(sigCollected, i * 48, (10 + i) * 64, (10 + i) * 64 + 48)
            }
            val sig = java.security.Signature.getInstance("SHA256withRSA")
            sig.initVerify(pubKey)
            sig.update(dataBuf, 0, 640)
            sig.verify(sigCollected.copyOf(256))
        } catch (e: Exception) {
            logDebug("Snapmaker: signature check failed: ${e.message}")
            false
        }
    }

    // ── End Snapmaker ─────────────────────────────────────────────────────────

    private data class NfcTestOutcome(val message: String, val recommended: NfcCompatibilityMode? = null)

    private fun runNfcCompatibilityTest(
        tag: Tag,
        includeWrite: Boolean,
        onStatusUpdate: (String) -> Unit
    ): NfcTestOutcome {
        val uid = tag.id?.takeIf { it.isNotEmpty() }
            ?: return NfcTestOutcome(uiString(R.string.nfc_compat_fail_no_uid))
        if (MifareClassic.get(tag) == null) {
            return NfcTestOutcome(uiString(R.string.nfc_compat_fail_no_mifare))
        }

        val report = NfcCompatibilityReport.run(includeWrite) { config ->
            if (pendingNfcCompatibilityTest == null) return@run null
            onStatusUpdate(uiString(R.string.nfc_compat_testing_mode_format, nfcCompatibilityModeLabel(config.mode)))
            testNfcCompatibilityMode(tag, uid, config, includeWrite)
        } ?: return NfcTestOutcome(uiString(R.string.nfc_compat_cancelled))
        if (report.staleTag) return NfcTestOutcome(uiString(R.string.status_nfc_retap))

        val results = report.results
        val successful = report.recommended
        val summary = results.joinToString(separator = uiString(R.string.nfc_compat_summary_separator)) { result ->
            if (result.message.isNotBlank()) {
                return@joinToString uiString(
                    R.string.nfc_compat_mode_failure_format, nfcCompatibilityModeLabel(result.mode), result.message
                )
            }
            val readText = if (result.readOk) {
                uiString(R.string.nfc_compat_read_ok)
            } else {
                uiString(R.string.nfc_compat_read_failed)
            }
            val writeText = if (includeWrite) {
                if (result.writeOk) {
                    uiString(R.string.nfc_compat_write_ok)
                } else {
                    uiString(R.string.nfc_compat_write_failed)
                }
            } else {
                ""
            }
            uiString(R.string.nfc_compat_result_summary, nfcCompatibilityModeLabel(result.mode), readText, writeText, result.durationMs)
        }

        val message = if (successful != null) {
            uiString(R.string.nfc_compat_success_format, nfcCompatibilityModeLabel(successful), summary)
        } else if (includeWrite && results.any { it.readOk }) {
            uiString(R.string.nfc_compat_write_no_reliable_mode_format, summary)
        } else {
            uiString(R.string.nfc_compat_no_available_mode_format, summary)
        }
        return NfcTestOutcome(message, successful)
    }

    private fun testNfcCompatibilityMode(
        tag: Tag,
        uid: ByteArray,
        config: NfcCompatibilityConfig,
        includeWrite: Boolean
    ): NfcCompatibilityTestResult {
        val startedAt = android.os.SystemClock.elapsedRealtime()
        var connected = false
        val mifare = MifareClassic.get(tag) ?: return NfcCompatibilityTestResult(
            mode = config.mode,
            readOk = false,
            writeOk = false,
            durationMs = 0L,
            message = uiString(R.string.nfc_compat_result_no_mifare)
        )
        return try {
            mifare.connect()
            connected = true
            MifareClassicSession.applyTimeout(mifare, config.mifareTimeoutMs)
            if (config.postConnectDelayMs > 0) Thread.sleep(config.postConnectDelayMs)

            val ffKey = ByteArray(6) { 0xFF.toByte() }
            val bambuKeys = deriveBambuKeys(uid)
            logDebug("NFC compatibility mode=${config.mode} postKeyDelay=${config.postKeyDerivationDelayMs}ms")
            if (config.postKeyDerivationDelayMs > 0) {
                Thread.sleep(config.postKeyDerivationDelayMs)
            }
            val sector = if (mifare.sectorCount > 1) 1 else 0
            val keys = bambuKeys.getOrNull(sector)
            val auth = MifareClassicSession.authenticateSectorWithRetryDetailed(
                mifare = mifare,
                sectorIndex = sector,
                keysA = listOf(keys?.first, ffKey),
                keysB = listOf(keys?.second, ffKey),
                retryCount = config.authRetryCount,
                reconnectDelayMs = config.reconnectDelayMs,
                keyOrder = MifareClassicSession.KeyOrder.INTERLEAVED_BY_INDEX,
                ensureConnectedBeforeAttempt = true,
                reconnectAfterFailedAttempt = config.reconnectAfterFailedAuth,
                mifareTimeoutMs = config.mifareTimeoutMs,
                postConnectDelayMs = config.postConnectDelayMs,
                throwOnStaleTag = true
            )
            if (auth !is MifareClassicSession.AuthResult.Success) {
                return NfcCompatibilityTestResult(
                    mode = config.mode,
                    readOk = false,
                    writeOk = false,
                    durationMs = android.os.SystemClock.elapsedRealtime() - startedAt,
                    message = uiString(R.string.nfc_compat_result_auth_failed),
                    staleTag = auth is MifareClassicSession.AuthResult.StaleTag,
                    failureStage = NfcReadFailureStage.AUTH
                )
            }

            val dataBlock = mifare.sectorToBlock(sector) + if (sector == 0) 1 else 0
            val original = readCompatibilityBlock(mifare, dataBlock, config)
                ?: return NfcCompatibilityTestResult(
                    mode = config.mode,
                    readOk = false,
                    writeOk = false,
                    durationMs = android.os.SystemClock.elapsedRealtime() - startedAt,
                    message = uiString(R.string.nfc_compat_result_read_failed),
                    failureStage = NfcReadFailureStage.READ
                )

            val writeOk = if (includeWrite && pendingNfcCompatibilityTest == PendingNfcCompatibilityTest.WRITE_VERIFY) {
                writeCompatibilityBlock(mifare, dataBlock, original, config)
            } else {
                false
            }

            NfcCompatibilityTestResult(
                mode = config.mode,
                readOk = true,
                writeOk = writeOk,
                durationMs = android.os.SystemClock.elapsedRealtime() - startedAt
            )
        } catch (e: Exception) {
            NfcCompatibilityTestResult(
                mode = config.mode,
                readOk = false,
                writeOk = false,
                durationMs = android.os.SystemClock.elapsedRealtime() - startedAt,
                message = uiString(
                    when (MifareClassicSession.classifyError(e)) {
                        MifareClassicSession.NfcErrorKind.TRANSCEIVE_FAILED -> R.string.bambu_nfc_cause_transceive
                        MifareClassicSession.NfcErrorKind.IO_ERROR -> R.string.bambu_nfc_cause_io
                        else -> R.string.bambu_nfc_cause_unknown
                    }
                ),
                staleTag = MifareClassicSession.isStaleTagException(e),
                failureStage = if (connected) null else NfcReadFailureStage.CONNECT
            )
        } finally {
            try {
                mifare.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun readCompatibilityBlock(
        mifare: MifareClassic,
        blockIndex: Int,
        config: NfcCompatibilityConfig
    ): ByteArray? {
        for (attempt in 0..config.blockRetryCount) {
            try {
                val raw = mifare.readBlock(blockIndex)
                return when {
                    raw.size == 16 -> raw
                    raw.size > 16 -> raw.copyOf(16)
                    else -> null
                }
            } catch (e: Exception) {
                if (MifareClassicSession.isStaleTagException(e)) throw e
                if (attempt < config.blockRetryCount && config.readInterBlockDelayMs > 0) {
                    Thread.sleep(config.readInterBlockDelayMs)
                }
            }
        }
        return null
    }

    private fun writeCompatibilityBlock(
        mifare: MifareClassic,
        blockIndex: Int,
        data: ByteArray,
        config: NfcCompatibilityConfig
    ): Boolean {
        for (attempt in 0..config.blockRetryCount) {
            try {
                if (config.writeInterBlockDelayMs > 0) Thread.sleep(config.writeInterBlockDelayMs)
                if (pendingNfcCompatibilityTest != PendingNfcCompatibilityTest.WRITE_VERIFY) return false
                mifare.writeBlock(blockIndex, data)
                if (config.writeVerificationDelayMs > 0) Thread.sleep(config.writeVerificationDelayMs)
                val readBack = readCompatibilityBlock(mifare, blockIndex, config)
                if (readBack != null && readBack.contentEquals(data)) {
                    return true
                }
            } catch (e: Exception) {
                if (MifareClassicSession.isStaleTagException(e)) throw e
                if (attempt < config.blockRetryCount && config.writeInterBlockDelayMs > 0) {
                    Thread.sleep(config.writeInterBlockDelayMs)
                }
            }
        }
        return false
    }

    private fun authenticateSectorWithRetry(
        mifare: MifareClassic,
        sectorIndex: Int,
        keysA: List<ByteArray?>,
        keysB: List<ByteArray?>
    ): Boolean {
        return MifareClassicSession.authenticateSectorWithRetry(
            mifare = mifare,
            sectorIndex = sectorIndex,
            keysA = keysA,
            keysB = keysB,
            retryCount = nfcCompatibilityConfig.authRetryCount,
            reconnectDelayMs = nfcCompatibilityConfig.reconnectDelayMs,
            keyOrder = MifareClassicSession.KeyOrder.ALL_A_THEN_ALL_B,
            ensureConnectedBeforeAttempt = true,
            mifareTimeoutMs = nfcCompatibilityConfig.mifareTimeoutMs,
            postConnectDelayMs = nfcCompatibilityConfig.postConnectDelayMs
        )
    }

    private fun writeBlockWithRetry(
        mifare: MifareClassic,
        blockIndex: Int,
        data: ByteArray,
        prepareBlock: (() -> Boolean)? = null
    ): Boolean {
        for (attempt in 0..nfcCompatibilityConfig.blockRetryCount) {
            try {
                if (!ensureMifareClassicConnected(mifare)) {
                    continue
                }
                if (prepareBlock != null && !prepareBlock()) return false
                if (nfcCompatibilityConfig.interBlockDelayMs > 0) {
                    Thread.sleep(nfcCompatibilityConfig.interBlockDelayMs)
                }
                mifare.writeBlock(blockIndex, data)
                if (nfcCompatibilityConfig.writeVerificationDelayMs > 0) {
                    Thread.sleep(nfcCompatibilityConfig.writeVerificationDelayMs)
                }
                if (!nfcCompatibilityConfig.verifyEachWriteBlock || isMifareTrailerBlock(mifare, blockIndex)) {
                    return true
                }
                val readBack = try {
                    mifare.readBlock(blockIndex)
                } catch (e: Exception) {
                    if (MifareClassicSession.isStaleTagException(e)) throw e
                    null
                }?.let { raw ->
                    when {
                        raw.size == 16 -> raw
                        raw.size > 16 -> raw.copyOf(16)
                        else -> null
                    }
                }
                if (readBack != null && readBack.contentEquals(data)) {
                    return true
                }
            } catch (e: Exception) {
                if (MifareClassicSession.isStaleTagException(e)) throw e
                if (!mifare.isConnected) {
                    reconnectMifareClassic(mifare)
                    if (prepareBlock == null) return false
                }
            }
        }
        return false
    }

    private fun isMifareTrailerBlock(mifare: MifareClassic, blockIndex: Int): Boolean {
        return try {
            val sector = mifare.blockToSector(blockIndex)
            val firstBlock = mifare.sectorToBlock(sector)
            blockIndex == firstBlock + mifare.getBlockCountInSector(sector) - 1
        } catch (_: Exception) {
            false
        }
    }

    private fun readBlockWithRetry(
        mifare: MifareClassic,
        blockIndex: Int,
        prepareBlock: (() -> Boolean)? = null
    ): ByteArray? {
        for (attempt in 0..nfcCompatibilityConfig.blockRetryCount) {
            try {
                if (!ensureMifareClassicConnected(mifare)) {
                    continue
                }
                if (prepareBlock != null && !prepareBlock()) return null
                val raw = mifare.readBlock(blockIndex)
                return when {
                    raw.size == 16 -> raw
                    raw.size > 16 -> raw.copyOf(16)
                    else -> null
                }
            } catch (e: Exception) {
                if (MifareClassicSession.isStaleTagException(e)) throw e
                reconnectMifareClassic(mifare)
            }
        }
        return null
    }

    private fun ensureMifareClassicConnected(mifare: MifareClassic): Boolean {
        return MifareClassicSession.ensureConnected(
            mifare = mifare,
            reconnectDelayMs = nfcCompatibilityConfig.reconnectDelayMs,
            mifareTimeoutMs = nfcCompatibilityConfig.mifareTimeoutMs,
            postConnectDelayMs = nfcCompatibilityConfig.postConnectDelayMs,
            throwOnStaleTag = true
        )
    }

    private fun reconnectMifareClassic(mifare: MifareClassic): Boolean {
        return MifareClassicSession.reconnect(
            mifare = mifare,
            reconnectDelayMs = nfcCompatibilityConfig.reconnectDelayMs,
            mifareTimeoutMs = nfcCompatibilityConfig.mifareTimeoutMs,
            postConnectDelayMs = nfcCompatibilityConfig.postConnectDelayMs,
            throwOnStaleTag = true
        )
    }

    private fun deriveWriteKeys(uid: ByteArray, info: ByteArray): List<ByteArray> {
        val prk = hkdfExtractForWrite(WRITE_HKDF_SALT, uid)
        val okm = hkdfExpandForWrite(prk, info, WRITE_KEY_LENGTH_BYTES * WRITE_SECTOR_COUNT)
        val keys = ArrayList<ByteArray>(WRITE_SECTOR_COUNT)
        for (i in 0 until WRITE_SECTOR_COUNT) {
            val start = i * WRITE_KEY_LENGTH_BYTES
            keys.add(okm.copyOfRange(start, start + WRITE_KEY_LENGTH_BYTES))
        }
        return keys
    }

    private fun hkdfExtractForWrite(salt: ByteArray, ikm: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        return mac.doFinal(ikm)
    }

    private fun hkdfExpandForWrite(prk: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val hashLen = mac.macLength
        val blocks = ceil(length.toDouble() / hashLen.toDouble()).toInt()
        var t = ByteArray(0)
        val output = java.io.ByteArrayOutputStream()
        for (i in 1..blocks) {
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(t)
            mac.update(info)
            mac.update(i.toByte())
            t = mac.doFinal()
            output.write(t)
        }
        return output.toByteArray().copyOf(length)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val result = ByteArray(clean.length / 2)
        var i = 0
        while (i < clean.length) {
            result[i / 2] = clean.substring(i, i + 2).toInt(16).toByte()
            i += 2
        }
        return result
    }

    private fun initTts() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
        ttsLocale = null
        tts = TextToSpeech(applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val language = resources.configuration.locales[0]
                val locales = listOf(language, Locale.forLanguageTag(language.language), Locale.ENGLISH).distinct()
                for (locale in locales) {
                    val result = tts?.setLanguage(locale) ?: break
                    if (result >= TextToSpeech.LANG_AVAILABLE) {
                        ttsLocale = locale
                        logDebug("语音语言可用: $locale")
                        break
                    }
                }
                if (ttsLocale == null) {
                    logDebug("没有可用的语音语言")
                }
                logDebug("语音引擎初始化完成: $ttsReady，语言就绪: ${ttsLocale != null}")
            } else {
                ttsReady = false
                ttsLocale = null
                logDebug("语音引擎初始化失败")
            }
        }
    }

    private fun maybeSpeakResult(state: NfcUiState) {
        if (!voiceEnabled) {
            return
        }
        if (!ttsReady) {
            return
        }
        val language = ttsLocale ?: return
        val englishFallback = language.language == "en" && resources.configuration.locales[0].language != "en"
        val speech = if (englishFallback) {
            createConfigurationContext(android.content.res.Configuration().apply { setLocale(Locale.ENGLISH) })
        } else this
        val separator = speech.getString(R.string.tts_separator)
        val type = state.displayType.trim()
        val colorName = (if (englishFallback) state.englishColorName else state.displayColorName).trim()
        if (type.isBlank() && colorName.isBlank()) {
            return
        }
        val key = listOf(
            state.uidHex,
            type,
            colorName,
            state.displayColorCode,
            state.displayColorType,
            state.displayColors.joinToString(separator = ",")
        ).joinToString(separator = "|")
        if (key == lastSpokenKey) {
            return
        }
        lastSpokenKey = key
        val parts = ArrayList<String>()
        if (type.isNotBlank()) {
            val speechType = buildSpeechMaterialName(type, separator)
            parts.add(speech.getString(R.string.tts_material_type_format, speechType))
        }
        if (colorName.isNotBlank()) {
            parts.add(speech.getString(R.string.tts_color_format, colorName))
        }
        val message = parts.joinToString(separator)
        if (message.isNotBlank()) {
            logDebug("语音播报内容: $message")
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "scan_result")
        }
    }

    private fun buildSpeechMaterialName(raw: String, separator: String): String {
        val words = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) {
            return ""
        }
        return words.joinToString(separator) { word ->
            if (isAllUppercaseWord(word)) {
                val letters = word.filter { it.isLetterOrDigit() }
                if (letters.isBlank()) {
                    word
                } else {
                    letters.map { it.lowercaseChar().toString() }.joinToString(separator)
                }
            } else {
                word
            }
        }
    }

    private fun isAllUppercaseWord(word: String): Boolean {
        var hasLetter = false
        for (ch in word) {
            if (ch in 'a'..'z') {
                return false
            }
            if (ch in 'A'..'Z') {
                hasLetter = true
            }
        }
        return hasLetter
    }

    private fun readTag(tag: Tag): NfcUiState {
        latestRawTagData = null
        // 第一阶段：仅做读卡，返回原始块数据，不做业务解析。
        // 开启自动共享时强制读取全部扇区，确保上传数据完整。
        // 识别页读取使用高速无重试配置，最大化读卡速度；写入/校验仍用用户档位。
        val rawResult = NfcTagReader.readRaw(
            tag = tag,
            readAllSectors = readAllSectors || autoShareTag,
            context = this,
            compatibilityConfig = NfcCompatibilityConfig.fastRead(),
            logger = ::logDebug,
            appendLog = { level, message -> LogCollector.append(applicationContext, level, message) }
        )

        return when (rawResult) {
            is RawTagReadResult.Success -> {
                // 成功后先缓存到临时变量，解析流程只依赖该临时变量。
                latestRawTagData = rawResult.data
                if (readAllSectors) {
                    // 按配置导出全部扇区原始数据（调试/排障用途）。
                    saveAllSectorsData(
                        uidHex = rawResult.data.uidHex,
                        rawBlocks = rawResult.data.rawBlocks,
                        sectorKeys = rawResult.data.sectorKeys
                    )
                }
                if (saveKeysToFile) {
                    saveSectorKeysToFile(
                        uidHex = rawResult.data.uidHex,
                        sectorKeys = rawResult.data.sectorKeys
                    )
                }
                // 第二阶段：独立解析与入库。
                parseLatestRawTagData()
            }

            is RawTagReadResult.Failure -> {
                // 读卡失败直接映射为 UI 状态，不进入解析流程。
                when (rawResult.reason) {
                    RawTagReadFailureReason.UID_MISSING -> NfcUiState(
                        status = uiString(R.string.status_uid_missing)
                    )

                    RawTagReadFailureReason.MIFARE_UNSUPPORTED -> NfcUiState(
                        status = uiString(R.string.error_mifare_unsupported),
                        uidHex = rawResult.uidHex,
                        keyA0Hex = rawResult.keyA0Hex,
                        keyB0Hex = rawResult.keyB0Hex,
                        keyA1Hex = rawResult.keyA1Hex,
                        keyB1Hex = rawResult.keyB1Hex,
                        error = uiString(R.string.error_mifare_unsupported)
                    )

                    RawTagReadFailureReason.EXCEPTION -> NfcUiState(
                        status = uiString(if (rawResult.staleTag) R.string.status_nfc_retap else R.string.status_read_failed),
                        uidHex = rawResult.uidHex,
                        keyA0Hex = rawResult.keyA0Hex,
                        keyB0Hex = rawResult.keyB0Hex,
                        keyA1Hex = rawResult.keyA1Hex,
                        keyB1Hex = rawResult.keyB1Hex,
                        error = rawResult.message.ifBlank { uiString(R.string.error_read_exception) }
                    )
                }
            }
        }
    }

    private fun parseLatestRawTagData(): NfcUiState {
        // 解析函数只从临时变量取数据，避免与读卡层耦合。
        val rawData = latestRawTagData ?: return NfcUiState(
            status = uiString(R.string.status_read_failed),
            error = uiString(R.string.error_read_exception)
        )

        // 执行解析 + 入库，返回结构化展示数据。
        val processed = NfcTagProcessor.parseAndPersist(
            context = this,
            rawData = rawData,
            dbHelper = filamentDbHelper,
            defaultRemainingPercent = DEFAULT_REMAINING_PERCENT.toFloat(),
            logger = ::logDebug,
            appendLog = { level, message -> LogCollector.append(applicationContext, level, message) }
        )

        // 依据原始读卡错误与有效块情况，统一生成最终状态文案。
        val status = when {
            rawData.errors.isEmpty() -> uiString(R.string.status_read_success)
            processed.blockHexes.any { it.isNotBlank() } -> uiString(R.string.status_read_partial)
            else -> uiString(R.string.status_read_failed)
        }
        if (rawData.errors.isNotEmpty()) {
            logDebug("读取错误: ${rawData.errors.joinToString(separator = "; ")}")
        }

        val extraFields = if (processed.trayUidHex.isNotBlank()) {
            val db = filamentDbHelper?.readableDatabase
            db?.let { filamentDbHelper?.getTrayExtraFields(it, processed.trayUidHex) } ?: Pair("", "")
        } else Pair("", "")

        return NfcUiState(
            status = status,
            uidHex = rawData.uidHex,
            keyA0Hex = rawData.keyA0Hex,
            keyB0Hex = rawData.keyB0Hex,
            keyA1Hex = rawData.keyA1Hex,
            keyB1Hex = rawData.keyB1Hex,
            blockHexes = processed.blockHexes,
            parsedFields = processed.parsedFields,
            displayType = processed.displayData.type,
            displayDetailedType = processed.displayData.detailedType,
            displayColorName = CatalogNames.color(
                processed.materialId, processed.displayData.colorCode,
                processed.displayData.colorName, processed.displayData.colorNameEn
            ),
            englishColorName = processed.displayData.colorNameEn,
            displayColorCode = processed.displayData.colorCode,
            displayFilaColorCode = processed.displayData.filaColorCode,
            displayColorType = processed.displayData.colorType,
            displayColors = processed.displayData.colorValues,
            secondaryFields = processed.displayData.secondaryFields,
            trayUidHex = processed.trayUidHex,
            remainingPercent = processed.remainingPercent,
            remainingGrams = processed.remainingGrams,
            totalWeightGrams = processed.totalWeightGrams,
            originalMaterial = extraFields.first,
            notes = extraFields.second,
            error = rawData.errors.joinToString(separator = uiString(R.string.nfc_compat_summary_separator))
        )
    }
}


private fun ByteArray.toHex(): String =
    joinToString(separator = "") { "%02X".format(Locale.US, it) }
