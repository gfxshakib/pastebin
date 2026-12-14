package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PasteEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.PasteFormats
import com.example.ui.components.FormatPickerBottomSheet
import com.example.ui.components.PrivacyBadge
import com.example.ui.components.SyntaxHighlighter
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatByteSize
import com.example.ui.components.sharePasteUrl
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasteDetailScreen(
    pasteKey: String,
    paste: PasteEntity?,
    themeMode: AppThemeMode,
    isSignedIn: Boolean,
    onBack: () -> Unit,
    onEnsureLoaded: (String, Boolean) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDelete: (String, Boolean) -> Unit,
    onForkToEditor: (PasteEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var wordWrap by remember { mutableStateOf(false) }
    var showLineNumbers by remember { mutableStateOf(true) }
    var overrideFormat by remember(pasteKey) { mutableStateOf<String?>(null) }
    var showFormatSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pasteKey) {
        onEnsureLoaded(pasteKey, false)
    }

    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val effectiveFormat = overrideFormat ?: paste?.formatShort ?: "text"
    val rawContent = paste?.content.orEmpty()
    val highlighted = remember(rawContent, effectiveFormat, isDark) {
        SyntaxHighlighter.highlight(rawContent, effectiveFormat, isDark)
    }
    val lineCount = remember(rawContent) {
        if (rawContent.isEmpty()) 0 else rawContent.count { it == '\n' } + 1
    }
    val lineNumberText = remember(lineCount) {
        (1..maxOf(1, lineCount)).joinToString("\n")
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = paste?.title ?: "Paste $pasteKey",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "pastebin.com/$pasteKey",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            },
            actions = {
                if (paste != null) {
                    IconButton(
                        onClick = { onToggleFavorite(paste.pasteKey, paste.isFavorite) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (paste.isFavorite) Icons.Filled.Star else Icons.Filled.StarOutline,
                            contentDescription = "Toggle favorite",
                            tint = if (paste.isFavorite) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { onEnsureLoaded(pasteKey, true) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh paste")
                }
                IconButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete paste",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        // Action & Display Controls Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (paste != null) {
                PrivacyBadge(privacy = paste.privacy)
            }
            FilterChip(
                selected = true,
                onClick = { showFormatSheet = true },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("detail_format_chip"),
                label = { Text(PasteFormats.displayNameFor(effectiveFormat)) },
                leadingIcon = {
                    Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )
            FilterChip(
                selected = wordWrap,
                onClick = { wordWrap = !wordWrap },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("detail_wrap_chip"),
                label = { Text("Wrap") },
                leadingIcon = {
                    Icon(
                        Icons.AutoMirrored.Filled.WrapText,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
            FilterChip(
                selected = showLineNumbers,
                onClick = { showLineNumbers = !showLineNumbers },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("detail_lines_chip"),
                label = { Text("Lines") },
                leadingIcon = {
                    Icon(
                        Icons.Filled.FormatListNumbered,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }

        // Quick Share / Copy Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(
                onClick = {
                    copyTextToClipboard(context, "Paste Code", rawContent)
                    onShowMessage("Copied raw content")
                },
                enabled = rawContent.isNotEmpty(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_copy_code_button")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Code")
            }
            TextButton(
                onClick = {
                    val url = paste?.pasteUrl ?: "https://pastebin.com/$pasteKey"
                    copyTextToClipboard(context, "Pastebin URL", url)
                    onShowMessage("Copied $url")
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_copy_url_button")
            ) {
                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Link")
            }
            TextButton(
                onClick = {
                    val title = paste?.title ?: "Paste $pasteKey"
                    val url = paste?.pasteUrl ?: "https://pastebin.com/$pasteKey"
                    sharePasteUrl(context, title, url)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_share_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share")
            }
            if (paste != null && paste.content.isNotEmpty()) {
                TextButton(
                    onClick = { onForkToEditor(paste) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_fork_button")
                ) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Remix")
                }
            }
        }

        // Code Surface
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        ) {
            if (rawContent.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Fetching raw snippet…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val verticalScroll = rememberScrollState()
                val horizontalScroll = rememberScrollState()
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$lineCount lines • ${formatByteSize(paste?.sizeBytes ?: rawContent.length.toLong())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if ((paste?.hits ?: 0) > 0) {
                            Text(
                                text = "${paste?.hits} hits",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(verticalScroll)
                            .padding(vertical = 12.dp)
                    ) {
                        if (showLineNumbers && !wordWrap) {
                            Text(
                                text = lineNumberText,
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    textAlign = TextAlign.End
                                ),
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f))
                                    .padding(start = 10.dp, end = 10.dp)
                            )
                        }

                        val codeModifier = if (wordWrap) {
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp)
                        } else {
                            Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScroll)
                                .padding(horizontal = 14.dp)
                        }

                        SelectionContainer(modifier = codeModifier) {
                            Text(
                                text = highlighted,
                                softWrap = wordWrap,
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFormatSheet) {
        FormatPickerBottomSheet(
            selectedFormat = effectiveFormat,
            onSelect = { overrideFormat = it.apiValue },
            onDismiss = { showFormatSheet = false }
        )
    }

    if (showDeleteDialog) {
        val canDeleteCloud = isSignedIn && paste?.isOwnedByUser == true
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Remove Paste") },
            text = {
                Text(
                    if (canDeleteCloud) {
                        "Delete this paste from your Pastebin cloud account as well, or only remove it from your local device vault?"
                    } else {
                        "Remove this paste from your local device vault?"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(pasteKey, canDeleteCloud)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(if (canDeleteCloud) "Delete Everywhere" else "Remove")
                }
            },
            dismissButton = {
                Row {
                    if (canDeleteCloud) {
                        TextButton(
                            onClick = {
                                showDeleteDialog = false
                                onDelete(pasteKey, false)
                            }
                        ) {
                            Text("Local Only")
                        }
                    }
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}
