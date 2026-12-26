// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.gif

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PlatformImeOptions
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.keyboard.KeyboardTypeface
import helium314.keyboard.latin.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Sits above the keyboard like EmojiSearchActivity and sends the chosen GIF back to the IME. */
class GifSearchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GifPicker() }
    }

    companion object {
        const val GIF_SEARCH_DONE_ACTION = "GIF_SEARCH_DONE"
        const val REQUEST_KEY = "GIF_SEARCH_REQUEST"
        const val GIF_PATH_KEY = "GIF_PATH"
        private const val PRIVATE_IME_OPTIONS_PREFIX = "helium314.keyboard.keyboard.emoji.search"
        fun encodePrivateImeOptions(height: Int) = "$PRIVATE_IME_OPTIONS_PREFIX.$height,"
    }
}

private const val TAG = "GifSearch"

@Composable
private fun GifPicker() {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val dark = isSystemInDarkTheme()
    val panel = if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    val foreground = if (dark) Color(0xFFFFFFFF) else Color(0xFF000000)
    val muted = Color(0xFF8E8E93)
    val fieldBackground = if (dark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val fontFamily = remember { KeyboardTypeface.customFontFamily() }

    var heightDp by remember { mutableStateOf(0.dp) }
    var heightPx by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf(TextFieldValue("")) }
    var results by remember { mutableStateOf<List<GifResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(query.text, retry) {
        if (!KlipyGifs.isConfigured) {
            error = context.getString(R.string.gif_search_missing_key)
            return@LaunchedEffect
        }
        loading = true
        error = null
        if (query.text.isNotBlank()) delay(350)
        try {
            results = if (query.text.isBlank()) KlipyGifs.trending() else KlipyGifs.search(query.text.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "loading GIFs failed", e)
            error = context.getString(R.string.gif_search_error)
        }
        loading = false
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Surface(Modifier.fillMaxSize(), color = Color(0x80000000)) {
        Column(
            Modifier.fillMaxSize().clickable { activity?.finish() }
                .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets(bottom = heightDp))),
            verticalArrangement = Arrangement.Bottom
        ) {
            val density = LocalDensity.current
            Column(
                Modifier.fillMaxWidth().wrapContentHeight().background(panel)
                    .clickable(enabled = false) {}
                    .onGloballyPositioned {
                        heightPx = it.size.height
                        heightDp = with(density) { it.size.height.toDp() }
                    }
                    .padding(horizontal = 12.dp).padding(top = 6.dp, bottom = 8.dp)
            ) {
                Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { activity?.finish() }) {
                        Icon(painterResource(R.drawable.ic_arrow_back),
                            stringResource(R.string.spoken_description_action_previous), tint = foreground)
                    }
                    Text(stringResource(R.string.gif_search_title), color = foreground,
                        fontFamily = fontFamily, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.gif_powered_by), color = muted, fontSize = 11.sp,
                        fontFamily = fontFamily)
                }
                Box(
                    Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp).clip(RoundedCornerShape(12.dp))
                        .background(fieldBackground).padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (query.text.isEmpty()) {
                        Text(stringResource(R.string.gif_search_placeholder), color = muted, fontFamily = fontFamily)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                        textStyle = TextStyle(color = foreground, fontFamily = fontFamily, fontSize = 16.sp),
                        singleLine = true,
                        cursorBrush = SolidColor(foreground),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search,
                            platformImeOptions = PlatformImeOptions(
                                GifSearchActivity.encodePrivateImeOptions(heightPx))),
                        keyboardActions = KeyboardActions(onSearch = {})
                    )
                }
                Box(Modifier.fillMaxWidth().height(228.dp)) {
                    when {
                        error != null && results.isEmpty() -> Column(
                            Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(error ?: "", color = muted, fontFamily = fontFamily)
                            Text(stringResource(R.string.gif_search_retry), color = foreground,
                                fontFamily = fontFamily,
                                modifier = Modifier.padding(top = 10.dp).clickable { retry++ })
                        }
                        loading && results.isEmpty() -> CircularProgressIndicator(
                            Modifier.align(Alignment.Center).size(28.dp), color = muted, strokeWidth = 2.dp)
                        results.isEmpty() -> Text(stringResource(R.string.gif_search_empty), color = muted,
                            fontFamily = fontFamily, modifier = Modifier.align(Alignment.Center))
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(3), modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(results, key = { it.slug.ifEmpty { it.gifUrl } }) { gif ->
                                GifCell(gif) {
                                    if (saving) return@GifCell
                                    saving = true
                                    scope.launch {
                                        try {
                                            val file = withContext(Dispatchers.IO) { downloadGif(context, gif) }
                                            val request = activity?.intent?.getLongExtra(GifSearchActivity.REQUEST_KEY, 0) ?: 0
                                            context.sendBroadcast(Intent(GifSearchActivity.GIF_SEARCH_DONE_ACTION)
                                                .setPackage(context.packageName)
                                                .putExtra(GifSearchActivity.REQUEST_KEY, request)
                                                .putExtra(GifSearchActivity.GIF_PATH_KEY, file.absolutePath))
                                            activity?.finish()
                                        } catch (e: Exception) {
                                            Log.w(TAG, "saving GIF failed", e)
                                            error = context.getString(R.string.gif_search_error)
                                            saving = false
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GifCell(gif: GifResult, onPick: () -> Unit) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, gif.previewUrl) {
        value = withContext(Dispatchers.IO) { loadBitmap(gif.previewUrl) }
    }
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp))
            .background(Color(0x14000000)).clickable { onPick() }
    ) {
        val image = bitmap
        if (image != null) {
            Image(image, gif.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

private fun openConnection(url: String): HttpURLConnection {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 20_000
    return connection
}

private fun loadBitmap(url: String): ImageBitmap? {
    var connection: HttpURLConnection? = null
    return try {
        connection = openConnection(url)
        if (connection.responseCode != 200) return null
        BitmapFactory.decodeStream(connection.inputStream)?.asImageBitmap()
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}

@Throws(IOException::class)
private fun downloadGif(context: android.content.Context, gif: GifResult): File {
    val dir = File(context.cacheDir, "gifs").apply { mkdirs() }
    dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(19)?.forEach { it.delete() }
    val name = (gif.slug.ifBlank { "gif" }.replace(Regex("[^A-Za-z0-9_-]"), "_")) + ".gif"
    val target = File(dir, name)
    val part = File(dir, name + ".part")
    val connection = openConnection(gif.gifUrl)
    try {
        if (connection.responseCode != 200) throw IOException("GIF HTTP ${connection.responseCode}")
        connection.inputStream.use { input -> part.outputStream().use { output -> input.copyTo(output) } }
        if (part.length() == 0L || part.length() > 25L * 1024 * 1024) {
            part.delete()
            throw IOException("GIF size out of range")
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) throw IOException("cannot save GIF")
        return target
    } finally {
        connection.disconnect()
        if (part.exists()) part.delete()
    }
}
