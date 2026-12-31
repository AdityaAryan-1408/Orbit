package com.orbit.app.feature.workouts

import android.Manifest
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.orbit.app.core.database.WorkoutEntity
import com.orbit.app.core.database.WorkoutType
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.workouts.WorkoutMetrics
import com.orbit.app.core.workouts.WorkoutStreakStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WorkoutsScreen(
    workouts: List<WorkoutEntity>,
    stats: WorkoutStreakStats,
    liveState: LiveWorkoutState,
    userWeightKg: Float,
    userHeightCm: Float,
    onSaveBodyProfile: (Float, Float) -> Unit,
    onStartLiveWorkout: (WorkoutType) -> Unit,
    onToggleLivePause: () -> Unit,
    onFinishLiveWorkout: () -> Unit,
    onConsumeFinishedDraft: () -> Unit,
    onLogWorkout: (
        type: WorkoutType,
        title: String,
        durationMinutes: Int,
        distanceKm: Double?,
        calories: Int?,
        notes: String,
        imagePaths: List<String>,
        routePointsJson: String,
        avgPaceMinPerKm: Double?
    ) -> Unit,
    onDeleteWorkout: (WorkoutEntity) -> Unit,
    onImportImage: suspend (android.net.Uri) -> String?,
    modifier: Modifier = Modifier
) {
    val colors = LocalOrbitColors.current
    var showAddSheet by remember { mutableStateOf(false) }
    var showBodyProfileSheet by remember { mutableStateOf(false) }
    var selectedWorkout by remember { mutableStateOf<WorkoutEntity?>(null) }
    var pendingLiveType by remember { mutableStateOf<WorkoutType?>(null) }

    var initialType by remember { mutableStateOf(WorkoutType.WALKING) }
    var initialMinutes by remember { mutableStateOf(30) }
    var initialDistanceKm by remember { mutableStateOf<Double?>(null) }
    var initialCalories by remember { mutableStateOf<Int?>(null) }
    var initialRouteJson by remember { mutableStateOf("") }
    var initialPace by remember { mutableStateOf<Double?>(null) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    val allPhotos = remember(workouts) { workouts.flatMap { it.imagePaths } }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val typeToStart = pendingLiveType ?: WorkoutType.WALKING
        pendingLiveType = null
        onStartLiveWorkout(typeToStart)
    }

    LaunchedEffect(liveState.finishedDraft) {
        val draft = liveState.finishedDraft
        if (draft != null) {
            initialType = draft.type
            initialMinutes = draft.durationMinutes
            initialDistanceKm = draft.distanceKm.takeIf { it > 0.0 }
            initialCalories = draft.calories.takeIf { it > 0 }
            initialRouteJson = draft.routePointsJson
            initialPace = draft.avgPaceMinPerKm
            showAddSheet = true
            onConsumeFinishedDraft()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Workouts",
                        style = MaterialTheme.typography.displayMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (stats.workedOutToday) "Active today • Streak safe" else "Log today to keep your streak",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                Button(
                    onClick = {
                        initialType = WorkoutType.WALKING
                        initialMinutes = 30
                        initialDistanceKm = null
                        initialCalories = null
                        initialRouteJson = ""
                        initialPace = null
                        showAddSheet = true
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Log", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Body Profile chip (Weight & Height for calorie estimation)
        item {
            GlassChip(selected = false, onClick = { showBodyProfileSheet = true }) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonitorWeight,
                        contentDescription = null,
                        tint = colors.accentText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${userWeightKg.roundToInt()} kg • ${userHeightCm.roundToInt()} cm • Edit for calories",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary
                    )
                }
            }
        }

        // Streak Hero Card
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "${stats.currentStreakDays}-Day Streak",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Best: ${stats.longestStreakDays} days • ${stats.totalWorkouts} total workouts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    // Mon - Sun weekly pills
                    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dayLabels.forEachIndexed { index, label ->
                            val active = stats.weeklyActiveDays.getOrElse(index) { false }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (active) colors.accent else colors.glassTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (active) colors.onAccent else colors.textSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WorkoutStatPill(
                            label = "Minutes",
                            value = "${stats.totalMinutes}",
                            modifier = Modifier.weight(1f)
                        )
                        WorkoutStatPill(
                            label = "Distance",
                            value = String.format(Locale.US, "%.1f km", stats.totalDistanceKm),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Live GPS Workout Tracker Card + OpenStreetMap
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (liveState.isActive) {
                        val mins = liveState.elapsedSeconds / 60
                        val secs = liveState.elapsedSeconds % 60
                        val pace = WorkoutMetrics.computeAvgPaceMinPerKm(liveState.elapsedSeconds, liveState.distanceKm)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (liveState.isPaused) "${liveState.type.label} • Paused" else "Live ${liveState.type.label}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.accentText
                                )
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onToggleLivePause, shape = CircleShape) {
                                    Icon(
                                        imageVector = if (liveState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = null,
                                        tint = colors.accentText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (liveState.isPaused) " Resume" else " Pause",
                                        color = colors.textPrimary
                                    )
                                }
                                Button(
                                    onClick = onFinishLiveWorkout,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent
                                    )
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(" Finish")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WorkoutStatPill(
                                label = "Distance",
                                value = String.format(Locale.US, "%.2f km", liveState.distanceKm),
                                modifier = Modifier.weight(1f)
                            )
                            WorkoutStatPill(
                                label = "Pace",
                                value = WorkoutMetrics.formatPace(pace),
                                modifier = Modifier.weight(1f)
                            )
                            WorkoutStatPill(
                                label = "Calories",
                                value = "${liveState.estimatedCalories} kcal",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OrbitRouteMap(
                            points = liveState.routePoints,
                            followLatest = true,
                            height = 220.dp
                        )
                    } else {
                        Text(
                            text = "Start Live GPS Workout",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Records your route on OpenStreetMap, distance, pace & calories — even with the screen locked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                WorkoutType.WALKING,
                                WorkoutType.JOGGING,
                                WorkoutType.RUNNING,
                                WorkoutType.CYCLING
                            ).forEach { type ->
                                GlassChip(
                                    selected = false,
                                    onClick = {
                                        pendingLiveType = type
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.accentText, modifier = Modifier.size(16.dp))
                                        Text(type.label, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Photo Gallery across all workouts
        if (allPhotos.isNotEmpty()) {
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Photo Gallery (${allPhotos.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            allPhotos.forEach { path ->
                                val bmp by produceState<ImageBitmap?>(initialValue = null, path) {
                                    value = loadBitmap(path, maxSample = 4)
                                }
                                bmp?.let {
                                    Image(
                                        bitmap = it,
                                        contentDescription = "Workout memory",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { previewImagePath = path }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Log Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    WorkoutType.WALKING,
                    WorkoutType.JOGGING,
                    WorkoutType.RUNNING,
                    WorkoutType.GYM,
                    WorkoutType.CYCLING
                ).forEach { type ->
                    GlassChip(
                        selected = false,
                        onClick = {
                            initialType = type
                            initialMinutes = 30
                            initialDistanceKm = null
                            initialCalories = null
                            initialRouteJson = ""
                            initialPace = null
                            showAddSheet = true
                        }
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = type.icon(),
                                contentDescription = null,
                                tint = colors.accentText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("+ ${type.label}", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                        }
                    }
                }
            }
        }

        if (workouts.isEmpty()) {
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "No workouts logged yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Tap Start Live GPS Workout or Log above to record your route, distance, calories, and streak.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else {
            items(workouts, key = { it.id }) { workout ->
                WorkoutHistoryCard(
                    workout = workout,
                    onOpenDetail = { selectedWorkout = workout },
                    onImageClick = { previewImagePath = it },
                    onDelete = { onDeleteWorkout(workout) }
                )
            }
        }
    }

    if (showAddSheet) {
        AddWorkoutSheet(
            initialType = initialType,
            initialDurationMinutes = initialMinutes,
            initialDistanceKm = initialDistanceKm,
            initialCalories = initialCalories,
            userWeightKg = userWeightKg,
            userHeightCm = userHeightCm,
            onDismiss = {
                showAddSheet = false
                initialMinutes = 30
                initialDistanceKm = null
                initialCalories = null
                initialRouteJson = ""
                initialPace = null
            },
            onImportImage = onImportImage,
            onSave = { type, title, duration, distance, calories, notes, images ->
                onLogWorkout(
                    type,
                    title,
                    duration,
                    distance,
                    calories,
                    notes,
                    images,
                    initialRouteJson,
                    initialPace
                )
                showAddSheet = false
                initialMinutes = 30
                initialDistanceKm = null
                initialCalories = null
                initialRouteJson = ""
                initialPace = null
            }
        )
    }

    if (showBodyProfileSheet) {
        BodyProfileSheet(
            initialWeightKg = userWeightKg,
            initialHeightCm = userHeightCm,
            onDismiss = { showBodyProfileSheet = false },
            onSave = { w, h ->
                onSaveBodyProfile(w, h)
                showBodyProfileSheet = false
            }
        )
    }

    val detailWorkout = selectedWorkout
    if (detailWorkout != null) {
        WorkoutDetailSheet(
            workout = detailWorkout,
            onImageClick = { previewImagePath = it },
            onDismiss = { selectedWorkout = null }
        )
    }

    if (previewImagePath != null) {
        Dialog(onDismissRequest = { previewImagePath = null }) {
            val bmp by produceState<ImageBitmap?>(initialValue = null, previewImagePath) {
                value = loadBitmap(previewImagePath!!)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceBase)
                    .padding(8.dp)
            ) {
                bmp?.let {
                    Image(
                        bitmap = it,
                        contentDescription = "Workout photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
                IconButton(
                    onClick = { previewImagePath = null },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun WorkoutStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalOrbitColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.glassTint)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1)
    }
}

@Composable
private fun WorkoutHistoryCard(
    workout: WorkoutEntity,
    onOpenDetail: () -> Unit,
    onImageClick: (String) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }
    val dateLabel = remember(workout.dateEpochDay) {
        LocalDate.ofEpochDay(workout.dateEpochDay).format(dateFmt)
    }
    val hasRoute = workout.routePoints.size >= 2

    GlassCard(onClick = onOpenDetail) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.accentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = workout.type.icon(),
                            contentDescription = null,
                            tint = colors.accentText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = workout.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildString {
                            append(dateLabel)
                            append(" • ${workout.durationMinutes} min")
                            workout.distanceKm?.let {
                                append(" • ${String.format(Locale.US, "%.2f km", it)}")
                            }
                            workout.calories?.let {
                                append(" • $it kcal")
                            }
                            if (hasRoute) append(" • Map")
                        }
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Workout",
                        tint = colors.textSecondary
                    )
                }
            }

            if (workout.notes.isNotBlank()) {
                Text(
                    text = workout.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            if (workout.imagePaths.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    workout.imagePaths.forEach { path ->
                        val bmp by produceState<ImageBitmap?>(initialValue = null, path) {
                            value = loadBitmap(path, maxSample = 4)
                        }
                        bmp?.let {
                            Image(
                                bitmap = it,
                                contentDescription = "Workout photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onImageClick(path) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutDetailSheet(
    workout: WorkoutEntity,
    onImageClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d • h:mm a") }
    val whenText = remember(workout.loggedAtEpochMs) {
        Instant.ofEpochMilli(workout.loggedAtEpochMs).atZone(ZoneId.systemDefault()).format(timeFmt)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBase,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(workout.title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Text(whenText, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)

            if (workout.routePoints.isNotEmpty()) {
                OrbitRouteMap(
                    points = workout.routePoints,
                    followLatest = false,
                    height = 240.dp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkoutStatPill(label = "Duration", value = "${workout.durationMinutes}m", modifier = Modifier.weight(1f))
                WorkoutStatPill(
                    label = "Distance",
                    value = workout.distanceKm?.let { String.format(Locale.US, "%.2f km", it) } ?: "--",
                    modifier = Modifier.weight(1f)
                )
                WorkoutStatPill(
                    label = "Calories",
                    value = workout.calories?.let { "$it kcal" } ?: "--",
                    modifier = Modifier.weight(1f)
                )
            }

            workout.avgPaceMinPerKm?.let { pace ->
                Text(
                    text = "Average pace: ${WorkoutMetrics.formatPace(pace)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.accentText
                )
            }

            if (workout.notes.isNotBlank()) {
                Text(workout.notes, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            }

            if (workout.imagePaths.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    workout.imagePaths.forEach { path ->
                        val bmp by produceState<ImageBitmap?>(initialValue = null, path) {
                            value = loadBitmap(path, maxSample = 4)
                        }
                        bmp?.let {
                            Image(
                                bitmap = it,
                                contentDescription = "Workout photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onImageClick(path) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BodyProfileSheet(
    initialWeightKg: Float,
    initialHeightCm: Float,
    onDismiss: () -> Unit,
    onSave: (Float, Float) -> Unit
) {
    val colors = LocalOrbitColors.current
    var weightKg by remember { mutableFloatStateOf(initialWeightKg) }
    var heightCm by remember { mutableFloatStateOf(initialHeightCm) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBase,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Body Profile", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Text(
                "Used locally to estimate calories burned during workouts.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Weight: ${weightKg.roundToInt()} kg", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Slider(
                    value = weightKg,
                    onValueChange = { weightKg = it },
                    valueRange = 30f..180f,
                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Height: ${heightCm.roundToInt()} cm", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Slider(
                    value = heightCm,
                    onValueChange = { heightCm = it },
                    valueRange = 120f..220f,
                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                )
            }

            Button(
                onClick = { onSave(weightKg, heightCm) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Save Profile")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddWorkoutSheet(
    initialType: WorkoutType,
    initialDurationMinutes: Int = 30,
    initialDistanceKm: Double? = null,
    initialCalories: Int? = null,
    userWeightKg: Float = 70f,
    userHeightCm: Float = 170f,
    onDismiss: () -> Unit,
    onImportImage: suspend (android.net.Uri) -> String?,
    onSave: (
        type: WorkoutType,
        title: String,
        durationMinutes: Int,
        distanceKm: Double?,
        calories: Int?,
        notes: String,
        imagePaths: List<String>
    ) -> Unit
) {
    val colors = LocalOrbitColors.current
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(initialType) }
    var title by remember { mutableStateOf("") }
    var durationText by remember(initialDurationMinutes) { mutableStateOf(initialDurationMinutes.toString()) }
    var distanceText by remember(initialDistanceKm) {
        mutableStateOf(initialDistanceKm?.let { String.format(Locale.US, "%.2f", it) }.orEmpty())
    }
    var caloriesText by remember(initialCalories) {
        mutableStateOf(initialCalories?.toString().orEmpty())
    }
    var notes by remember { mutableStateOf("") }
    var imagePaths by remember { mutableStateOf<List<String>>(emptyList()) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val imported = uris.mapNotNull { onImportImage(it) }
                imagePaths = (imagePaths + imported).distinct()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBase,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Log Workout", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkoutType.entries.forEach { entry ->
                    GlassChip(selected = type == entry, onClick = { type = entry }) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (type == entry) colors.accentText else colors.textPrimary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title (optional, defaults to ${type.label})") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Duration (minutes)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15, 30, 45, 60, 90).forEach { mins ->
                    GlassChip(
                        selected = durationText == mins.toString(),
                        onClick = { durationText = mins.toString() }
                    ) {
                        Text(
                            text = "${mins}m",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (durationText == mins.toString()) colors.accentText else colors.textPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Minutes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { distanceText = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                    label = { Text("Distance (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = caloriesText,
                onValueChange = { caloriesText = it.filter(Char::isDigit).take(5) },
                label = { Text("Calories (auto-estimated if blank)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (how did it feel?)") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = {
                    imagePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    tint = colors.accentText,
                    modifier = Modifier.size(18.dp)
                )
                Text("  Add Photos (${imagePaths.size})", color = colors.textPrimary)
            }

            if (imagePaths.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    imagePaths.forEach { path ->
                        val bmp by produceState<ImageBitmap?>(initialValue = null, path) {
                            value = loadBitmap(path, maxSample = 4)
                        }
                        Box {
                            bmp?.let {
                                Image(
                                    bitmap = it,
                                    contentDescription = "Selected photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove photo",
                                tint = colors.onAccent,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable { imagePaths = imagePaths - path }
                            )
                        }
                    }
                }
            }

            val mins = durationText.toIntOrNull() ?: 0
            val dist = distanceText.toDoubleOrNull()
            val autoCals = caloriesText.toIntOrNull() ?: if (mins > 0) {
                WorkoutMetrics.estimateCalories(
                    type = type,
                    durationSeconds = mins * 60,
                    weightKg = userWeightKg,
                    heightCm = userHeightCm,
                    distanceKm = dist ?: 0.0
                )
            } else null

            Button(
                onClick = {
                    onSave(
                        type,
                        title.ifBlank { type.label },
                        mins.coerceAtLeast(1),
                        dist,
                        autoCals,
                        notes,
                        imagePaths
                    )
                },
                enabled = mins > 0,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(if (autoCals != null) "Save Workout (~$autoCals kcal)" else "Save Workout")
            }
        }
    }
}

private fun WorkoutType.icon(): ImageVector = when (this) {
    WorkoutType.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
    WorkoutType.JOGGING, WorkoutType.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
    WorkoutType.CYCLING -> Icons.AutoMirrored.Rounded.DirectionsBike
    WorkoutType.GYM -> Icons.Rounded.FitnessCenter
    WorkoutType.YOGA -> Icons.Rounded.SelfImprovement
    WorkoutType.SPORTS -> Icons.Rounded.SportsBasketball
    WorkoutType.OTHER -> Icons.Rounded.FitnessCenter
}

private suspend fun loadBitmap(path: String, maxSample: Int = 1): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val file = File(path)
        if (!file.exists()) return@runCatching null
        val opts = BitmapFactory.Options().apply { inSampleSize = maxSample }
        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
    }.getOrNull()
}
