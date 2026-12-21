package com.music.bitchord.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.fraunces_semibold_italic
import com.music.bitchord.ui.theme.rememberArtworkPalette
import kotlin.math.PI
import org.jetbrains.compose.resources.Font
import kotlin.math.sin

/**
 * The Expressive player: a different layout, not just a backdrop.
 *
 * Stateless by parameters, exactly like [NowPlayingScreen] — every value and
 * callback here is the one the current player already receives, so Media3,
 * the queue, lyrics and audio output keep their existing logic untouched.
 * The dock (Liquid Glass action row), the lyrics/queue panes and the
 * overlays (audio output sheet and friends) are handed in as composables
 * built by [NowPlayingScreen] from its own state, so they are the very same
 * surfaces the other themes use.
 */
/**
 * Fraunces SemiBold for the Expressive song title. The font file also lives in
 * app/src/main/res/font/fraunces_semibold.ttf; this screen is in the sharedUi
 * module, which cannot see the app module's R, so it loads the same file from
 * composeResources (the pattern PlayerLyrics uses for Vazirmatn).
 */
@Composable
private fun expressiveSerifFont(): FontFamily =
    FontFamily(Font(Res.font.fraunces_semibold_italic, FontWeight.SemiBold, FontStyle.Italic))

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExpressivePlayerScreen(
    song: Song,
    artworkUrl: String?,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    /** Where the seekbar handle is drawn — see [PlayerScrub.shown]. */
    shown: () -> Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    /** The line the one-line strip reads (original or translation). */
    lyricLines: List<LyricLine>,
    lyricsPlayhead: LyricPlayhead,
    lyricsUnavailable: Boolean,
    lyricsLoadingText: String,
    onOpenLyrics: () -> Unit,
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    /** "Playing from …" caption; null hides it. */
    playbackSourceLabel: String?,
    onOpenPlaybackSource: () -> Unit,
    onOpenMenu: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onOpenOutput: () -> Unit,
    accountName: String?,
    lyricsPane: @Composable () -> Unit,
    queuePane: @Composable () -> Unit,
    overlays: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberArtworkPalette(artworkUrl)
    val background = palette.background
    val accent = palette.accent
    val onAccent = if (accent.luminance() > 0.45f) Color.Black else Color.White
    val ink = palette.onBackground
    val inkVariant = palette.onBackgroundVariant

    // Material 3 Expressive, seeded by the cover: the whole player — controls,
    // dock, lyrics and queue panes — runs on a colour scheme derived from the
    // artwork palette, so every song re-tints the surface in its own hues.
    // rememberArtworkPalette already crossfades between songs.
    val expressiveScheme = if (background.luminance() < 0.5f) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = palette.elevated,
            onPrimaryContainer = ink,
            secondary = palette.wash,
            onSecondary = ink,
            secondaryContainer = palette.elevated,
            onSecondaryContainer = ink,
            background = background,
            onBackground = ink,
            surface = background,
            onSurface = ink,
            surfaceVariant = palette.elevated,
            onSurfaceVariant = inkVariant,
            outline = palette.divider,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = palette.elevated,
            onPrimaryContainer = ink,
            secondary = palette.wash,
            onSecondary = ink,
            secondaryContainer = palette.elevated,
            onSecondaryContainer = ink,
            background = background,
            onBackground = ink,
            surface = background,
            onSurface = ink,
            surfaceVariant = palette.elevated,
            onSurfaceVariant = inkVariant,
            outline = palette.divider,
        )
    }
    MaterialTheme(
        colorScheme = expressiveScheme,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(24.dp),
            large = RoundedCornerShape(32.dp),
            extraLarge = RoundedCornerShape(40.dp),
        ),
    ) {
    Box(modifier.fillMaxSize().background(background)) {
        if (lyricsOpen || queueOpen) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                ExpressiveTopBar(
                    playbackSourceLabel = playbackSourceLabel,
                    onOpenPlaybackSource = onOpenPlaybackSource,
                    ink = ink,
                )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (lyricsOpen) lyricsPane() else queuePane()
                }
                Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    ExpressiveDock(
                        lyricsOpen = lyricsOpen,
                        queueOpen = queueOpen,
                        ink = ink,
                        accent = accent,
                        onAccent = onAccent,
                        accountName = accountName,
                        onToggleLyrics = onToggleLyrics,
                        onToggleQueue = onToggleQueue,
                        onOpenOutput = onOpenOutput,
                    )
                }
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val artworkHeight = maxHeight * 0.52f
                Column(Modifier.fillMaxSize()) {
                    // 1. Full-bleed cover, edge to edge behind the status bar,
                    //    dissolving into the artwork's own tonal colour.
                    Box(Modifier.fillMaxWidth().height(artworkHeight)) {
                        AsyncImage(
                            model = artworkUrl.artworkAt(PLAYER_ART_PX),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().background(palette.wash),
                        )
                        // Multi-layer vertical fade: a whisper of the tonal
                        // colour from mid-cover, then a full melt at the edge,
                        // so there is never a visible cut.
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.45f to background.copy(alpha = 0.18f),
                                    0.72f to background.copy(alpha = 0.55f),
                                    0.9f to background.copy(alpha = 0.88f),
                                    1f to background,
                                ),
                            ),
                        )
                        // A soft scrim at the very top keeps the handle and
                        // the source caption legible on bright covers.
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(0.28f).background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.32f), Color.Transparent),
                                ),
                            ),
                        )
                        Column(Modifier.fillMaxSize().statusBarsPadding()) {
                            ExpressiveTopBar(
                                playbackSourceLabel = playbackSourceLabel,
                                onOpenPlaybackSource = onOpenPlaybackSource,
                                ink = Color.White,
                            )
                        }
                    }

                    // Ambient glow behind the controls, in the accent colour.
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.22f),
                                        Color.Transparent,
                                    ),
                                    radius = 900f,
                                ),
                            ),
                        )
                        Column(
                            Modifier.fillMaxSize()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp),
                        ) {
                            // 2. Title, artist, favourite, live verse.
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = ink,
                                        fontFamily = expressiveSerifFont(),
                                        fontWeight = FontWeight.SemiBold,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 40.sp,
                                        lineHeight = 44.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.basicMarquee(),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = song.artist,
                                        color = inkVariant,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                val liked = likeStatus == LikeStatus.LIKE
                                val starScale by animateFloatAsState(
                                    targetValue = if (liked) 1.18f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                    label = "expressiveStar",
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { onToggleLike() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (liked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "Favourite",
                                            tint = if (liked) accent else ink,
                                            modifier = Modifier.size(30.dp).scale(starScale),
                                        )
                                    }
                                    Box(
                                        Modifier.size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { onOpenMenu() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreHoriz,
                                            contentDescription = "More",
                                            tint = ink,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(palette.elevated.copy(alpha = 0.55f))
                                    .clickable { onOpenLyrics() }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.weight(1f)) {
                                    CurrentLyricStrip(
                                        lines = lyricLines,
                                        trackKey = song.videoId,
                                        playhead = lyricsPlayhead,
                                        isPlaying = isPlaying && position.advancing,
                                        durationMs = durationMs,
                                        lyricsUnavailable = lyricsUnavailable,
                                        loadingText = lyricsLoadingText,
                                        onClick = onOpenLyrics,
                                    )
                                }
                                Text(
                                    text = "›",
                                    color = inkVariant,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Light,
                                )
                            }

                            Spacer(Modifier.weight(1f))

                            // 3. Sculptural asymmetric controls.
                            Row(
                                Modifier.fillMaxWidth().height(92.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val pillCorner by animateDpAsState(
                                    targetValue = if (isPlaying) 30.dp else 46.dp,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                    label = "expressivePillCorner",
                                )
                                Box(
                                    Modifier.weight(0.68f).fillMaxHeight()
                                        .clip(RoundedCornerShape(pillCorner))
                                        .background(accent)
                                        .clickable { onPlayPause() },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = onAccent,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    } else {
                                        Text(
                                            text = if (isPlaying) "PAUSA" else "PLAY",
                                            color = onAccent,
                                            fontSize = 30.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 3.sp,
                                        )
                                    }
                                }
                                Box(
                                    Modifier.weight(0.32f).fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ExpressiveRoundButton(
                                        enabled = hasPrevious,
                                        accent = accent,
                                        onClick = onPrevious,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipPrevious,
                                            contentDescription = "Previous",
                                            tint = onAccent,
                                            modifier = Modifier.size(40.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            Row(
                                Modifier.fillMaxWidth().height(92.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.width(92.dp).fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ExpressiveRoundButton(
                                        enabled = hasNext,
                                        accent = accent,
                                        onClick = onNext,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = "Next",
                                            tint = onAccent,
                                            modifier = Modifier.size(40.dp),
                                        )
                                    }
                                }
                                WavySeekbar(
                                    shown = shown,
                                    durationMs = durationMs,
                                    isPlaying = isPlaying,
                                    accent = accent,
                                    ink = ink,
                                    inkVariant = inkVariant,
                                    onScrub = onScrub,
                                    onScrubFinished = onScrubFinished,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Spacer(Modifier.height(14.dp))
                            // 4. Floating pill dock, as in the reference:
                            // lyrics, queue and the named audio output.
                            ExpressiveDock(
                                lyricsOpen = lyricsOpen,
                                queueOpen = queueOpen,
                                ink = ink,
                                accent = accent,
                                onAccent = onAccent,
                                accountName = accountName,
                                onToggleLyrics = onToggleLyrics,
                                onToggleQueue = onToggleQueue,
                                onOpenOutput = onOpenOutput,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
        overlays()
    }
    }
}


/** Floating translucent pill: Letras, Cola and the named output. */
@Composable
private fun ExpressiveDock(
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    ink: Color,
    accent: Color,
    onAccent: Color,
    accountName: String?,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onOpenOutput: () -> Unit,
) {
    val outputName = rememberAudioOutputName(accountName)
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(ink.copy(alpha = 0.08f))
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ExpressiveDockItem(
            label = "Letras",
            selected = lyricsOpen,
            ink = ink,
            accent = accent,
            onAccent = onAccent,
            onClick = onToggleLyrics,
        ) {
            Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = it, modifier = Modifier.size(20.dp))
        }
        ExpressiveDockItem(
            label = "Cola",
            selected = queueOpen,
            ink = ink,
            accent = accent,
            onAccent = onAccent,
            onClick = onToggleQueue,
        ) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = it, modifier = Modifier.size(20.dp))
        }
        Row(
            Modifier.clip(RoundedCornerShape(999.dp))
                .background(ink.copy(alpha = 0.12f))
                .clickable { onOpenOutput() }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
            Text(
                text = outputName,
                color = ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExpressiveDockItem(
    label: String,
    selected: Boolean,
    ink: Color,
    accent: Color,
    onAccent: Color,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val content = if (selected) onAccent else ink
    Row(
        Modifier.clip(RoundedCornerShape(999.dp))
            .background(if (selected) accent else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        icon(content)
        Text(
            text = label,
            color = content,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** Drag handle and playback source, the only chrome over the cover. */
@Composable
private fun ExpressiveTopBar(
    playbackSourceLabel: String?,
    onOpenPlaybackSource: () -> Unit,
    ink: Color,
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.width(44.dp).height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ink.copy(alpha = 0.55f)),
        )
        if (!playbackSourceLabel.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = playbackSourceLabel,
                color = ink.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(RoundedCornerShape(999.dp))
                    .clickable { onOpenPlaybackSource() }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ExpressiveRoundButton(
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "expressiveRound",
    )
    Box(
        Modifier.size(84.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(accent.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.scale(if (enabled) 1f else 0.9f)) { content() }
    }
}

/**
 * The wavy seekbar: a travelling sine over the played part that flattens
 * when paused, a tall capsule thumb, a straight remainder, full drag/tap
 * seeking through the same [onScrub]/[onScrubFinished] the thin slider uses.
 */
@Composable
private fun WavySeekbar(
    shown: () -> Float,
    durationMs: Long,
    isPlaying: Boolean,
    accent: Color,
    ink: Color,
    inkVariant: Color,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val amplitude by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "expressiveWaveAmplitude",
    )
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            phase += (now - last) / 1_000_000_000f * 2.4f
            last = now
        }
    }

    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(44.dp)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown()
                            fun fractionAt(x: Float) = (x / size.width).coerceIn(0f, 1f)
                            dragFraction = fractionAt(down.position.x)
                            onScrub(dragFraction!!)
                            var change = down
                            while (change.pressed) {
                                val event = awaitPointerEvent()
                                change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.pressed) {
                                    dragFraction = fractionAt(change.position.x)
                                    onScrub(dragFraction!!)
                                    change.consume()
                                }
                            }
                            dragFraction = null
                            onScrubFinished()
                        }
                    }
                },
        ) {
            val fraction = (dragFraction ?: shown()).coerceIn(0f, 1f)
            val centerY = size.height / 2f
            val playedX = size.width * fraction
            val maxAmplitude = size.height * 0.30f * amplitude
            val wavelength = 56.dp.toPx()

            // Remainder: a straight, quiet line.
            drawLine(
                color = ink.copy(alpha = 0.28f),
                start = Offset(playedX, centerY),
                end = Offset(size.width, centerY),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Played: the travelling sine, flat when paused.
            if (playedX > 0f) {
                val path = Path()
                var x = 0f
                while (x <= playedX) {
                    val y = centerY + sin((x / wavelength) * 2f * PI.toFloat() - phase) * maxAmplitude
                    if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                    x += 3f
                }
                path.lineTo(
                    playedX,
                    centerY + sin((playedX / wavelength) * 2f * PI.toFloat() - phase) * maxAmplitude,
                )
                drawPath(
                    path = path,
                    color = accent,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            // Thumb: a tall capsule standing on the wave.
            val thumbWidth = 7.dp.toPx()
            val thumbHeight = 34.dp.toPx()
            drawRoundRect(
                color = ink,
                topLeft = Offset(
                    (playedX - thumbWidth / 2f).coerceIn(0f, size.width - thumbWidth),
                    centerY - thumbHeight / 2f,
                ),
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f),
            )
        }
        val fraction = (dragFraction ?: shown()).coerceIn(0f, 1f)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatExpressiveTime((fraction * durationMs).toLong()),
                color = inkVariant,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
            )
            Text(
                text = formatExpressiveTime(durationMs),
                color = inkVariant,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
            )
        }
    }
}

private fun formatExpressiveTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
