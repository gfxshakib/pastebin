package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.PasteEntity
import com.example.data.model.PasteExpiration
import com.example.data.model.PasteFormats
import com.example.data.model.PastePrivacy
import com.example.ui.EditorUiState
import com.example.ui.components.ApiKeyMissingBanner
import com.example.ui.components.FormatPickerBottomSheet
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatByteSize
import com.example.ui.components.privacyIcon
import com.example.ui.components.readClipboardText
import com.example.ui.components.sharePasteUrl
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ComposeScreen(
    editorState: EditorUiState,
    isApiKeyConfigured: Boolean,
    isSignedIn: Boolean,
    username: String?,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onFormatChange: (String) -> Unit,
    onPrivacyChange: (PastePrivacy) -> Unit,
    onExpirationChange: (PasteExpiration) -> Unit,
    onPublish: () -> Unit,
    onReset: () -> Unit,
    onDismissBanner: () -> Unit,
    onOpenPaste: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showFormatSheet by remember { mutableStateOf(false) }
    var showExpireMenu by remember { mutableStateOf(false) }
    var showPrivacyMenu by remember { mutableStateOf(false) }

    val lineCount = remember(editorState.content) {
        if (editorState.content.isEmpty()) 0 else editorState.content.count { it == '\n' } + 1
    }
    val byteSize = remember(editorState.content) {
        editorState.content.toByteArray(Charsets.UTF_8).size.toLong()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.title_new_paste),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (isSignedIn && !username.isNullOrBlank()) {
                        "Publishing as @$username"
                    } else {
                        "Guest mode • Public & Unlisted"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (editorState.content.isNotEmpty() || editorState.title.isNotEmpty()) {
                TextButton(
                    onClick = onReset,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_editor_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = "Clear editor",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear")
                }
            }
        }

        if (!isApiKeyConfigured) {
            ApiKeyMissingBanner()
        }

        // Published Success Banner
        AnimatedVisibility(
            visible = editorState.publishedPaste != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            editorState.publishedPaste?.let { paste ->
                PublishedSuccessCard(
                    paste = paste,
                    onCopyUrl = {
                        copyTextToClipboard(context, "Pastebin URL", paste.pasteUrl)
                        onShowMessage("Copied ${paste.pasteUrl}")
                    },
                    onShare = { sharePasteUrl(context, paste.title, paste.pasteUrl) },
                    onOpen = { onOpenPaste(paste.pasteKey) },
                    onDismiss = onDismissBanner
                )
            }
        }

        // Title Input
        OutlinedTextField(
            value = editorState.title,
            onValueChange = onTitleChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("paste_title_input"),
            label = { Text("Paste Title (optional)") },
            placeholder = { Text("e.g. AuthMiddleware.kt or Server Logs") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Metadata Controls Row (Format, Privacy, Expiration)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Syntax Format Pill
            FilterChip(
                selected = true,
                onClick = { showFormatSheet = true },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("format_picker_chip"),
                label = {
                    Text(
                        text = PasteFormats.displayNameFor(editorState.formatShort),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Code,
                        contentDescription = "Syntax format",
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            )

            // Privacy Selector
            Box {
                FilterChip(
                    selected = false,
                    onClick = { showPrivacyMenu = true },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("privacy_picker_chip"),
                    label = { Text(editorState.privacy.label) },
                    leadingIcon = {
                        Icon(
                            imageVector = privacyIcon(editorState.privacy.intValue),
                            contentDescription = "Visibility",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                DropdownMenu(
                    expanded = showPrivacyMenu,
                    onDismissRequest = { showPrivacyMenu = false }
                ) {
                    PastePrivacy.entries.forEach { option ->
                        val disabledForGuest = option == PastePrivacy.PRIVATE && !isSignedIn
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = option.label,
                                        fontWeight = if (option == editorState.privacy) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (disabledForGuest) {
                                        Text(
                                            text = "Requires Pastebin sign-in",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(privacyIcon(option.intValue), contentDescription = null)
                            },
                            onClick = {
                                showPrivacyMenu = false
                                if (disabledForGuest) {
                                    onShowMessage("Sign in on the Account tab to create Private pastes.")
                                } else {
                                    onPrivacyChange(option)
                                }
                            }
                        )
                    }
                }
            }

            // Expiration Selector
            Box {
                FilterChip(
                    selected = false,
                    onClick = { showExpireMenu = true },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("expiration_picker_chip"),
                    label = { Text("Exp: ${editorState.expiration.label}") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.AccessTime,
                            contentDescription = "Expiration",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                DropdownMenu(
                    expanded = showExpireMenu,
                    onDismissRequest = { showExpireMenu = false }
                ) {
                    PasteExpiration.entries.forEach { exp ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = exp.label,
                                    fontWeight = if (exp == editorState.expiration) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                showExpireMenu = false
                                onExpirationChange(exp)
                            }
                        )
                    }
                }
            }
        }

        // Code / Snippet Editor Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 270.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Editor Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$lineCount lines • ${formatByteSize(byteSize)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = {
                            val clip = readClipboardText(context)
                            if (!clip.isNullOrEmpty()) {
                                val next = if (editorState.content.isEmpty()) clip else "${editorState.content}\n$clip"
                                onContentChange(next)
                                onShowMessage("Pasted from clipboard")
                            } else {
                                onShowMessage("Clipboard is empty")
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("paste_clipboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentPaste,
                            contentDescription = "Paste from clipboard",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste Clipboard", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Monospace Input Surface
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp)
                        .padding(16.dp)
                ) {
                    if (editorState.content.isEmpty()) {
                        Text(
                            text = "// Paste or write your code, logs, JSON, or notes here...",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 22.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        )
                    }
                    BasicTextField(
                        value = editorState.content,
                        onValueChange = onContentChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 210.dp)
                            .testTag("paste_code_input"),
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }

        // Primary Publish CTA
        Button(
            onClick = onPublish,
            enabled = !editorState.isPublishing && editorState.content.isNotBlank() && isApiKeyConfigured,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("publish_paste_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            if (editorState.isPublishing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Publishing to Pastebin…")
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_publish),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showFormatSheet) {
        FormatPickerBottomSheet(
            selectedFormat = editorState.formatShort,
            onSelect = { onFormatChange(it.apiValue) },
            onDismiss = { showFormatSheet = false }
        )
    }
}

@Composable
private fun PublishedSuccessCard(
    paste: PasteEntity,
    onCopyUrl: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("published_success_card"),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Published",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Live on Pastebin",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Clear, contentDescription = "Dismiss")
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCopyUrl() },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = paste.pasteUrl,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy URL",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_published_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                    Button(
                        onClick = onOpen,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("view_published_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open")
                    }
                }
            }
        }
    }
}
