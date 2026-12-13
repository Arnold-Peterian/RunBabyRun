package com.example.journeytrack

// RunBabyRun - Milestone 3
// Arnold Ruhunda - 3097100

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.*

import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.core.content.ContextCompat

import com.example.journeytrack.ui.theme.JourneyTrackTheme

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import kotlinx.coroutines.delay
// Shared accent colour keeps the interface consistent across screens.
private val Green = Color(0xFF16865B)

// Android entry point: hosts the Compose interface inside the application theme.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            JourneyTrackTheme {
                RunBabyRunApp()
            }
        }
    }
}

@Composable
fun RunBabyRunApp() {

    // Compose state retains the selected tab and session values across recompositions.
    var selectedTab by remember { mutableIntStateOf(0) }
    var isRunning by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    // Session steps are independent of the daily baseline.
    var sessionSteps by remember { mutableIntStateOf(0) }
    var lastRawSteps by remember { mutableStateOf<Int?>(null) }
    var sessionRawSteps by remember { mutableStateOf<Int?>(null) }
    // Default fitness goals and appearance; these settings are currently in memory.
    var dailyGoal by remember { mutableFloatStateOf(5000f) }
    var weeklyGoal by remember { mutableFloatStateOf(35000f) }
    var darkMode by remember { mutableStateOf(false) }

    // Increment the session timer while the run is active in this composition.
    LaunchedEffect(isRunning) {
        while (isRunning) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    val context = LocalContext.current
    // Open local storage and restore previously completed sessions.
    val database = remember(context) { DatabaseHelper(context.applicationContext) }
    var savedRuns by remember { mutableStateOf(emptyList<RunSession>()) }
    var storageMessage by remember { mutableStateOf("") }
    // Load stored records when the database helper is first available.
    LaunchedEffect(database) {
        try {
            savedRuns = database.getAllRuns()
        } catch (e: android.database.sqlite.SQLiteException) {
            storageMessage = "Unable to load saved runs."
        }
    }
    // Release the database helper when the app composition is disposed.
    DisposableEffect(database) {
        onDispose { database.close() }
    }

    var dailySteps by remember { mutableIntStateOf(0) }
    var sensorAvailable by remember { mutableStateOf(false) }

    // Store the daily sensor baseline locally so it can survive app restarts.
    val preferences = remember(context) {
        context.getSharedPreferences(
            "RunBabyRunSteps",
            android.content.Context.MODE_PRIVATE
        )
    }

    // Android 10 and later require runtime activity recognition permission.
    var hasActivityPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACTIVITY_RECOGNITION
                    ) == PackageManager.PERMISSION_GRANTED
        )
    }

    // Update permission state when the user responds to the system dialog.
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasActivityPermission = granted
    }

    // Receive cumulative hardware step readings and convert them into daily counts.
    val stepCounterHelper = remember(context) {
        StepCounterHelper(context) { rawSteps ->

            val today = SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
            ).format(Date())

            val savedDate = preferences.getString("step_date", null)
            var baseline = preferences.getInt("step_baseline", -1)

            // Reset the baseline on a new date, first reading or counter reset.
            if (
                savedDate != today ||
                baseline < 0 ||
                rawSteps < baseline
            ) {
                baseline = rawSteps

                preferences.edit()
                    .putString("step_date", today)
                    .putInt("step_baseline", baseline)
                    .apply()
            }

            // Subtract the baseline and prevent negative daily totals.
            dailySteps = (rawSteps - baseline).coerceAtLeast(0)

            // Count only new sensor readings during an active run.
            if (isRunning) {
                val previous = sessionRawSteps
                if (previous != null && rawSteps >= previous) {
                    sessionSteps += rawSteps - previous
                }
                sessionRawSteps = rawSteps
            }
            lastRawSteps = rawSteps
        }
    }

    // Request permission once when this composition starts, if required.
    LaunchedEffect(Unit) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !hasActivityPermission
        ) {
            permissionLauncher.launch(
                Manifest.permission.ACTIVITY_RECOGNITION
            )
        }
    }

    // Register the sensor only when available and permitted; unregister on disposal.
    DisposableEffect(hasActivityPermission) {

        sensorAvailable = stepCounterHelper.isAvailable()

        if (hasActivityPermission && sensorAvailable) {
            val started = stepCounterHelper.start()

            if (!started) {
                sensorAvailable = false
            }
        }

        onDispose {
            stepCounterHelper.stop()
        }
    }

    // Apply the selected light or dark colour scheme to all screens.
    MaterialTheme(
        colorScheme = if (darkMode) darkColorScheme() else lightColorScheme()
    ) {

        Scaffold(
            bottomBar = {

                // Define the five destinations in the custom bottom navigation bar.
                val tabs = listOf(
                    "Home" to "⌂",
                    "Run" to "●",
                    "Leaderboard" to "🏆",
                    "Stats" to "▥",
                    "Settings" to "⚙"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {

                    tabs.forEachIndexed { index, tab ->

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    selectedTab = index
                                }
                                .padding(4.dp)
                                .background(
                                    if (selectedTab == index) {
                                        Green.copy(alpha = 0.12f)
                                    } else {
                                        Color.Transparent
                                    },
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Text(
                                text = tab.second,
                                fontSize = 20.sp,
                                color = if (selectedTab == index) Green
                                else MaterialTheme.colorScheme.onSurface
                            )

                            Text(
                                text = tab.first,
                                fontSize = 10.sp,
                                color = if (selectedTab == index) Green
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

        ) { padding ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {

                // Display the selected screen and pass shared state through parameters.
                when (selectedTab) {

                    // Home active time combines today's saved runs and the active timer.
                    0 -> HomeScreen(
                        dailySteps = dailySteps,
                        dailyGoal = dailyGoal,
                        activeSeconds = savedRuns.filter { it.date.startsWith(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }.sumOf { it.duration } + if (isRunning) elapsedSeconds else 0,
                        sensorAvailable = sensorAvailable,
                        hasActivityPermission = hasActivityPermission,
                        onRunClick = { selectedTab = 1 }
                    )

                    1 -> RunScreen(
                        isRunning = isRunning,
                        onRunningChange = { running ->
                            // Reset a new run or save the completed session.
                            if (running) {
                                storageMessage = ""
                                elapsedSeconds = 0
                                sessionSteps = 0
                                sessionRawSteps = lastRawSteps
                            } else if (isRunning) {
                                // Save the session once, when Stop Run is pressed.
                                try {
                                    val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                                    val id = database.insertRun(
                                        date, sessionSteps,
                                        FitnessCalculator.calculateDistance(sessionSteps),
                                        FitnessCalculator.calculateCalories(sessionSteps),
                                        elapsedSeconds
                                    )
                                    // SQLite returns -1 on insert failure; refresh history after success.
                                    if (id == -1L) {
                                        storageMessage = "Run could not be saved."
                                    } else {
                                        storageMessage = "Run saved successfully."
                                        savedRuns = database.getAllRuns()
                                    }
                                } catch (e: android.database.sqlite.SQLiteException) {
                                    storageMessage = "Unable to save or refresh run history."
                                }
                                sessionRawSteps = null
                            }
                            isRunning = running
                        },
                        elapsedSeconds = elapsedSeconds,
                        sessionSteps = sessionSteps,
                        storageMessage = storageMessage,
                        sensorAvailable = sensorAvailable,
                        hasActivityPermission = hasActivityPermission
                    )

                    2 -> LeaderboardScreen(dailySteps)

                    3 -> StatsScreen(
                        dailySteps = dailySteps,
                        dailyGoal = dailyGoal,
                        weeklyGoal = weeklyGoal,
                        savedRuns = savedRuns,
                        storageMessage = storageMessage
                    )

                    4 -> SettingsScreen(
                        dailyGoal = dailyGoal,
                        onDailyGoalChange = { dailyGoal = it },
                        weeklyGoal = weeklyGoal,
                        onWeeklyGoalChange = { weeklyGoal = it },
                        darkMode = darkMode,
                        onDarkModeChange = { darkMode = it }
                    )
                }
            }
        }
    }
}

// HOME SCREEN

@Composable
fun HomeScreen(
    dailySteps: Int,
    dailyGoal: Float,
    activeSeconds: Int,
    sensorAvailable: Boolean,
    hasActivityPermission: Boolean,
    onRunClick: () -> Unit
) {

    // Reuse the calculator to keep goal progress within the valid 0–1 range.
    val progress = FitnessCalculator.calculateProgress(dailySteps, dailyGoal)

    Text(
        "RunBabyRun",
        fontSize = 30.sp,
        fontWeight = FontWeight.Bold
    )

    Text(
        "Every step takes you closer to your goal.",
        color = Color.Gray
    )

    Spacer(Modifier.height(25.dp))

    Text(
        "Today's Activity",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold
    )

    Spacer(Modifier.height(12.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryCard(
            "Steps",
            dailySteps.toString(),
            Modifier.weight(1f)
        )
        // Estimate energy expenditure from recorded steps.
        SummaryCard("Est. Calories", "${FitnessCalculator.calculateCalories(dailySteps)} kcal", Modifier.weight(1f))
    }

    Spacer(Modifier.height(10.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryCard("Est. Distance", FitnessCalculator.formatDistance(dailySteps), Modifier.weight(1f))
        SummaryCard("Total Run Time", FitnessCalculator.formatDuration(activeSeconds), Modifier.weight(1f))
    }

    Spacer(Modifier.height(25.dp))

    // Display the daily goal and its current value.
    SectionCard("Daily Step Goal") {

        Text(
            "$dailySteps / ${dailyGoal.toInt()} steps",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = Green
        )

        Text(
            if (dailySteps >= dailyGoal) {
                "Congratulations! You reached your daily goal."
            } else {
                "Keep moving towards your daily goal."
            },
            color = Color.Gray,
            fontSize = 13.sp
        )
    }

    Spacer(Modifier.height(15.dp))

    SectionCard("Step Counter Status") {

        Text(
            when {
                !hasActivityPermission ->
                    "Activity recognition permission is required."

                !sensorAvailable ->
                    "No compatible step counter sensor was detected."

                else ->
                    "Step counter is connected and listening for activity."
            },
            color = Color.Gray
        )
    }

    Spacer(Modifier.height(20.dp))

    Text(
        "Ready to get moving?",
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold
    )

    Spacer(Modifier.height(10.dp))

    Text("Start a running session and work towards your daily fitness goal.")

    Spacer(Modifier.height(18.dp))

    Button(
        onClick = onRunClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = Green)
    ) {
        Text("Start Running")
    }

    Spacer(Modifier.height(20.dp))

    SectionCard("Your Fitness Journey") {
        Text("• Track your daily steps")
        Text("• Work towards daily and weekly goals")
        Text("• Compare progress with friends")
        Text("• Monitor your activity statistics")
    }
}

// REUSABLE SUMMARY CARD
// Displays a labelled metric with consistent spacing and typography.
// REUSABLE SUMMARY CARD

@Composable
fun SummaryCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp)
    ) {

        Column(Modifier.padding(16.dp)) {

            Text(title, color = Color.Gray, fontSize = 13.sp)

            Spacer(Modifier.height(8.dp))

            Text(
                value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// RUN SESSION SCREEN

@Composable
fun RunScreen(
    isRunning: Boolean,
    onRunningChange: (Boolean) -> Unit,
    elapsedSeconds: Int,
    sessionSteps: Int,
    storageMessage: String,
    sensorAvailable: Boolean,
    hasActivityPermission: Boolean
) {

    Text(
        "Run Session",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold
    )

    Spacer(Modifier.height(8.dp))

    Text("Your running activity starts here.")

    Spacer(Modifier.height(22.dp))

    // Present session-specific values; distance and calories are estimates.
    SectionCard("Current Run") {

        Text("⏱ Duration: ${FitnessCalculator.formatDuration(elapsedSeconds)}")
        Text("👣 Session Steps: $sessionSteps")
        Text("🔥 Est. Calories: ${FitnessCalculator.calculateCalories(sessionSteps)} kcal")
        Text("📍 Est. Distance: ${FitnessCalculator.formatDistance(sessionSteps)}")
    }

    Spacer(Modifier.height(20.dp))

    Button(
        onClick = { onRunningChange(!isRunning) },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isRunning) Color.Red else Green
        )
    ) {
        Text(if (isRunning) "Stop Run" else "Start Run")
    }

    Spacer(Modifier.height(12.dp))

    Text(
        when {
            isRunning ->
                "Your run session is active."

            !hasActivityPermission ->
                "Grant activity recognition permission to track steps."

            !sensorAvailable ->
                "A compatible step counter sensor is not available."

            else ->
                "Press Start Run when you are ready."
        },
        color = Color.Gray
    )

    Spacer(Modifier.height(20.dp))

    if (storageMessage.isNotEmpty()) {
        Text(storageMessage)
        Spacer(Modifier.height(12.dp))
    }

    SectionCard("Run Information") {
        Text("Only steps recorded during this run are counted.")
        Text("Distance and calories are estimates. A compatible sensor is required for step readings.")
    }
}

// LEADERBOARD SCREEN

@Composable
fun LeaderboardScreen(dailySteps: Int) {
    val context = LocalContext.current
    val helper = remember(context) { LeaderboardHelper(context) }
    // Reload saved records whenever a friend is added, edited or removed.
    var revision by remember { mutableIntStateOf(0) }
    val entries = remember(dailySteps, revision) { helper.getLeaderboard(dailySteps) }
    val position = entries.indexOfFirst { it.isCurrentUser } + 1
    var showDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Text("Leaderboard", fontSize = 28.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text("Offline leaderboard: friend step totals are entered manually. Update them daily for a fair comparison.")
    Spacer(Modifier.height(20.dp))
    SectionCard("Your Position") {
        Text("#$position of ${entries.size}", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Your recorded daily steps: $dailySteps")
    }
    Spacer(Modifier.height(15.dp))
    SectionCard("Friends Leaderboard") {
        // Display participants in descending step order.
        entries.forEachIndexed { index, entry ->
            Text("${index + 1}. ${entry.name} — ${entry.steps} steps",
                fontWeight = if (entry.isCurrentUser) FontWeight.Bold else FontWeight.Normal)
            if (!entry.isCurrentUser) {
                Row {
                    TextButton(onClick = {
                        name = entry.name
                        steps = entry.steps.toString()
                        editing = true
                        error = ""
                        showDialog = true
                    }) { Text("Edit") }
                    TextButton(onClick = {
                        helper.removeFriend(entry.name)
                        revision++
                    }) { Text("Remove") }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (entries.size == 1) Text("No friends added yet.")
    }
    Spacer(Modifier.height(18.dp))
    Button(onClick = {
        name = ""
        steps = ""
        editing = false
        error = ""
        showDialog = true
    }, modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = Green)) {
        Text("Add Friend")
    }
    Spacer(Modifier.height(10.dp))
    OutlinedButton(onClick = {
        // Shares an invitation message, not a synchronized friend code.
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Join me on RunBabyRun and compare your daily steps!")
        }
        context.startActivity(Intent.createChooser(intent, "Share RunBabyRun"))
    }, modifier = Modifier.fillMaxWidth()) { Text("Share RunBabyRun") }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing) "Update Friend" else "Add Friend") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it },
                        label = { Text("Friend name") }, singleLine = true, enabled = !editing)
                    OutlinedTextField(value = steps, onValueChange = { steps = it },
                        label = { Text("Today's steps") }, singleLine = true)
                    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // Validate input before writing to SharedPreferences.
                    val count = steps.trim().toIntOrNull()
                    if (name.isBlank() || name.trim().equals("You", ignoreCase = true) || count == null || count < 0) {
                        error = "Enter a friend name and a valid non-negative step count."
                    } else if (helper.addFriend(name, count)) {
                        revision++
                        showDialog = false
                    } else {
                        error = "Unable to save friend."
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}

// STATS SCREEN

@Composable
fun StatsScreen(
    dailySteps: Int,
    dailyGoal: Float,
    weeklyGoal: Float,
    savedRuns: List<RunSession>,
    storageMessage: String
) {

    // Reuse the calculator to keep goal progress within the valid 0–1 range.
    val progress = FitnessCalculator.calculateProgress(dailySteps, dailyGoal)

    // Calculate this calendar week's completed runs (Monday to Sunday).
    val weekStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val daysSinceMonday = (get(Calendar.DAY_OF_WEEK) + 5) % 7
        add(Calendar.DAY_OF_YEAR, -daysSinceMonday)
    }
    val weekEnd = (weekStart.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, 7)
    }
    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    // Include only records dated within this week; ignore unparseable dates.
    val weeklyRuns = savedRuns.filter { run ->
        val date = runCatching { dateFormat.parse(run.date) }.getOrNull()
        date != null && date.time >= weekStart.timeInMillis &&
                date.time < weekEnd.timeInMillis
    }
    // Aggregate recorded run steps and calculate weekly goal completion.
    val weeklySteps = weeklyRuns.sumOf { it.steps }
    val weeklyProgress = FitnessCalculator.calculateProgress(weeklySteps, weeklyGoal)

    Text(
        "Your Progress",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold
    )

    Spacer(Modifier.height(8.dp))

    Text("Review your fitness activity and goals.")

    Spacer(Modifier.height(20.dp))

    SummaryCard("Today's Steps", dailySteps.toString())

    Spacer(Modifier.height(10.dp))

    SummaryCard("Weekly Run Steps", weeklySteps.toString())

    Spacer(Modifier.height(10.dp))

    SummaryCard("Today’s Est. Calories", "${FitnessCalculator.calculateCalories(dailySteps)} kcal")

    Spacer(Modifier.height(20.dp))

    SectionCard("Daily Goal Progress") {

        Text("$dailySteps / ${dailyGoal.toInt()} steps")

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = Green
        )
    }

    Spacer(Modifier.height(15.dp))

    SectionCard("Weekly Goal Progress") {

        Text("$weeklySteps / ${weeklyGoal.toInt()} run steps")
        LinearProgressIndicator(
            progress = { weeklyProgress },
            modifier = Modifier.fillMaxWidth(),
            color = Green
        )
        Text("Monday to Sunday: completed runs only.", color = Color.Gray)
    }

    Spacer(Modifier.height(15.dp))

    // Summarise the same filtered records to keep weekly totals consistent.
    SectionCard("This Week's Running Activity") {
        Text("Completed runs: ${weeklyRuns.size}")
        Text("Est. distance: ${String.format(Locale.US, "%.2f", weeklyRuns.sumOf { it.distance })} km")
        Text("Est. calories: ${weeklyRuns.sumOf { it.calories }} kcal")
        Text("Duration: ${FitnessCalculator.formatDuration(weeklyRuns.sumOf { it.duration })}")
    }

    Spacer(Modifier.height(15.dp))

    // Display permanent running history, newest first.
    SectionCard("Running History") {
        Text("Completed runs: ${savedRuns.size}")
        if (storageMessage.isNotEmpty()) Text(storageMessage)
        if (savedRuns.isEmpty()) {
            Text("No saved runs yet. Start and stop a run to create a record.")
        } else {
            savedRuns.forEach { run ->
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(run.date, fontWeight = FontWeight.Bold)
                Text("Steps: ${run.steps}")
                Text("Duration: ${FitnessCalculator.formatDuration(run.duration)}")
                Text("Est. distance: ${String.format(Locale.US, "%.2f", run.distance)} km")
                Text("Est. calories: ${run.calories} kcal")
            }
        }
    }
    Spacer(Modifier.height(15.dp))

    SectionCard("Progress Overview") {
        Text("Your daily step readings are supplied by the device step counter.")
    }
}

// SETTINGS SCREEN

@Composable
fun SettingsScreen(
    dailyGoal: Float,
    onDailyGoalChange: (Float) -> Unit,
    weeklyGoal: Float,
    onWeeklyGoalChange: (Float) -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit
) {

    Text(
        "Settings",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold
    )

    Spacer(Modifier.height(10.dp))

    Text("Personalise your RunBabyRun experience.")

    Spacer(Modifier.height(20.dp))

    // Display the daily goal and its current value.
    SectionCard("Daily Step Goal") {

        Text(
            "${dailyGoal.toInt()} steps",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Slider(
            value = dailyGoal,
            onValueChange = onDailyGoalChange,
            valueRange = 1000f..20000f,
            steps = 18
        )
    }

    Spacer(Modifier.height(15.dp))

    SectionCard("Weekly Step Goal") {

        Text(
            "${weeklyGoal.toInt()} steps",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Slider(
            value = weeklyGoal,
            onValueChange = onWeeklyGoalChange,
            valueRange = 5000f..100000f,
            steps = 18
        )
    }

    Spacer(Modifier.height(15.dp))

    // Forward switch changes to the parent so the whole app updates.
    SectionCard("Appearance") {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text("Dark Mode")

            Switch(
                checked = darkMode,
                onCheckedChange = onDarkModeChange
            )
        }
    }

    Spacer(Modifier.height(15.dp))

    SectionCard("About") {
        Text("RunBabyRun")
        Text("Version 1.0")
        Text("Your personal fitness and step tracking application.")
    }
}

// REUSABLE SECTION CARD
// Accepts composable content so different screens can share one card layout.
// REUSABLE SECTION CARD

@Composable
fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {

        Column(Modifier.padding(16.dp)) {

            Text(
                title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            content()
        }
    }
}
