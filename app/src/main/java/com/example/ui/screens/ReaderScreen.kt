package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ContenuAvecMeta
import com.example.data.local.ReaderPreferences
import com.example.data.local.ThemeMode
import com.example.domain.HymnAnnotations
import com.example.domain.HymnAnnotationsCodec
import com.example.domain.LyricBlock
import com.example.domain.LyricsParser
import com.example.ui.components.DocumentTextSheet
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalRefrainAccent
import com.example.ui.theme.ReadingFont
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    contenu: ContenuAvecMeta,
    preferences: ReaderPreferences,
    isDarkTheme: Boolean,
    queuePositionLabel: String?,
    hasPrev: Boolean,
    hasNext: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPinToWorship: () -> Unit,
    onToggleWakeLock: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onAdjustFontSize: (Float) -> Unit,
    onSetFontSizeSp: (Float) -> Unit,
    onSetReadingFont: (ReadingFont) -> Unit,
    onSetReaderTheme: (AppThemePreset) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val view = LocalView.current
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showPreambleSheet by remember { mutableStateOf(false) }

    // Keep screen awake during church worship when enabled
    DisposableEffect(preferences.keepScreenOn) {
        val window = (view.context as? Activity)?.window
        if (preferences.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(contenu.id) {
        scrollState.scrollTo(0)
    }

    val refrainAccent: Color = LocalRefrainAccent.current
    val favColor by animateColorAsState(
        targetValue = if (contenu.estFavori) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "readerFavColor",
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("reader_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.reader_back),
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = contenu.displayLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (queuePositionLabel != null) {
                                Text(
                                    text = queuePositionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            } else if (contenu.isArticle) {
                                Text(
                                    text = contenu.docEditionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("reader_favorite_button"),
                        ) {
                            Icon(
                                imageVector = if (contenu.estFavori) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (contenu.estFavori) {
                                    stringResource(R.string.reader_favorite_remove)
                                } else {
                                    stringResource(R.string.reader_favorite_add)
                                },
                                tint = favColor,
                            )
                        }
                        if (!contenu.isArticle) {
                            IconButton(
                                onClick = onPinToWorship,
                                modifier = Modifier.testTag("reader_pin_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdd,
                                    contentDescription = stringResource(R.string.reader_pin_culte),
                                )
                            }
                        }
                        IconButton(
                            onClick = { shareContenu(context, contenu) },
                            modifier = Modifier.testTag("reader_share_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(
                                    if (contenu.isArticle) R.string.doc_share_article else R.string.reader_share
                                ),
                            )
                        }
                    },
                )

                // Dedicated always-visible Reading Comfort Strip (A-/A+, Mode sombre, Écran actif)
                ReaderComfortStrip(
                    fontSizeSp = preferences.fontSizeSp,
                    isDarkTheme = isDarkTheme,
                    keepScreenOn = preferences.keepScreenOn,
                    refrainAccent = refrainAccent,
                    onFontSmaller = { onAdjustFontSize(-1.5f) },
                    onFontLarger = { onAdjustFontSize(1.5f) },
                    onOpenSettings = { showSettingsSheet = true },
                    onToggleDarkMode = {
                        onToggleDarkMode()
                        onFeedback(
                            context.getString(
                                if (isDarkTheme) R.string.reader_light_enabled else R.string.reader_dark_enabled
                            )
                        )
                    },
                    onToggleWakeLock = {
                        val nextState = !preferences.keepScreenOn
                        onToggleWakeLock()
                        onFeedback(
                            context.getString(
                                if (nextState) R.string.reader_wake_lock_on else R.string.reader_wake_lock_off
                            )
                        )
                    },
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    thickness = 0.5.dp,
                )
                if (contenu.estArchive) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reader_archived_banner"),
                    ) {
                        Text(
                            text = stringResource(R.string.worship_item_archived).replaceFirstChar { it.uppercase() },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = onPrev,
                        enabled = hasPrev,
                        modifier = Modifier.testTag("reader_prev_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(stringResource(R.string.reader_prev))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = {
                                copyContenuToClipboard(context, contenu)
                                onFeedback(
                                    context.getString(
                                        if (contenu.isArticle) R.string.doc_copied_article else R.string.reader_copied
                                    )
                                )
                            },
                            modifier = Modifier.testTag("reader_copy_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.reader_copy),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("reader_settings_button"),
                        ) {
                            Text(
                                text = "Aa",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = preferences.readingFont.fontFamily,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    TextButton(
                        onClick = onNext,
                        enabled = hasNext,
                        modifier = Modifier.testTag("reader_next_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.reader_next))
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedContent(
                targetState = contenu,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "hymnPageTransition",
            ) { activeItem ->
                if (activeItem.isArticle) {
                    ArticleDocumentContent(
                        contenu = activeItem,
                        preferences = preferences,
                        refrainAccent = refrainAccent,
                        scrollState = scrollState,
                        onOpenPreamble = { showPreambleSheet = true },
                    )
                } else {
                    HymnLyricsContent(
                        contenu = activeItem,
                        preferences = preferences,
                        isDarkTheme = isDarkTheme,
                        refrainAccent = refrainAccent,
                        scrollState = scrollState,
                    )
                }
            }
        }
    }

    if (showSettingsSheet) {
        ReaderSettingsSheet(
            preferences = preferences,
            isDarkTheme = isDarkTheme,
            onDismiss = { showSettingsSheet = false },
            onAdjustFontSize = onAdjustFontSize,
            onSetFontSizeSp = onSetFontSizeSp,
            onSetReadingFont = onSetReadingFont,
            onSetReaderTheme = onSetReaderTheme,
            onSetThemeMode = onSetThemeMode,
            onSetKeepScreenOn = onSetKeepScreenOn,
        )
    }

    if (showPreambleSheet && contenu.livrePreambule.isNotBlank()) {
        DocumentTextSheet(
            title = stringResource(R.string.doc_preamble_title),
            subtitle = contenu.livreTitre,
            bodyText = contenu.livrePreambule,
            mentionFinale = contenu.livreMentionFinale.ifBlank { null },
            onDismiss = { showPreambleSheet = false },
        )
    }
}

@Composable
private fun ReaderComfortStrip(
    fontSizeSp: Float,
    isDarkTheme: Boolean,
    keepScreenOn: Boolean,
    refrainAccent: Color,
    onFontSmaller: () -> Unit,
    onFontLarger: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onToggleWakeLock: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // A- / size / A+ pill
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onFontSmaller,
                    enabled = fontSizeSp > 14f,
                    modifier = Modifier.testTag("reader_font_smaller"),
                ) {
                    Text(
                        text = "A-",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${fontSizeSp.roundToInt()}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = onFontLarger,
                    enabled = fontSizeSp < 32f,
                    modifier = Modifier.testTag("reader_font_larger"),
                ) {
                    Text(
                        text = "A+",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Dark / Light mode toggle pill
        Surface(
            modifier = Modifier
                .height(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleDarkMode)
                .testTag("reader_theme_toggle"),
            shape = CircleShape,
            color = if (isDarkTheme) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                0.5.dp,
                if (isDarkTheme) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = stringResource(R.string.reader_toggle_dark),
                    modifier = Modifier.size(18.dp),
                    tint = if (isDarkTheme) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (isDarkTheme) stringResource(R.string.reader_mode_dark) else stringResource(R.string.reader_mode_light),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isDarkTheme) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // Keep screen on toggle pill
        Surface(
            modifier = Modifier
                .height(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleWakeLock)
                .testTag("reader_wakelock_button"),
            shape = CircleShape,
            color = if (keepScreenOn) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDarkTheme) 0.45f else 0.85f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                0.5.dp,
                if (keepScreenOn) refrainAccent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (keepScreenOn) Icons.Rounded.Lightbulb else Icons.Outlined.Lightbulb,
                    contentDescription = if (keepScreenOn) {
                        stringResource(R.string.reader_wake_lock_on)
                    } else {
                        stringResource(R.string.reader_wake_lock_off)
                    },
                    modifier = Modifier.size(18.dp),
                    tint = if (keepScreenOn) refrainAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (keepScreenOn) stringResource(R.string.reader_screen_active) else stringResource(R.string.reader_screen_sleep),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (keepScreenOn) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HymnLyricsContent(
    contenu: ContenuAvecMeta,
    preferences: ReaderPreferences,
    isDarkTheme: Boolean,
    refrainAccent: Color,
    scrollState: androidx.compose.foundation.ScrollState,
) {
    val annotations = remember(contenu.id, contenu.annotationsJson) {
        HymnAnnotationsCodec.parse(contenu.annotationsJson)
    }
    val lyricBlocks = remember(contenu.id, contenu.texte, annotations) {
        if (annotations?.strophes.isNullOrEmpty()) {
            LyricsParser.parse(contenu.texte)
        } else {
            emptyList()
        }
    }
    val readerFontFamily = preferences.readingFont.fontFamily
    val bodySize = preferences.fontSizeSp.sp
    val lineHeight = (preferences.fontSizeSp * 1.48f).sp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .verticalScroll(scrollState)
            .padding(PaddingValues(horizontal = 22.dp, vertical = 18.dp)),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "Section ${contenu.categorieRomain}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                if (contenu.pages.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.reader_page_label, contenu.pages),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = contenu.titre,
                style = MaterialTheme.typography.displayMedium.copy(fontFamily = readerFontFamily),
                color = MaterialTheme.colorScheme.onBackground,
            )
            annotations?.sousTitreLiturgique?.takeIf { it.isNotBlank() }?.let { subtitle ->
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = readerFontFamily),
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            Text(
                text = contenu.auteur ?: stringResource(R.string.reader_author_unknown),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.secondary,
            )

            if (annotations != null && annotations.hasDisplayBadges) {
                HymnAnnotationBadgesRow(
                    annotations = annotations,
                    isDarkTheme = isDarkTheme,
                    refrainAccent = refrainAccent,
                )
            } else if (!contenu.noteOrigine.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(
                        alpha = if (isDarkTheme) 0.25f else 0.45f,
                    ),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("hymn_meta_note_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.hymn_meta_note_badge),
                            tint = refrainAccent,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = contenu.noteOrigine,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }

        HorizontalDivider(
            color = refrainAccent.copy(alpha = 0.45f),
            thickness = 1.dp,
        )

        if (annotations != null && annotations.strophes.isNotEmpty()) {
            val dedicatedRefrain = annotations.refrain?.takeIf { it.isNotBlank() }
            annotations.ligneChantSolfa?.takeIf { it.isNotBlank() }?.let { solfa ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.hymn_annotation_solfa).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = solfa,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            if (annotations.positionRefrain == "en_tete" && dedicatedRefrain != null) {
                RefrainStropheCard(
                    header = stringResource(R.string.reader_refrain).uppercase(),
                    text = dedicatedRefrain,
                    readerFontFamily = readerFontFamily,
                    bodySize = bodySize,
                    lineHeight = lineHeight,
                    isDarkTheme = isDarkTheme,
                    refrainAccent = refrainAccent,
                )
            }
            annotations.strophes.forEachIndexed { index, strophe ->
                val isRefrain = HymnAnnotationsCodec.isRefrainStrophe(strophe.texte)
                if (isRefrain) {
                    RefrainStropheCard(
                        header = stringResource(
                            R.string.hymn_annotation_refrain_numbered,
                            strophe.numero,
                        ).uppercase(),
                        text = strophe.texte,
                        readerFontFamily = readerFontFamily,
                        bodySize = bodySize,
                        lineHeight = lineHeight,
                        isDarkTheme = isDarkTheme,
                        refrainAccent = refrainAccent,
                    )
                } else {
                    val cleanedStropheText = HymnAnnotationsCodec.stripLeadingStropheNumber(
                        strophe.numero,
                        strophe.texte,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "${strophe.numero}.",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = readerFontFamily,
                                fontSize = (preferences.fontSizeSp * 0.95f).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(34.dp),
                        )
                        Text(
                            text = cleanedStropheText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = readerFontFamily,
                                fontSize = bodySize,
                                lineHeight = lineHeight,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (
                    index == 0 &&
                    dedicatedRefrain != null &&
                    !isRefrain &&
                    (annotations.positionRefrain.isNullOrBlank() || annotations.positionRefrain == "apres_strophe_1")
                ) {
                    RefrainStropheCard(
                        header = stringResource(R.string.reader_refrain).uppercase(),
                        text = dedicatedRefrain,
                        readerFontFamily = readerFontFamily,
                        bodySize = bodySize,
                        lineHeight = lineHeight,
                        isDarkTheme = isDarkTheme,
                        refrainAccent = refrainAccent,
                    )
                }
                annotations.versetsIntercales
                    .filter { it.apresStrophe == strophe.numero }
                    .forEach { verse ->
                        Text(
                            text = "\"${verse.texte}\" — ${verse.reference}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = readerFontFamily,
                                fontSize = (bodySize.value - 1.5f).coerceAtLeast(13f).sp,
                                lineHeight = (lineHeight.value - 2f).coerceAtLeast(18f).sp,
                            ),
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 46.dp, top = 4.dp, bottom = 2.dp),
                        )
                    }
            }
            annotations.amenFinal?.takeIf { it.isNotBlank() }?.let { amen ->
                val lastText = annotations.strophes.lastOrNull()?.texte?.trim().orEmpty()
                val normalizedAmen = amen.trimEnd('.').trim()
                val alreadyIncluded = lastText.endsWith(amen, ignoreCase = true) ||
                    (normalizedAmen.isNotEmpty() && lastText.endsWith(normalizedAmen, ignoreCase = true))
                if (!alreadyIncluded) {
                    Text(
                        text = amen,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = readerFontFamily,
                            fontSize = bodySize,
                        ),
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    )
                }
            }
        } else {
            lyricBlocks.forEach { block ->
                when (block) {
                    is LyricBlock.Verse -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            if (block.number != null) {
                                Text(
                                    text = "${block.number}.",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = readerFontFamily,
                                        fontSize = (preferences.fontSizeSp * 0.95f).sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(30.dp),
                                )
                            }
                            Text(
                                text = block.lines.joinToString("\n"),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = readerFontFamily,
                                    fontSize = bodySize,
                                    lineHeight = lineHeight,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    is LyricBlock.Refrain -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(
                                alpha = if (isDarkTheme) 0.25f else 0.42f,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .fillMaxHeight()
                                        .background(refrainAccent),
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.reader_refrain).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = refrainAccent,
                                    )
                                    Text(
                                        text = block.lines.joinToString("\n"),
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = readerFontFamily,
                                            fontSize = bodySize,
                                            lineHeight = lineHeight,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    is LyricBlock.ScriptureRef -> {
                        Text(
                            text = "— ${block.text}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(start = 42.dp),
                        )
                    }
                }
            }
        }

        if (annotations != null && annotations.referencesBibliques.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hymn_scripture_refs_card"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(
                    alpha = if (isDarkTheme) 0.22f else 0.38f,
                ),
                border = BorderStroke(0.5.dp, refrainAccent.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MenuBook,
                            contentDescription = null,
                            tint = refrainAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.hymn_annotation_scripture_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        annotations.referencesBibliques.forEach { ref ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text(
                                    text = ref,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (contenu.estNoteIncomplete) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.reader_incomplete_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (annotations != null && annotations.layoutTrace != null) {
            HymnLayoutTraceCard(annotations = annotations)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "${contenu.livreTitre} • ${contenu.categorieTitre}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun RefrainStropheCard(
    header: String,
    text: String,
    readerFontFamily: androidx.compose.ui.text.font.FontFamily,
    bodySize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    isDarkTheme: Boolean,
    refrainAccent: Color,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp)
            .testTag("hymn_refrain_card"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(
            alpha = if (isDarkTheme) 0.25f else 0.42f,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(refrainAccent),
            )
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = refrainAccent,
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = readerFontFamily,
                        fontSize = bodySize,
                        lineHeight = lineHeight,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HymnAnnotationBadgesRow(
    annotations: HymnAnnotations,
    isDarkTheme: Boolean,
    refrainAccent: Color,
) {
    val trace = annotations.layoutTrace
    FlowRow(
        modifier = Modifier.testTag("hymn_meta_note_card"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        annotations.notesGauche?.takeIf { it.isNotBlank() }?.let { tone ->
            AnnotationChip(
                icon = Icons.Rounded.MusicNote,
                text = stringResource(R.string.hymn_annotation_tone, tone),
                tint = refrainAccent,
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(
                    alpha = if (isDarkTheme) 0.28f else 0.48f,
                ),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        annotations.referencesDroite?.takeIf { it.isNotBlank() }?.let { ref ->
            AnnotationChip(
                icon = Icons.Outlined.MenuBook,
                text = stringResource(R.string.hymn_annotation_ref, ref),
                tint = MaterialTheme.colorScheme.primary,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(
                    alpha = if (isDarkTheme) 0.28f else 0.55f,
                ),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        if (annotations.reunionJeunesse) {
            AnnotationChip(
                icon = Icons.Rounded.Groups,
                text = stringResource(R.string.hymn_annotation_youth),
                tint = MaterialTheme.colorScheme.tertiary,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(
                    alpha = if (isDarkTheme) 0.28f else 0.55f,
                ),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
        annotations.notesMusicalesAlt?.takeIf { it.isNotBlank() }?.let { altTune ->
            AnnotationChip(
                icon = Icons.Rounded.MusicNote,
                text = stringResource(R.string.hymn_annotation_alt_tune, altTune),
                tint = refrainAccent,
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(
                    alpha = if (isDarkTheme) 0.30f else 0.60f,
                ),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        if (annotations.renvoisMelodies.isNotEmpty()) {
            AnnotationChip(
                icon = Icons.Outlined.Link,
                text = stringResource(
                    R.string.hymn_annotation_melody_refs,
                    annotations.renvoisMelodies.joinToString(", "),
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trace?.colonneDepart?.takeIf { it.isNotBlank() }?.let { col ->
            AnnotationChip(
                icon = Icons.Outlined.ViewColumn,
                text = stringResource(
                    R.string.hymn_annotation_column,
                    HymnAnnotationsCodec.formatColumnLabel(col),
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (trace?.continuiteDetectee == true) {
            AnnotationChip(
                icon = Icons.Outlined.AutoStories,
                text = stringResource(R.string.hymn_annotation_continuity),
                tint = MaterialTheme.colorScheme.tertiary,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(
                    alpha = if (isDarkTheme) 0.30f else 0.55f,
                ),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
        if (trace?.needsReview == true) {
            AnnotationChip(
                icon = Icons.Outlined.WarningAmber,
                text = stringResource(R.string.hymn_annotation_needs_review),
                tint = MaterialTheme.colorScheme.error,
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(
                    alpha = if (isDarkTheme) 0.38f else 0.72f,
                ),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun AnnotationChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun HymnLayoutTraceCard(annotations: HymnAnnotations) {
    val trace = annotations.layoutTrace ?: return
    val pagesLabel = when {
        trace.pageDebut != null && trace.pageFin != null && trace.pageDebut != trace.pageFin ->
            "p. ${trace.pageDebut}–${trace.pageFin}"
        trace.pageDebut != null -> "p. ${trace.pageDebut}"
        trace.pageFin != null -> "p. ${trace.pageFin}"
        else -> "—"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hymn_layout_trace_card"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.hymn_annotation_trace_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (annotations.sourceId.isNotBlank()) {
                TraceMetaRow(
                    label = stringResource(R.string.hymn_annotation_source_id),
                    value = annotations.sourceId,
                )
            }
            if (annotations.numeroOuTitre.isNotBlank()) {
                TraceMetaRow(
                    label = stringResource(R.string.hymn_annotation_source_title),
                    value = annotations.numeroOuTitre,
                )
            }
            TraceMetaRow(
                label = stringResource(R.string.hymn_annotation_pages),
                value = pagesLabel,
            )
            if (trace.colonneDepart.isNotBlank()) {
                TraceMetaRow(
                    label = stringResource(R.string.hymn_annotation_column_label),
                    value = HymnAnnotationsCodec.formatColumnLabel(trace.colonneDepart),
                )
            }
            TraceMetaRow(
                label = stringResource(R.string.hymn_annotation_continuity_label),
                value = stringResource(
                    if (trace.continuiteDetectee) R.string.hymn_annotation_yes else R.string.hymn_annotation_no,
                ),
            )
            TraceMetaRow(
                label = stringResource(R.string.hymn_annotation_status_label),
                value = stringResource(
                    if (trace.needsReview) {
                        R.string.hymn_annotation_review_status
                    } else {
                        R.string.hymn_annotation_validated_status
                    },
                ),
                valueColor = if (trace.needsReview) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            if (annotations.renvoisMelodies.isNotEmpty()) {
                TraceMetaRow(
                    label = stringResource(R.string.hymn_annotation_melody_refs_label),
                    value = annotations.renvoisMelodies.joinToString(", "),
                )
            }
            annotations.notesMusicalesAlt?.takeIf { it.isNotBlank() }?.let { altTune ->
                TraceMetaRow(
                    label = stringResource(R.string.hymn_annotation_alt_tune_label),
                    value = altTune,
                )
            }
            if (annotations.reunionJeunesse) {
                TraceMetaRow(
                    label = stringResource(R.string.hymn_annotation_youth_label),
                    value = stringResource(R.string.hymn_annotation_yes),
                )
            }
            annotations.noteVerification?.takeIf { it.isNotBlank() }?.let { note ->
                TraceMetaRow(
                    label = stringResource(R.string.hymn_annotation_verify_label),
                    value = note,
                    valueColor = if (trace.needsReview) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TraceMetaRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun ArticleDocumentContent(
    contenu: ContenuAvecMeta,
    preferences: ReaderPreferences,
    refrainAccent: Color,
    scrollState: androidx.compose.foundation.ScrollState,
    onOpenPreamble: () -> Unit,
) {
    val readerFontFamily = preferences.readingFont.fontFamily
    val bodySize = preferences.fontSizeSp.sp
    val lineHeight = (preferences.fontSizeSp * 1.52f).sp

    val breadcrumbs = remember(contenu.hierarchie) {
        contenu.hierarchie.split(">").map { it.trim() }.filter { it.isNotEmpty() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .verticalScroll(scrollState)
            .padding(PaddingValues(horizontal = 22.dp, vertical = 18.dp)),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Discrete breadcrumb (Titre > Chapitre > Section)
        if (breadcrumbs.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = breadcrumbs.joinToString("  ›  "),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
            }
        }

        // Badge + Article heading
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        text = contenu.displayLabel,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = contenu.docEditionLabel,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (contenu.titre.isNotBlank() && contenu.titre != contenu.displayLabel) {
                Text(
                    text = contenu.titre,
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = readerFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        HorizontalDivider(
            color = refrainAccent.copy(alpha = 0.45f),
            thickness = 1.dp,
        )

        // Article body preserving line breaks and bullet lists (- / •)
        val lines = remember(contenu.id, contenu.texte) {
            contenu.texte.trim().lines()
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            lines.forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                } else if (line.startsWith("- ") || line.startsWith("• ")) {
                    val bulletText = line.removePrefix("- ").removePrefix("• ").trim()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = (preferences.fontSizeSp * 0.56f).dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(refrainAccent),
                        )
                        Text(
                            text = bulletText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = readerFontFamily,
                                fontSize = bodySize,
                                lineHeight = lineHeight,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = readerFontFamily,
                            fontSize = bodySize,
                            lineHeight = lineHeight,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        // Source note marker (e.g., Articles 121 & 123 discrepancy flagged gently)
        if (!contenu.noteOrigine.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("origin_note_card"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(0.5.dp, refrainAccent.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = refrainAccent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.doc_origin_note_badge),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = contenu.noteOrigine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Bottom reference card (one-tap Preamble + AD Pointe-Noire adoption mention)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = contenu.livreTitre,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (contenu.livreMentionFinale.isNotBlank()) {
                    Text(
                        text = contenu.livreMentionFinale,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (contenu.livrePreambule.isNotBlank()) {
                    OutlinedButton(
                        onClick = onOpenPreamble,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reader_preamble_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Gavel,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.doc_read_preamble))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}

private fun shareContenu(context: Context, contenu: ContenuAvecMeta) {
    val text = LyricsParser.formatForShare(contenu)
    val subject = if (contenu.isArticle) {
        if (contenu.titre.isNotBlank() && contenu.titre != contenu.displayLabel) {
            "${contenu.displayLabel} — ${contenu.titre}"
        } else {
            contenu.displayLabel
        }
    } else {
        "${contenu.numero}. ${contenu.titre}"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooserTitle = if (contenu.isArticle) "Partager l'article" else "Partager le cantique"
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}

private fun copyContenuToClipboard(context: Context, contenu: ContenuAvecMeta) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(
        contenu.displayLabel,
        LyricsParser.formatForShare(contenu),
    )
    clipboard.setPrimaryClip(clip)
}
