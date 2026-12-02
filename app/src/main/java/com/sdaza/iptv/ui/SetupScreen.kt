package com.sdaza.iptv.ui

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sdaza.iptv.data.DEFAULT_USER_AGENT
import com.sdaza.iptv.data.PlaylistSource
import com.sdaza.iptv.data.SourceType
import com.sdaza.iptv.ui.theme.Palette

@Composable
fun SetupScreen(vm: MainViewModel) {
    val existing = vm.source
    var type by rememberSaveable { mutableStateOf(existing?.type ?: SourceType.M3U) }
    var m3uUrl by rememberSaveable { mutableStateOf(existing?.takeIf { it.type == SourceType.M3U }?.url.orEmpty()) }
    var server by rememberSaveable { mutableStateOf(existing?.takeIf { it.type == SourceType.XTREAM }?.url.orEmpty()) }
    var username by rememberSaveable { mutableStateOf(existing?.username.orEmpty()) }
    var password by rememberSaveable { mutableStateOf(existing?.password.orEmpty()) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var epgUrl by rememberSaveable { mutableStateOf(existing?.epgUrl.orEmpty()) }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var userAgent by rememberSaveable { mutableStateOf(existing?.userAgent.orEmpty()) }
    var liveOnly by rememberSaveable { mutableStateOf(existing?.liveOnly ?: true) }
    var advanced by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = existing != null) { vm.back() }

    val canSubmit = !vm.loadingPlaylist && when (type) {
        SourceType.M3U -> m3uUrl.isNotBlank()
        SourceType.XTREAM -> server.isNotBlank() && username.isNotBlank() && password.isNotBlank()
    }

    fun submit() {
        if (!canSubmit) return
        val draft = PlaylistSource(
            type = type,
            name = name.trim(),
            url = (if (type == SourceType.M3U) m3uUrl else server).trim(),
            username = if (type == SourceType.XTREAM) username.trim() else "",
            password = if (type == SourceType.XTREAM) password else "",
            epgUrl = epgUrl.trim(),
            userAgent = userAgent.trim(),
            liveOnly = liveOnly,
        )
        vm.saveSource(draft.copy(name = draft.name.ifBlank { draft.host }))
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .systemBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            if (existing != null) {
                IconButton(onClick = { vm.back() }, modifier = Modifier.padding(bottom = 8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            } else {
                Spacer(Modifier.height(32.dp))
            }
            Icon(Icons.Outlined.LiveTv, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(16.dp))
            Text(
                if (existing == null) "Add your playlist" else "Edit playlist",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Paste the M3U link from your IPTV provider, or sign in with Xtream Codes.",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(24.dp))

            SegmentedToggle(
                options = listOf("M3U link", "Xtream Codes"),
                selected = type.ordinal,
                onSelect = { type = SourceType.entries[it] },
            )
            Spacer(Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (type) {
                    SourceType.M3U -> Field(
                        label = "Playlist URL",
                        value = m3uUrl,
                        onValueChange = { m3uUrl = it },
                        placeholder = "http://provider.com/get.php?…",
                        keyboardType = KeyboardType.Uri,
                    )
                    SourceType.XTREAM -> {
                        Field(
                            label = "Server",
                            value = server,
                            onValueChange = { server = it },
                            placeholder = "http://provider.com:8080",
                            keyboardType = KeyboardType.Uri,
                        )
                        Field(label = "Username", value = username, onValueChange = { username = it }, spaces = false)
                        val showPasswordButton = remember { FocusRequester() }
                        Field(
                            label = "Password",
                            value = password,
                            onValueChange = { password = it },
                            keyboardType = KeyboardType.Password,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.focusRequester(showPasswordButton),
                                ) {
                                    Icon(
                                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (showPassword) "Hide password" else "Show password",
                                    )
                                }
                            },
                            // Inside the field, the button isn't to its right for a remote to find on its own.
                            right = showPasswordButton,
                            onSpoken = {
                                password = it
                                showPassword = true
                            },
                        )
                    }
                }
                Field(
                    label = "TV guide (EPG) URL · optional",
                    value = epgUrl,
                    onValueChange = { epgUrl = it },
                    placeholder = if (type == SourceType.XTREAM) "Detected automatically" else "Uses the playlist's guide if empty",
                    keyboardType = KeyboardType.Uri,
                )
            }

            TextButton(onClick = { advanced = !advanced }, modifier = Modifier.padding(top = 4.dp)) {
                Text(if (advanced) "Hide advanced options" else "Advanced options")
            }
            if (advanced) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Field(label = "Name", value = name, onValueChange = { name = it }, placeholder = "My IPTV")
                    Field(
                        label = "User agent",
                        value = userAgent,
                        onValueChange = { userAgent = it },
                        placeholder = DEFAULT_USER_AGENT,
                    )
                    if (type == SourceType.M3U) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { liveOnly = !liveOnly },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = liveOnly, onCheckedChange = { liveOnly = it })
                            Column {
                                Text("Live TV only", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Skip movies and series in the playlist",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = ::submit,
                enabled = canSubmit,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                if (vm.loadingPlaylist) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Load channels")
                }
            }
            vm.setupError?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * A field of the form; on TV with a button beside it to say what goes in it. [spaces]: whether its value can have them,
 * or else speech's drop out, as from an address or a password spelled out.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Field(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    right: FocusRequester? = null,
    spaces: Boolean = keyboardType != KeyboardType.Uri && keyboardType != KeyboardType.Password,
    onSpoken: (String) -> Unit = onValueChange,
) {
    val inView = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    // On TV the keyboard comes up over a field that already has the focus (see keyboardOnCenter), and the form doesn't
    // scroll it into view of itself.
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboard) {
        if (focused && keyboard > 0) inView.bringIntoView()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = if (placeholder != null) {
                { Text(placeholder, color = Palette.TextMuted) }
            } else {
                null
            },
            trailingIcon = trailingIcon,
            singleLine = true,
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
            modifier = Modifier
                .weight(1f)
                .bringIntoViewRequester(inView)
                .onFocusChanged { focused = it.isFocused }
                .then(if (right != null) Modifier.focusProperties { this.right = right } else Modifier)
                .keyboardOnCenter(),
        )
        if (isTelevision()) {
            SpeechButton(label.substringBefore(" · ")) { said ->
                onSpoken(if (spaces) said.trim() else said.filterNot(Char::isWhitespace))
            }
        }
    }
}

/** Fills in a field from what's said to the voice input the device comes with; nothing shows where it has none. */
@Composable
private fun SpeechButton(what: String, onSpoken: (String) -> Unit) {
    val context = LocalContext.current
    val listen = remember(what) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, what)
    }
    val available = remember(listen) { listen.resolveActivity(context.packageManager) != null }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onSpoken)
    }
    if (!available) return
    IconButton(onClick = { runCatching { launcher.launch(listen) } }, modifier = Modifier.padding(start = 4.dp)) {
        Icon(Icons.Outlined.Mic, contentDescription = "Say the $what")
    }
}