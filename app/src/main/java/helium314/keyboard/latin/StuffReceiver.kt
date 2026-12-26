// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.UserDictionary.Words
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import helium314.keyboard.keyboard.gif.GifSearchActivity
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.emoji.EmojiSearchActivity
import helium314.keyboard.latin.dictionary.ExpandableDictionaryUtils
import helium314.keyboard.latin.dictionary.UserBinaryDictionary
import helium314.keyboard.latin.dictionary.contacts.ContactsUtils
import helium314.keyboard.latin.permissions.PermissionsUtil
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.AppsUtils
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.FoldableUtils.FoldableObserver
import helium314.keyboard.latin.utils.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class StuffReceiver(private val latinIME: LatinIME) {
    private val emojiReturn = EmojiSearchReturn()
    private var lastSearchId = 0L
    private val gifReturn = GifSearchReturn()
    private var lastGifId = 0L
    private var editorRestored = false

    private fun currentEditor(): EmojiSearchReturn.Editor? {
        val info = latinIME.currentInputEditorInfo ?: return null
        if (EmojiSearchActivity.isSearchField(info) || latinIME.currentInputConnection == null) return null
        val connection = latinIME.mInputLogic.mConnection
        return EmojiSearchReturn.Editor(info.packageName ?: return null, info.fieldId, info.fieldName,
            info.inputType, connection.expectedSelectionStart, connection.expectedSelectionEnd)
    }

    fun beginEmojiSearch(): Long {
        val editor = currentEditor() ?: return 0
        editorRestored = false
        lastSearchId = SystemClock.elapsedRealtimeNanos()
        emojiReturn.begin(lastSearchId, editor)
        return lastSearchId
    }

    fun beginGifSearch(): Long {
        val editor = currentEditor() ?: return 0
        lastGifId = SystemClock.elapsedRealtimeNanos()
        gifReturn.begin(lastGifId, editor)
        return lastGifId
    }

    fun onEditorReady() {
        val editor = currentEditor()
        if (emojiReturn.active && editor != null) {
            editorRestored = true
            deliverEmojiResult(editor)
        }
        if (gifReturn.active && editor != null) deliverGifResult(editor)
    }

    private fun deliverGifResult(editor: EmojiSearchReturn.Editor) {
        val result = gifReturn.take(editor) ?: return
        val path = result.path ?: return
        val file = java.io.File(path)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(latinIME, latinIME.packageName + ".gifprovider", file)
        latinIME.commitGif(uri)
    }

    private val gifSearchReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != GifSearchActivity.GIF_SEARCH_DONE_ACTION) return
            val id = intent.getLongExtra(GifSearchActivity.REQUEST_KEY, 0)
            val result = GifSearchReturn.Result(intent.getStringExtra(GifSearchActivity.GIF_PATH_KEY))
            if (!gifReturn.receive(id, result)) return
            currentEditor()?.let { deliverGifResult(it) }
            // Coming back from the overlay activity does not always re-show the keyboard by itself.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                latinIME.mHandler.postDelayed({ latinIME.requestShowSelf(0) }, 650)
            }
        }
    }

    private fun deliverEmojiResult(editor: EmojiSearchReturn.Editor) {
        val result = emojiReturn.take(editor) ?: return
        if (result.closeKeyboard) {
            latinIME.requestHideSelf(0)
            return
        }
        result.emoji?.let { latinIME.onTextInput(it) }
        val request = lastSearchId
        // Let the restored input view finish laying out before changing palettes.
        latinIME.mHandler.postDelayed({
            if (lastSearchId == request && latinIME.currentInputEditorInfo?.packageName == editor.packageName &&
                latinIME.currentInputEditorInfo?.fieldId == editor.fieldId && !latinIME.isEmojiSearch) {
                KeyboardSwitcher.getInstance().setEmojiKeyboard()
            }
        }, 100)
    }

    private val emojiSearchReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != EmojiSearchActivity.EMOJI_SEARCH_DONE_ACTION) return
            val id = intent.getLongExtra(EmojiSearchActivity.REQUEST_KEY, 0)
            val result = EmojiSearchReturn.Result(intent.getStringExtra(EmojiSearchActivity.EMOJI_KEY),
                intent.getBooleanExtra(EmojiSearchActivity.IME_CLOSED_KEY, false))
            if (!emojiReturn.receive(id, result)) return
            latinIME.mHandler.postDelayed({ emojiReturn.expire(id) }, 2_000)
            if (editorRestored) currentEditor()?.let { deliverEmojiResult(it) }
        }
    }

    private var appsReceiver: BroadcastReceiver? = null
    private var foldableObserver: FoldableObserver? = null
    private var personalDictObserver: ContentObserver? = null
    private var contactsObserver: ContentObserver? = null

    fun register(context: Context) {
        context.registerReceiver(ringerModeChangeReceiver, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION))

        ContextCompat.registerReceiver(context, emojiSearchReceiver, IntentFilter(EmojiSearchActivity.EMOJI_SEARCH_DONE_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)

        ContextCompat.registerReceiver(context, gifSearchReceiver, IntentFilter(GifSearchActivity.GIF_SEARCH_DONE_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            context.registerReceiver(restartAfterDeviceUnlockReceiver, IntentFilter(Intent.ACTION_USER_UNLOCKED))

        if (FoldableUtils.isFoldable)
            foldableObserver = FoldableObserver(context)

        updateDictionaryObservers(context)
    }

    fun unregisterAll(context: Context) {
        context.unregisterReceiver(ringerModeChangeReceiver)
        foldableObserver?.unregister(context)
        foldableObserver = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            context.unregisterReceiver(restartAfterDeviceUnlockReceiver)
        context.unregisterReceiver(emojiSearchReceiver)
        context.unregisterReceiver(gifSearchReceiver)
        gifReturn.expire(lastGifId)
        unregisterAppsReceiver(context)
        unregisterPersonalDictObserver(context)
        unregisterContactsObserver(context)
    }

    fun updateDictionaryObservers(context: Context) {
        if (Settings.getValues().mUseAppsDictionary) registerAppsReceiver(context)
        else unregisterAppsReceiver(context)

        if (Settings.getValues().mUsePersonalizedDicts) registerPersonalDictObserver(context)
        else unregisterPersonalDictObserver(context)

        if (Settings.getValues().mUseContactsDictionary) registerContactsObserver(context)
        else unregisterContactsObserver(context)
    }

    private fun registerAppsReceiver(context: Context) {
        if (appsReceiver != null) return
        val appsFilter = IntentFilter(Intent.ACTION_PACKAGE_ADDED)
        appsFilter.addAction(Intent.ACTION_PACKAGE_REMOVED)
        appsFilter.addDataScheme(SCHEME_PACKAGE)
        appsReceiver = Companion.appsReceiver
        context.registerReceiver(appsReceiver, appsFilter)
    }

    private fun unregisterAppsReceiver(context: Context) {
        if (appsReceiver == null) return
        context.unregisterReceiver(appsReceiver)
        appsReceiver = null
    }

    private fun registerPersonalDictObserver(context: Context) {
        if (personalDictObserver != null) return
        personalDictObserver = Companion.personalDictObserver
        context.contentResolver.registerContentObserver(Words.CONTENT_URI, true, Companion.personalDictObserver)
    }

    private fun unregisterPersonalDictObserver(context: Context) {
        if (personalDictObserver == null) return
        context.contentResolver.unregisterContentObserver(personalDictObserver!!)
        personalDictObserver = null
    }

    private fun registerContactsObserver(context: Context) {
        if (contactsObserver != null || !PermissionsUtil.checkAllPermissionsGranted(context, Manifest.permission.READ_CONTACTS))
            return
        contactsObserver = ContactsObserver(context)
        context.contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, contactsObserver!!)
    }

    private fun unregisterContactsObserver(context: Context) {
        if (contactsObserver == null) return
        context.contentResolver.unregisterContentObserver(contactsObserver!!)
        contactsObserver = null
    }

    private inner class ContactsObserver(val context: Context): ContentObserver(null) {
        override fun onChange(self: Boolean, uri: Uri?) {
            scope.launch {
                if (PermissionsUtil.checkAllPermissionsGranted(context, Manifest.permission.READ_CONTACTS))
                    ContactsUtils.onContactsChanged(context)
                else unregisterContactsObserver(context)
            }
        }
    }

    companion object {
        private val TAG = StuffReceiver::class.java.simpleName
        // The name of the scheme used by the Package Manager to warn of a new package installation, replacement or removal.
        private const val SCHEME_PACKAGE: String = "package"
        private val scope = CoroutineScope(Dispatchers.IO)

        private val ringerModeChangeReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val action: String? = intent.action
                if (AudioManager.RINGER_MODE_CHANGED_ACTION == action) {
                    var dnd: Boolean
                    try {
                        dnd = android.provider.Settings.Global.getInt(context.contentResolver, "zen_mode") != 0
                    } catch (_: android.provider.Settings.SettingNotFoundException) {
                        dnd = false
                        Log.w(TAG, "zen_mode setting not found, assuming disabled")
                    }
                    Log.i(TAG, "ringer mode changed, zen_mode on: $dnd")
                    AudioAndHapticFeedbackManager.getInstance().onRingerModeChanged(dnd)
                }
            }
        }

        private val restartAfterDeviceUnlockReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent) {
                val action = intent.action
                // Restart the keyboard if credential encrypted storage is unlocked. This reloads the
                // dictionary and other data from credential-encrypted storage (with the onCreate()
                // method).
                if (Intent.ACTION_USER_UNLOCKED == action) {
                    val myPid = Process.myPid()
                    Log.i(TAG, "Killing my process: pid=$myPid")
                    Process.killProcess(myPid)
                } else {
                    Log.e(TAG, "Unexpected intent $intent")
                }
            }
        }

        private val appsReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                if (intent?.getBooleanExtra(Intent.EXTRA_REPLACING, false) != true)
                    scope.launch { AppsUtils.onAppsChanged(context.packageManager) }
            }
        }

        private val personalDictObserver = object : ContentObserver(null) {
            override fun onChange(self: Boolean, uri: Uri?) {
                // just always reload
                ExpandableDictionaryUtils.setNeedsUpdate(UserBinaryDictionary.NAME)
            }
        }
    }
}
