package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.sin

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MainStudyOSApp(viewModel: StudyViewModel) {
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val subjects by viewModel.allSubjects.collectAsStateWithLifecycle()
    val studyBlocks by viewModel.allStudyBlocks.collectAsStateWithLifecycle()
    val documents by viewModel.allDocuments.collectAsStateWithLifecycle()
    val notes by viewModel.allNotes.collectAsStateWithLifecycle()
    val flashcards by viewModel.allFlashcards.collectAsStateWithLifecycle()
    val studyLogs by viewModel.allStudyLogs.collectAsStateWithLifecycle()
    val quizScores by viewModel.allQuizScores.collectAsStateWithLifecycle()
    val milestones by viewModel.allMilestones.collectAsStateWithLifecycle()
    val streak by viewModel.studyStreak.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf("home") }
    var selectedSubjectForDashboard by remember { mutableStateOf<Subject?>(null) }

    // Recover streak if needed on app launch
    LaunchedEffect(Unit) {
        viewModel.checkAndRecoverStreakOnInactivity()
    }

    // Apply custom font selection for Dyslexia Mode (generous tracking and wider families)
    val customFontFamily = if (profile.dyslexiaModeOn) FontFamily.Monospace else FontFamily.SansSerif
    val extraSpacingModifier = if (profile.dyslexiaModeOn) Modifier.padding(vertical = 4.dp) else Modifier

    // Theme integration using database states
    val isColorDark = profile.darkModeOn
    val appColors = if (isColorDark) {
        darkColorScheme(
            primary = Color(0xFF64B5F6),
            secondary = Color(0xFFFFB74D),
            background = Color(0xFF121212),
            surface = Color(0xFF1E1E1E),
            onPrimary = Color(0xFF0D47A1),
            onSecondary = Color(0xFFE65100),
            onBackground = Color(0xFFE0E0E0),
            onSurface = Color(0xFFFFFFFF)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF1976D2),
            secondary = Color(0xFFF57C00),
            background = Color(0xFFF9FBE7),
            surface = Color(0xFFFFFFFF),
            onPrimary = Color(0xFFFFFFFF),
            onSecondary = Color(0xFFFFFFFF),
            onBackground = Color(0xFF212121),
            onSurface = Color(0xFF212121)
        )
    }

    MaterialTheme(colorScheme = appColors) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            if (!profile.isCompleted) {
                // Show Onboarding UI Wizard
                OnboardingWizardView(viewModel, currentFont = customFontFamily)
            } else {
                // Show Main App Shell
                Scaffold(
                    bottomBar = {
                        BottomNavBarView(
                            currentTab = currentTab,
                            onTabSelected = { currentTab = it },
                            viewModel = viewModel
                        )
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                fadeIn(animationSpec = spring()) with fadeOut(animationSpec = spring())
                            }, label = "TabNavigation"
                        ) { targetTab ->
                            when (targetTab) {
                                "home" -> HomeView(
                                    viewModel = viewModel,
                                    profile = profile,
                                    subjects = subjects,
                                    docs = documents,
                                    streak = streak,
                                    currentFont = customFontFamily,
                                    onSubjectClick = { selectedSubjectForDashboard = it }
                                )
                                "planner" -> PlannerView(
                                    viewModel = viewModel,
                                    subjects = subjects,
                                    blocks = studyBlocks,
                                    currentFont = customFontFamily
                                )
                                "library" -> LibraryView(
                                    viewModel = viewModel,
                                    subjects = subjects,
                                    docs = documents,
                                    notes = notes,
                                    currentFont = customFontFamily
                                )
                                "flashcards" -> FlashcardsView(
                                    viewModel = viewModel,
                                    subjects = subjects,
                                    flashcards = flashcards,
                                    currentFont = customFontFamily
                                )
                                "progress" -> ProgressView(
                                    viewModel = viewModel,
                                    profile = profile,
                                    subjects = subjects,
                                    studyLogs = studyLogs,
                                    scores = quizScores,
                                    streak = streak,
                                    milestones = milestones,
                                    currentFont = customFontFamily
                                )
                            }
                        }
                    }
                }
            }
            
            // Centralized Subject Dashboard Dialog Overlay
            selectedSubjectForDashboard?.let { currentSub ->
                val latestSub = subjects.find { it.id == currentSub.id } ?: currentSub
                SubjectDashboardView(
                    subject = latestSub,
                    viewModel = viewModel,
                    allNotes = notes,
                    allFlashcards = flashcards,
                    allStudyBlocks = studyBlocks,
                    allQuizScores = quizScores,
                    onClose = { selectedSubjectForDashboard = null },
                    currentFont = customFontFamily
                )
            }
        }
    }
}

// ==========================================
// 1. FIRST-TIME SETUP WIZARD (4 STEPS)
// ==========================================
@Composable
fun OnboardingWizardView(viewModel: StudyViewModel, currentFont: FontFamily) {
    var step by remember { mutableStateOf(1) }

    // Step 1: Personal Profile
    var fullName by remember { mutableStateOf("") }
    var university by remember { mutableStateOf("") }
    var courseProgram by remember { mutableStateOf("") }
    var yearSemester by remember { mutableStateOf("") }
    var studentId by remember { mutableStateOf("") }

    // Step 2: Academic Setup (Subjects generation)
    var subjectNameInput by remember { mutableStateOf("") }
    var selectedColorIndex by remember { mutableStateOf(0) }
    var subjectExamDaysInput by remember { mutableStateOf("14") }
    var tempSubjectsList = remember { mutableStateListOf<Subject>() }
    val cardColors = listOf("#F44336", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#2196F3", "#00BCD4", "#4CAF50")

    // Step 3: Preferences
    var studyHours by remember { mutableFloatStateOf(4.0f) }
    var preferredTime by remember { mutableStateOf("Afternoon") }
    var restDaysList = remember { mutableStateListOf<String>() }

    // Step 4: Goals
    var targetGpa by remember { mutableFloatStateOf(4.0f) }

    val totalSteps = 4

    Card(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "STUDY OS",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = currentFont,
                    color = MaterialTheme.colorScheme.primary
                ),
                textAlign = TextAlign.Center
            )
            Text(
                text = viewModel.translate("subtitle"),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Step Indicator progress bar
            LinearProgressIndicator(
                progress = { step.toFloat() / totalSteps },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
            )

            Text(
                text = "Hatua ya / Step $step of $totalSteps",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 8.dp)
            )

            Divider(modifier = Modifier.padding(vertical = 12.dp))

            when (step) {
                1 -> {
                    // Personal Profile
                    Text(
                        text = viewModel.translate("profile_title"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Jina Kamili / Full Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = university,
                        onValueChange = { university = it },
                        label = { Text("Chuo kikuu / University") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = courseProgram,
                        onValueChange = { courseProgram = it },
                        label = { Text("Programu ya Masomo / Undergrad Course") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = yearSemester,
                            onValueChange = { yearSemester = it },
                            label = { Text("Siku/Muhula / Sem.") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        OutlinedTextField(
                            value = studentId,
                            onValueChange = { studentId = it },
                            label = { Text("ID namba (Optional)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
                2 -> {
                    // Academic Setup
                    Text(
                        text = viewModel.translate("setup_title"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Customize your syllabus by adding core subjects manually below:",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = subjectNameInput,
                            onValueChange = { subjectNameInput = it },
                            label = { Text("Subject (eg. Computer Security)") },
                            modifier = Modifier.weight(1.5f),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedTextField(
                            value = subjectExamDaysInput,
                            onValueChange = { subjectExamDaysInput = it },
                            label = { Text("Exam in (Days)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Color picker selection row
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(cardColors) { index, colorStr ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(Color(android.graphics.Color.parseColor(colorStr)))
                                    .border(
                                        width = if (selectedColorIndex == index) 3.dp else 0.dp,
                                        color = if (selectedColorIndex == index) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clickable { selectedColorIndex = index }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (subjectNameInput.isNotBlank()) {
                                val exDays = subjectExamDaysInput.toIntOrNull() ?: 30
                                val examLong = System.currentTimeMillis() + (exDays * 24L * 3600 * 1000)
                                tempSubjectsList.add(
                                    Subject(
                                        name = subjectNameInput,
                                        colorHex = cardColors[selectedColorIndex],
                                        targetGrade = "A",
                                        priority = 3,
                                        examDate = examLong,
                                        semesterStart = System.currentTimeMillis()
                                    )
                                )
                                subjectNameInput = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Subject / Weka Somo")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Display added subjects
                    Text("Added Courses / Masomo yako:", style = MaterialTheme.typography.labelLarge)
                    tempSubjectsList.forEach { s ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(android.graphics.Color.parseColor(s.colorHex)).copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(s.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                IconButton(onClick = { tempSubjectsList.remove(s) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                }
                3 -> {
                    // Preferences
                    Text(
                        text = viewModel.translate("prefs_title"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Hours can you study per day: ${studyHours.toInt()}h")
                    Slider(
                        value = studyHours,
                        onValueChange = { studyHours = it },
                        valueRange = 1f..12f,
                        steps = 11
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Preferred Study Time of Day:")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("Morning", "Afternoon", "Evening", "Night").forEach { label ->
                            FilterChip(
                                selected = preferredTime == label,
                                onClick = { preferredTime = label },
                                label = { Text(label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Select rest days (non-study days):")
                    val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        mainAxisSpacing = 8.dp,
                        crossAxisSpacing = 4.dp
                    ) {
                        dayNames.forEach { dayName ->
                            val isChecked = restDaysList.contains(dayName)
                            FilterChip(
                                selected = isChecked,
                                onClick = {
                                    if (isChecked) restDaysList.remove(dayName) else restDaysList.add(dayName)
                                },
                                label = { Text(dayName) }
                            )
                        }
                    }
                }
                4 -> {
                    // Goals
                    Text(
                        text = viewModel.translate("goals_title"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Target GPA standard setting: ${String.format("%.2f", targetGpa)} / 5.0",
                        style = MaterialTheme.typography.bodyLarge,
                        fontFamily = currentFont
                    )
                    Slider(
                        value = targetGpa,
                        onValueChange = { targetGpa = it },
                        valueRange = 1.0f..5.0f,
                        steps = 40
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                "Local Operational Scheduling Engine",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Your custom layout Study OS will generate an adaptive weekly study timetable. It scales assignments based on priorities, exam closeness, and study style selections.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 1) {
                    OutlinedButton(onClick = { step-- }) {
                        Text("Mshale/Back")
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Button(
                    onClick = {
                        if (step < totalSteps) {
                            step++
                        } else {
                            // Save profile & Seed initial resources
                            viewModel.saveOnboardingProfile(
                                name = fullName.ifBlank { "Student Alpha" },
                                college = university.ifBlank { "Core University" },
                                course = courseProgram.ifBlank { "Computer Science" },
                                yearSem = yearSemester.ifBlank { "Year 3 / Sem 1" },
                                stdId = studentId,
                                dailyHours = studyHours,
                                prefTime = preferredTime,
                                style = "Practice",
                                restDaysList = restDaysList.toList(),
                                gpa = targetGpa.toDouble()
                            )

                            // Save core subjects to Room DB
                            if (tempSubjectsList.isEmpty()) {
                                // Seed default subjects if user didn't write any
                                viewModel.addSubject("Computer Networks", "#1976D2", "A", 4, System.currentTimeMillis() + (10 * 24L * 3600 * 1000), System.currentTimeMillis(), System.currentTimeMillis() + (90 * 24L * 3600 * 1000))
                                viewModel.addSubject("Software Architecture", "#4CAF50", "A", 3, System.currentTimeMillis() + (22 * 24L * 3600 * 1000), System.currentTimeMillis(), System.currentTimeMillis() + (90 * 24L * 3600 * 1000))
                            } else {
                                tempSubjectsList.forEach { s ->
                                    viewModel.addSubject(s.name, s.colorHex, s.targetGrade, s.priority, s.examDate, s.semesterStart, s.semesterEnd)
                                }
                            }
                            // Seed default lesson context to make search & mock questions work instantly!
                            viewModel.uploadDocumentText(
                                title = "Syllabus Overview Networks",
                                rawContent = "Introduction to Computer Networks. Bandwidth is defined as the capacity of a transmission link. Latency is defined as the delay of a packet transfer. Protocol is defined as a set of rules for data transfer.",
                                subjectId = 1
                            )
                        }
                    },
                    enabled = when (step) {
                        1 -> fullName.isNotBlank()
                        2 -> tempSubjectsList.isNotEmpty() || subjectNameInput.isNotBlank() || true
                        else -> true
                    }
                ) {
                    Text(if (step == totalSteps) "Anza / Deploy OS" else "Mbele / Next")
                }
            }
        }
    }
}

// ==========================================
// BOTTOM NAVIGATION BAR VIEW
// ==========================================
@Composable
fun BottomNavBarView(currentTab: String, onTabSelected: (String) -> Unit, viewModel: StudyViewModel) {
    NavigationBar {
        val navItems = listOf(
            Triple("home", Icons.Outlined.Home, Icons.Filled.Home),
            Triple("planner", Icons.Outlined.CalendarToday, Icons.Filled.CalendarToday),
            Triple("library", Icons.Outlined.Book, Icons.Filled.Book),
            Triple("flashcards", Icons.Outlined.ContentCopy, Icons.Filled.ContentCopy),
            Triple("progress", Icons.Outlined.Timeline, Icons.Filled.Timeline)
        )

        navItems.forEach { (tab, iconOut, iconFil) ->
            val isSelected = currentTab == tab
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) iconFil else iconOut,
                        contentDescription = tab
                    )
                },
                label = {
                    Text(
                        text = viewModel.translate("nav_$tab"),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            )
        }
    }
}

// ==========================================
// 2. DASHBOARD VIEW (HOME)
// ==========================================
@Composable
fun HomeView(
    viewModel: StudyViewModel,
    profile: UserProfile,
    subjects: List<Subject>,
    docs: List<Document>,
    streak: StudyStreak,
    currentFont: FontFamily,
    onSubjectClick: (Subject) -> Unit
) {
    val leftTimer by viewModel.pomodoroTimerLeft.collectAsStateWithLifecycle()
    val isRunning by viewModel.isPomodoroRunning.collectAsStateWithLifecycle()
    val selectedSubId by viewModel.selectedPomodoroSubjectId.collectAsStateWithLifecycle()
    val minsToday by viewModel.studyMinutesToday.collectAsStateWithLifecycle()

    var showAmbientSoundDialog by remember { mutableStateOf(false) }
    var ambientSoundName by remember { mutableStateOf("No ambient sound") }
    var waveformActive by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Header & Profile Summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "STUDY OS",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Black,
                        fontFamily = currentFont,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
                Text(
                    text = "Habari, ${profile.fullName}! (${profile.university})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
            }

            // Quick Toggle Panel for English / Kiswahili
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("en" to "EN", "sw" to "SW").forEach { (code, label) ->
                    val isSelected = profile.currentLanguage == code
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { viewModel.setLanguage(code) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Streak Flame and Metrics Grid
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "🔥",
                        fontSize = 42.sp,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Column {
                        Text(
                            text = "${streak.currentStreak} " + viewModel.translate("streak_badge"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Rekodi kuu / Max streak: ${streak.maxStreak} siku",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🧊", fontSize = 24.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "S. Freeze",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "${streak.streakFreezesLeft} Imesalia / Left",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // Exam Deadlines Countdown Section
        Column {
            Text(
                text = "🔔 " + viewModel.translate("exam_at_glance"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (subjects.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Hakuna masomo yoyote yaliyosajiliwa. Ongeza masomo kwenye Ratiba / Onboarding.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(subjects) { sub ->
                        val daysRemaining = if (sub.examDate > System.currentTimeMillis()) {
                            ((sub.examDate - System.currentTimeMillis()) / (1000 * 3600 * 24L)).toInt()
                        } else 0

                        // Adaptive Visual color changes: green -> yellow -> red
                        val warningColor = when {
                            daysRemaining <= 7 -> Color(0xFFE53935)  // Red
                            daysRemaining <= 14 -> Color(0xFFFFB300) // Yellow
                            else -> Color(0xFF43A047)                // Green
                        }

                        Card(
                            modifier = Modifier
                                .width(150.dp)
                                .height(110.dp)
                                .clickable { onSubjectClick(sub) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.5.dp, warningColor)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = sub.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Column {
                                    Text(
                                        text = "$daysRemaining siku / days",
                                        fontWeight = FontWeight.SemiBold,
                                        color = warningColor,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "Grade: ${sub.targetGrade}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Centralized Subject Dashboards Quick Access Section
        Column {
            var showAddSubjectDialog by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📚 Mitaala ya Masomo & Dashibodi (Subject Hub)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showAddSubjectDialog = true },
                    modifier = Modifier
                        .size(36.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(18.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Ongeza Somo",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (showAddSubjectDialog) {
                var newSubName by remember { mutableStateOf("") }
                var newSubGrade by remember { mutableStateOf("A") }
                var newSubExamDays by remember { mutableStateOf("30") }
                var newSubPriority by remember { mutableIntStateOf(3) }
                val cardColorsList = listOf("#1976D2", "#4CAF50", "#E91E63", "#9C27B0", "#FF9800", "#3F51B5", "#F44336")
                var selectedColorIdx by remember { mutableIntStateOf(0) }

                AlertDialog(
                    onDismissRequest = { showAddSubjectDialog = false },
                    title = { Text("Sajili Somo Jipya / Add Class") },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            OutlinedTextField(
                                value = newSubName,
                                onValueChange = { newSubName = it },
                                label = { Text("Jina la somo (eg: Advanced Calculus)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            
                            OutlinedTextField(
                                value = newSubExamDays,
                                onValueChange = { newSubExamDays = it },
                                label = { Text("Siku hadi Mtihani / Exam in (Days)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            Column {
                                Text("Daraja Unalolenga / Target Grade: $newSubGrade", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("A", "B", "C", "D").forEach { g ->
                                        FilterChip(
                                            selected = newSubGrade == g,
                                            onClick = { newSubGrade = g },
                                            label = { Text(g) }
                                        )
                                    }
                                }
                            }

                            Column {
                                Text("Kipaumbele / Priority: ${"★".repeat(newSubPriority)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (1..5).forEach { p ->
                                        FilterChip(
                                            selected = newSubPriority == p,
                                            onClick = { newSubPriority = p },
                                            label = { Text("$p ★") }
                                        )
                                    }
                                }
                            }

                            Column {
                                Text("Chagua Rangi / Color Theme", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    cardColorsList.forEachIndexed { idx, colorStr ->
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color(android.graphics.Color.parseColor(colorStr)))
                                                .border(
                                                    width = if (selectedColorIdx == idx) 2.dp else 0.dp,
                                                    color = if (selectedColorIdx == idx) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .clickable { selectedColorIdx = idx }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (newSubName.isNotBlank()) {
                                    val days = newSubExamDays.toIntOrNull() ?: 30
                                    val examDateLong = System.currentTimeMillis() + (days * 24L * 3600 * 1000)
                                    viewModel.addSubject(
                                        name = newSubName,
                                        colorHex = cardColorsList[selectedColorIdx],
                                        targetGrade = newSubGrade,
                                        priority = newSubPriority,
                                        examDate = examDateLong,
                                        semStart = System.currentTimeMillis(),
                                        semEnd = System.currentTimeMillis() + (90 * 24L * 3600 * 1000)
                                    )
                                    showAddSubjectDialog = false
                                }
                            }
                        ) {
                            Text("Sajili / Register")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddSubjectDialog = false }) {
                            Text("Ghairi")
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Gusa somo lolote kuona muhtasari mzima wa masomo, kadi, na kikumbusho cha kalenda.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (subjects.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Hujasajili somo lolote bado. Ongeza masomo kwenye Ratiba ili kuanza!",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    subjects.forEach { sub ->
                        val subColor = try { Color(android.graphics.Color.parseColor(sub.colorHex)) } catch(e: Exception) { MaterialTheme.colorScheme.primary }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSubjectClick(sub) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, subColor.copy(alpha = 0.3f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(subColor)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = sub.name,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = currentFont
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "Grade: ${sub.targetGrade}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                            )
                                            Text(
                                                text = "•",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                            )
                                            Text(
                                                text = "Priority: ${"★".repeat(sub.priority.coerceIn(1, 5))}",
                                                fontSize = 11.sp,
                                                color = subColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "FUNGUA",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = subColor
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowForward,
                                        contentDescription = "Open Dashboard",
                                        tint = subColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pomodoro Focus Timer Section
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Timer,
                            contentDescription = "Pomodoro",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pomodoro Focus Timer",
                            fontWeight = FontWeight.Bold,
                            fontFamily = currentFont
                        )
                    }

                    // Simulated Ambient Sound Toggle button
                    IconButton(onClick = { showAmbientSoundDialog = true }) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "Ambient Sounds", tint = MaterialTheme.colorScheme.secondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Subject Selector Dropdown
                var expandedSubDropdown by remember { mutableStateOf(false) }
                val currentSelectedSubject = subjects.find { it.id == selectedSubId }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { expandedSubDropdown = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(currentSelectedSubject?.name ?: "Soma Somo / Select Subject")
                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Select")
                    }

                    DropdownMenu(
                        expanded = expandedSubDropdown,
                        onDismissRequest = { expandedSubDropdown = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        subjects.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.name) },
                                onClick = {
                                    viewModel.selectPomodoroSubject(s.id)
                                    expandedSubDropdown = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Hakuna / Clear Selection") },
                            onClick = {
                                viewModel.selectPomodoroSubject(null)
                                expandedSubDropdown = false
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Countdown Timer Displays
                val minsVal = leftTimer / 60
                val secsVal = leftTimer % 60
                val formattedTime = String.format("%02d:%02d", minsVal, secsVal)

                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    ),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Leo umesoma / Minutes today: $minsToday mins",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                // Simulated ambient wave design if sound is on
                if (waveformActive) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "🔊 Playing Ambient sound: $ambientSoundName",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    // Draw a mini audio-wave canvas simulation
                    Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                        val strokeColor = Color(0xFFFFB74D)
                        val widthVal = size.width
                        val centerVal = size.height / 2
                        val pointsCount = 40
                        for (i in 0..pointsCount) {
                            val x = i * (widthVal / pointsCount)
                            val y = centerVal + sin(i.toDouble() + System.currentTimeMillis() / 200.0) * centerVal * 0.7
                            drawLine(
                                color = strokeColor,
                                start = androidx.compose.ui.geometry.Offset(x, centerVal),
                                end = androidx.compose.ui.geometry.Offset(x, y.toFloat()),
                                strokeWidth = 3f
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { viewModel.startPomodoroTimer(25) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("25 mins Study")
                    }

                    Button(
                        onClick = { viewModel.startPomodoroTimer(5) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("5 mins Repose")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(onClick = { viewModel.togglePauseTimer() }) {
                        Icon(
                            imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Trigger",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(onClick = { viewModel.resetPomodoroTimer() }) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Reset",
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }

        // Accessibility and Visual Settings Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "⚙️ " + viewModel.translate("language"),
                    fontWeight = FontWeight.Bold,
                    fontFamily = currentFont
                )
                Divider(modifier = Modifier.padding(vertical = 10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Dyslexia Friendly Font", fontWeight = FontWeight.Bold)
                        Text(text = "Enhances font tracking and letter isolation for easier reading.", fontSize = 11.sp)
                    }
                    Switch(
                        checked = profile.dyslexiaModeOn,
                        onCheckedChange = { viewModel.toggleDyslexiaMode(it) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Dark Mode Canvas", fontWeight = FontWeight.Bold)
                        Text(text = "Switches to an eye-comfortable slate interface.", fontSize = 11.sp)
                    }
                    Switch(
                        checked = profile.darkModeOn,
                        onCheckedChange = { viewModel.toggleDarkMode(it) }
                    )
                }
            }
        }
    }

    // Modal dialogue for Ambient Sound selection
    if (showAmbientSoundDialog) {
        Dialog(onDismissRequest = { showAmbientSoundDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Ambient Sound Library",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    val soundsList = listOf(
                        "Rain Sound effect (🌧️)",
                        "White Noise loop (🎧)",
                        "Cafe ambience (☕)",
                        "Lofi classroom chimes (🔔)"
                    )

                    soundsList.forEach { sound ->
                        OutlinedButton(
                            onClick = {
                                ambientSoundName = sound
                                showAmbientSoundDialog = false
                                waveformActive = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(sound)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(onClick = {
                        waveformActive = false
                        showAmbientSoundDialog = false
                    }) {
                        Text("Disable ambient sound")
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. PERSONAL STUDY PLANNER (TIMETABLE)
// ==========================================
@Composable
fun PlannerView(
    viewModel: StudyViewModel,
    subjects: List<Subject>,
    blocks: List<StudyBlock>,
    currentFont: FontFamily
) {
    var showAddBlockDialog by remember { mutableStateOf(false) }
    var selectedDayNum by remember { mutableIntStateOf(1) }
    var selectedTimeStr by remember { mutableStateOf("09:00") }
    var selectedSubjectIndex by remember { mutableIntStateOf(0) }

    val clipboardManager = LocalClipboardManager.current
    val systemTime = System.currentTimeMillis()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "🗓️ " + viewModel.translate("nav_planner"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    fontFamily = currentFont
                )
                Text(
                    text = "Weekly Timetable Scheduler",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            IconButton(onClick = {
                // Generate shareable calendar list
                val textToCopy = blocks.joinToString("\n") { b ->
                    val dayName = when(b.dayOfWeek) {
                        1 -> "Monday"
                        2 -> "Tuesday"
                        3 -> "Wednesday"
                        4 -> "Thursday"
                        5 -> "Friday"
                        6 -> "Saturday"
                        else -> "Sunday"
                    }
                    "- [$dayName ${b.startTime}] ${b.subjectName} (${b.type})"
                }
                clipboardManager.setText(AnnotatedString(textToCopy))
            }) {
                Icon(Icons.Filled.Share, contentDescription = "Export")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Study Blocks Grid header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { viewModel.generateWeeklyTimetable() },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Regenerate")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Auto Scheduler")
            }

            Button(
                onClick = { showAddBlockDialog = true },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Study Slot")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Timetable display
        val daysOfWeekList = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        var viewingDayIndex by remember { mutableIntStateOf(0) }

        // Day slider selection
        ScrollableTabRow(
            selectedTabIndex = viewingDayIndex,
            edgePadding = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            daysOfWeekList.forEachIndexed { index, day ->
                Tab(
                    selected = viewingDayIndex == index,
                    onClick = { viewingDayIndex = index },
                    text = { Text(day, fontSize = 13.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val dailyBlocks = blocks.filter { it.dayOfWeek == (viewingDayIndex + 1) }

        if (dailyBlocks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Imekamilika! Non-study day or no slots. Tap Regenerate or manually add a block.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(dailyBlocks) { block ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = block.isCompleted,
                                    onCheckedChange = { viewModel.toggleStudyBlockComplete(block.id, it) }
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = block.subjectName,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Row {
                                        Text(
                                            text = "${block.startTime} — Duration: ${block.durationMins}m",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        SuggestionChip(
                                            onClick = {},
                                            label = { Text(block.type) }
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = { viewModel.deleteStudyBlock(block.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddBlockDialog) {
        Dialog(onDismissRequest = { showAddBlockDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Add manual Study Block",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Subjects drop-down
                    if (subjects.isEmpty()) {
                        Text("Please add key subjects in Onboarding first.")
                    } else {
                        var expandedChooseSubject by remember { mutableStateOf(false) }
                        val currName = subjects[selectedSubjectIndex.coerceIn(0, subjects.lastIndex)].name
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { expandedChooseSubject = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(currName)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Pick")
                            }
                            DropdownMenu(
                                expanded = expandedChooseSubject,
                                onDismissRequest = { expandedChooseSubject = false },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                subjects.forEachIndexed { index, s ->
                                    DropdownMenuItem(
                                        text = { Text(s.name) },
                                        onClick = {
                                            selectedSubjectIndex = index
                                            expandedChooseSubject = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Day selection row dropdown
                    var selectDayDropdown by remember { mutableStateOf(false) }
                    val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { selectDayDropdown = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(dayNames[selectedDayNum - 1])
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Pick")
                        }
                        DropdownMenu(
                            expanded = selectDayDropdown,
                            onDismissRequest = { selectDayDropdown = false }
                        ) {
                            dayNames.forEachIndexed { dIndex, dName ->
                                DropdownMenuItem(
                                    text = { Text(dName) },
                                    onClick = {
                                        selectedDayNum = dIndex + 1
                                        selectDayDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = selectedTimeStr,
                        onValueChange = { selectedTimeStr = it },
                        label = { Text("Start Time (e.g. 10:30)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            if (subjects.isNotEmpty()) {
                                val s = subjects[selectedSubjectIndex]
                                viewModel.addStudyBlock(
                                    StudyBlock(
                                        subjectId = s.id,
                                        subjectName = s.name,
                                        dayOfWeek = selectedDayNum,
                                        startTime = selectedTimeStr,
                                        durationMins = 60,
                                        isCompleted = false,
                                        type = "Manual Review"
                                    )
                                )
                            }
                            showAddBlockDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Insert Study Session")
                    }
                }
            }
        }
    }
}

// ==========================================
// 4. DOCUMENT LEARNING ENGINE & LIBRARY
// ==========================================
@Composable
fun LibraryView(
    viewModel: StudyViewModel,
    subjects: List<Subject>,
    docs: List<Document>,
    notes: List<Note>,
    currentFont: FontFamily
) {
    var libraryTabState by remember { mutableStateOf("materials") } // materials, add_note, search

    // Document addition forms
    var docTitle by remember { mutableStateOf("") }
    var docContent by remember { mutableStateOf("") }
    var selectedSubjectIndex by remember { mutableIntStateOf(0) }

    // Active selection detailed dialogue
    var activeViewingDoc by remember { mutableStateOf<Document?>(null) }
    var interactiveSearchQuery by remember { mutableStateOf("") }
    var searchResultParagraph by remember { mutableStateOf<SearchResult?>(null) }
    var searchHasRun by remember { mutableStateOf(false) }

    // Interactive Grounded MCQ state
    var selectedQuizDocId by remember { mutableStateOf<Int?>(null) }
    var quizQuestionsList = remember { mutableStateListOf<ParsedMCQ>() }
    var currentQuizIndex by remember { mutableIntStateOf(0) }
    var selectedQuizOption by remember { mutableStateOf("") }
    var answeredCheckMap = remember { mutableStateMapOf<Int, Boolean>() } // Maps Index -> Answer state correct or incorrect
    var quizShowModal by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        TabRow(selectedTabIndex = if (libraryTabState == "materials") 0 else if (libraryTabState == "add_note") 1 else 2) {
            Tab(selected = libraryTabState == "materials", onClick = { libraryTabState = "materials" }, text = { Text("Local Documents") })
            Tab(selected = libraryTabState == "add_note", onClick = { libraryTabState = "add_note" }, text = { Text("Internal Notes") })
            Tab(selected = libraryTabState == "search", onClick = { libraryTabState = "search" }, text = { Text("Ask Engine") })
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (libraryTabState) {
            "materials" -> {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Upload and Process Learning Materials (Offline-First)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = docTitle,
                            onValueChange = { docTitle = it },
                            label = { Text("Document Title") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        if (subjects.isNotEmpty()) {
                            var dropdownOpen by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { dropdownOpen = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(subjects[selectedSubjectIndex.coerceIn(0, subjects.lastIndex)].name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                                    subjects.forEachIndexed { ind, s ->
                                        DropdownMenuItem(text = { Text(s.name) }, onClick = {
                                            selectedSubjectIndex = ind
                                            dropdownOpen = false
                                        })
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = docContent,
                        onValueChange = { docContent = it },
                        label = { Text("Paste document text (Parsed locally via TF-IDF)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            if (docTitle.isNotBlank() && docContent.isNotBlank() && subjects.isNotEmpty()) {
                                val s = subjects[selectedSubjectIndex]
                                viewModel.uploadDocumentText(docTitle, docContent, s.id)
                                docTitle = ""
                                docContent = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Parse & Generate Lessons")
                    }

                    Divider(modifier = Modifier.padding(vertical = 12.dp))

                    Text("Files parsed locally:", fontWeight = FontWeight.Bold)
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(docs) { doc ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeViewingDoc = doc }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.title, fontWeight = FontWeight.Bold)
                                        Text("Keywords: ${doc.parsedKeywords}", fontSize = 11.sp)
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            val generatedMCQs = DocumentEngine.generateMCQs(doc.rawText, doc.parsedKeywords.split(","))
                                            quizQuestionsList.clear()
                                            quizQuestionsList.addAll(generatedMCQs)
                                            currentQuizIndex = 0
                                            selectedQuizOption = ""
                                            answeredCheckMap.clear()
                                            selectedQuizDocId = doc.id
                                            quizShowModal = true
                                        }) {
                                            Icon(Icons.Filled.School, contentDescription = "Interactive Grounded Test")
                                        }

                                        IconButton(onClick = { viewModel.deleteDocument(doc.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "add_note" -> {
                // Notes display & editor combined
                var noteTitle by remember { mutableStateOf("") }
                var noteBody by remember { mutableStateOf("") }
                var noteTags by remember { mutableStateOf("") }
                var editSubjectIndex by remember { mutableIntStateOf(0) }

                Column(modifier = Modifier.weight(1f)) {
                    Text("Subject Linked Notes:", fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = noteTitle,
                            onValueChange = { noteTitle = it },
                            label = { Text("Note Title") },
                            modifier = Modifier.weight(1.5f),
                            singleLine = true
                        )
                        if (subjects.isNotEmpty()) {
                            var dropdownOpen by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { dropdownOpen = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(subjects[editSubjectIndex.coerceIn(0, subjects.lastIndex)].name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                                    subjects.forEachIndexed { idx, s ->
                                        DropdownMenuItem(text = { Text(s.name) }, onClick = {
                                            editSubjectIndex = idx
                                            dropdownOpen = false
                                        })
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it },
                        label = { Text("Note Content...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = noteTags,
                        onValueChange = { noteTags = it },
                        label = { Text("Tags (eg. #important, #exam)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (noteTitle.isNotBlank() && noteBody.isNotBlank() && subjects.isNotEmpty()) {
                                val s = subjects[editSubjectIndex]
                                viewModel.saveNote(s.id, noteTitle, noteBody, noteTags)
                                noteTitle = ""
                                noteBody = ""
                                noteTags = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add Manual Note")
                    }

                    Divider(modifier = Modifier.padding(vertical = 12.dp))

                    // Saved notes list
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(notes) { note ->
                            val textS = subjects.find { it.id == note.subjectId }?.name ?: "General"
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(note.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                        IconButton(onClick = { viewModel.removeNote(note.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                                        }
                                    }
                                    Text(
                                        text = note.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Linked Course: $textS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(note.tags, color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "search" -> {
                // Offline keywords matcher Ask engine
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Search Engine Engine (Zero-Fabrication Grounded)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = interactiveSearchQuery,
                        onValueChange = { interactiveSearchQuery = it },
                        label = { Text("Enter keyword to match (e.g., Latency, Protocol)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            searchHasRun = true
                            searchResultParagraph = null
                            // Search locally across all documents
                            for (doc in docs) {
                                val res = DocumentEngine.searchContext(doc.rawText, interactiveSearchQuery)
                                if (res != null) {
                                    searchResultParagraph = res
                                    break
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Search Locally")
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (searchHasRun) {
                        if (searchResultParagraph != null) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        "MATCHED PARAGRAPH Sourced Grounded Context:",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(searchResultParagraph!!.paragraphText)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        "Paragraph Rank index: ${searchResultParagraph!!.paragraphIndex} | Match strength: ${searchResultParagraph!!.score}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                            ) {
                                Text(
                                    text = viewModel.translate("no_materials"), // Non-negotiable mandatory text!
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onErrorContainer)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Grounded Document Inspection Detailed Modal
    if (activeViewingDoc != null) {
        val d = activeViewingDoc!!
        Dialog(onDismissRequest = { activeViewingDoc = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
                    .padding(8.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(d.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Compiled local keywords: ${d.parsedKeywords}", style = MaterialTheme.typography.labelSmall)

                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Extractive Local Summary:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                    val sSummary = DocumentEngine.generateSummary(d.rawText)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(sSummary, modifier = Modifier.padding(10.dp), fontSize = 13.sp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Rule-Based Extracted Keypoints:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    val keyPoints = DocumentEngine.extractKeyPoints(d.rawText)
                    keyPoints.forEach { kp ->
                        Row(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text("👉 ", color = MaterialTheme.colorScheme.primary)
                            Text(kp, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Total Original Content:", fontWeight = FontWeight.Bold)
                    Text(d.rawText, fontSize = 12.sp)

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { activeViewingDoc = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Close Document Details")
                    }
                }
            }
        }
    }

    // Grounded Interactive MCQ Test play module
    if (quizShowModal && quizQuestionsList.isNotEmpty()) {
        val qCur = quizQuestionsList[currentQuizIndex]
        Dialog(onDismissRequest = { quizShowModal = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "Interactive Mock Exam (${currentQuizIndex + 1}/${quizQuestionsList.size})",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(qCur.question, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    qCur.options.forEach { opt ->
                        val isSelected = selectedQuizOption == opt
                        OutlinedButton(
                            onClick = { selectedQuizOption = opt },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent
                            )
                        ) {
                            Text(opt)
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    val alreadyAnswered = answeredCheckMap.containsKey(currentQuizIndex)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (selectedQuizOption == qCur.correctAnswer) {
                                    answeredCheckMap[currentQuizIndex] = true
                                } else {
                                    answeredCheckMap[currentQuizIndex] = false
                                }
                            },
                            enabled = selectedQuizOption.isNotEmpty() && !alreadyAnswered,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Submit Check")
                        }

                        Button(
                            onClick = {
                                if (currentQuizIndex < quizQuestionsList.size - 1) {
                                    currentQuizIndex++
                                    selectedQuizOption = ""
                                } else {
                                    // Finished mock exam - log score to DB!
                                    val finalScore = answeredCheckMap.values.count { it }
                                    viewModel.runMockQuizForSubject(
                                        subjectId = selectedQuizDocId ?: 1,
                                        scoreNum = finalScore,
                                        totalNum = quizQuestionsList.size,
                                        weakTopicsList = listOf(qCur.correctAnswer)
                                    )
                                    quizShowModal = false
                                    selectedQuizDocId = null
                                }
                            },
                            enabled = alreadyAnswered,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (currentQuizIndex == quizQuestionsList.size - 1) "Finish Exam" else "Next Query")
                        }
                    }

                    if (alreadyAnswered) {
                        val isCorr = answeredCheckMap[currentQuizIndex] == true
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCorr) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (isCorr) "✅ Correct!" else "❌ Incorrect. Correct Option: ${qCur.correctAnswer}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCorr) Color(0xFF2E7D32) else Color(0xFFC62828)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Explanation grounded source: Document Keywords definitions match.",
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 5. SPACED REPETITION FLASHCARD SYSTEM (SRS)
// ==========================================
@Composable
fun FlashcardsView(
    viewModel: StudyViewModel,
    subjects: List<Subject>,
    flashcards: List<Flashcard>,
    currentFont: FontFamily
) {
    if (flashcards.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Hakuna Kadi zozote za masomo / No flashcards found. File items in documents generate flashcards automatically!",
                textAlign = TextAlign.Center
            )
        }
        return
    }

    var activeCardIndex by remember { mutableIntStateOf(0) }
    var currentCardFlipped by remember { mutableStateOf(false) }

    val cRefIndex = activeCardIndex.coerceIn(0, flashcards.lastIndex)
    val currentCard = flashcards[cRefIndex]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "📁 Spaced Repetition (SM-2)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = currentFont
            )
            Text(
                text = "Cards stack: ${activeCardIndex + 1} of ${flashcards.size}",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Large Flipped Flashcard Card item
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clickable { currentCardFlipped = !currentCardFlipped },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!currentCardFlipped) {
                    // Question Front Side
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "QUERY / Q:",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            currentCard.question,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                            fontFamily = currentFont
                        )
                    }
                } else {
                    // Answer Back Side
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "RESPONSE / A:",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            currentCard.answer,
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 18.sp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        // SM-2 Spaced Repetition Grading controls (reveal only when flipped!)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (currentCardFlipped) {
                Text("How comfortable was this concept?", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val grades = listOf(
                        "Again" to Color(0xFFC62828),
                        "Hard" to Color(0xFFEF6C00),
                        "Medium" to Color(0xFFFBC02D),
                        "Easy" to Color(0xFF2E7D32)
                    )

                    grades.forEach { (label, tintColor) ->
                        Button(
                            onClick = {
                                viewModel.submitFlashcardReview(currentCard.id, label)
                                currentCardFlipped = false
                                if (activeCardIndex < flashcards.size - 1) {
                                    activeCardIndex++
                                } else {
                                    activeCardIndex = 0 // loop
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tintColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            } else {
                Button(
                    onClick = { currentCardFlipped = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Flip Card / Geuza Kadi")
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Next/Prev item skips control
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = {
                if (activeCardIndex > 0) activeCardIndex-- else activeCardIndex = flashcards.size - 1
                currentCardFlipped = false
            }) {
                Text("Prev Card")
            }

            TextButton(onClick = {
                if (activeCardIndex < flashcards.size - 1) activeCardIndex++ else activeCardIndex = 0
                currentCardFlipped = false
            }) {
                Text("Skip Card")
            }
        }
    }
}

// ==========================================
// 6. PROGRESS TRACKER & CAREER MODULE
// ==========================================
@Composable
fun ProgressView(
    viewModel: StudyViewModel,
    profile: UserProfile,
    subjects: List<Subject>,
    studyLogs: List<StudyLog>,
    scores: List<QuizScore>,
    streak: StudyStreak,
    milestones: List<RoadmapMilestone>,
    currentFont: FontFamily
) {
    var displaySubTab by remember { mutableStateOf("metrics") } // metrics, career

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        TabRow(selectedTabIndex = if (displaySubTab == "metrics") 0 else 1) {
            Tab(selected = displaySubTab == "metrics", onClick = { displaySubTab = "metrics" }, text = { Text("Progress & Streaks") })
            Tab(selected = displaySubTab == "career", onClick = { displaySubTab = "career" }, text = { Text("Career Roadmaps") })
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (displaySubTab) {
            "metrics" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Cumulative study logs dashboard metrics
                    val totalMins = studyLogs.sumOf { it.minutes }
                    val coursesStudied = studyLogs.map { it.subjectId }.distinct().size

                    Text("Weekly Dashboard Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Card(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Minutes Studied", fontSize = 11.sp)
                                Text("$totalMins mins", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        Card(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Active Courses", fontSize = 11.sp)
                                Text("$coursesStudied", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }

                    // Weak areas analysis
                    Column {
                        Text(
                            text = "⚠ Focus Recommendation (Weak Areas Detection)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        // Find topics with low scores in quiz scores (score < 60%)
                        val weakSubjects = mutableListOf<Subject>()
                        for (sub in subjects) {
                            val subScores = scores.filter { it.subjectId == sub.id }
                            if (subScores.isNotEmpty()) {
                                val averageScorePercent = subScores.map { (it.score.toDouble() / it.total) * 100 }.average()
                                if (averageScorePercent < 60.0) {
                                    weakSubjects.add(sub)
                                }
                            }
                        }

                        if (weakSubjects.isEmpty()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                            ) {
                                Text(
                                    "Excellent! No focus weakness flags found. All subject averages exceed 60%. Study timetables remain balanced.",
                                    modifier = Modifier.padding(14.dp),
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            weakSubjects.forEach { sub ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .padding(12.dp)
                                            .fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(sub.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                            Text("Avg quiz performance remains weak.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f))
                                        }

                                        SuggestionChip(
                                            onClick = {},
                                            label = { Text("Focus Recommended") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Progress Log list
                    Text("Subject Study History logs", fontWeight = FontWeight.Bold)
                    studyLogs.take(15).forEach { log ->
                        val itemSub = subjects.find { it.id == log.subjectId }?.name ?: "Somo"
                        val formattedDate = SimpleDateFormat("MMM dd, yyyy", Locale.ROOT).format(Date(log.date))

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(itemSub, fontWeight = FontWeight.Bold)
                                    Text(formattedDate, fontSize = 11.sp)
                                }
                                Text("+${log.minutes} mins", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            "career" -> {
                // Prepackaged Career roadmap matching the course program selected during onboarding
                val roadmapsTemplates = mapOf(
                    "Computer Science" to listOf(
                        Pair("Foundation programming", "Master basics of variable definitions, memory references, and basic Kotlin loops."),
                        Pair("Data Structures (Stack/Hash)", "Understand mapping key structures, arrays, and memory complexities."),
                        Pair("Software design structures (MVVM/Room)", "Build databases, and repositories based on modern architecture."),
                        Pair("Deployments and build systems", "Distribute modular releases, sign bundles, and secure uploads.")
                    ),
                    "Medicine" to listOf(
                        Pair("Human anatomy fundamentals", "Map central nervous system components and major skeletal locations."),
                        Pair("Cellular biochemistry mechanics", "Deep dive into cellular replication pathways and mitochondria structures."),
                        Pair("Clinical practice & diagnostics", "Formulate standard checklists to analyze symptoms and prescribe therapy."),
                        Pair("Residency preparation checkpoints", "Complete clinical hours and secure professional registrations.")
                    ),
                    "Law" to listOf(
                        Pair("Constitutional law basics", "Analyze basic rights, government divisions, and supreme code cases."),
                        Pair("Criminal justice protocols", "Study trial steps, arrest criteria, and prosecution procedures."),
                        Pair("Corporate advisory covenants", "Master contract formulations, asset acquisition definitions, and mergers."),
                        Pair("Bar Examination preparation", "Complete mock trial preparations, mock arguments, and registrations.")
                    )
                )

                // Select matching path and render checklist
                val activeTheme = if (profile.courseProgram.lowercase().contains("med")) "Medicine"
                                  else if (profile.courseProgram.lowercase().contains("law")) "Law"
                                  else "Computer Science"

                val activeList = roadmapsTemplates[activeTheme] ?: roadmapsTemplates["Computer Science"]!!

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                "Prepackaged Career Roadmap for: $activeTheme",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Mark milestone checkpoints complete as you acquire industrial skills to track your ultimate portfolio progress.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    activeList.forEachIndexed { levelIndex, (title, details) ->
                        val uniqueId = "${activeTheme}_level_${levelIndex}"
                        val isComp = milestones.any { it.milestoneId == uniqueId && it.isCompleted }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isComp) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, if (isComp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Checkbox(
                                        checked = isComp,
                                        onCheckedChange = { viewModel.toggleRoadmapMilestone(uniqueId, it, activeTheme) }
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Level ${levelIndex + 1}: $title",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Text(
                                            text = details,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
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

// FlowRow layout helper since full Jetpack grid/flow may vary
@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    mainAxisSpacing: androidx.compose.ui.unit.Dp = 0.dp,
    crossAxisSpacing: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable () -> Unit
) {
    androidx.compose.ui.layout.Layout(
        modifier = modifier,
        content = content
    ) { measurables, constraints ->
        val placeables = measurables.map { measurable ->
            measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        }

        val rows = mutableListOf<List<androidx.compose.ui.layout.Placeable>>()
        var currentRow = mutableListOf<androidx.compose.ui.layout.Placeable>()
        var rowWidth = 0
        val maxRowWidth = constraints.maxWidth

        placeables.forEach { placeable ->
            if (rowWidth + placeable.width + mainAxisSpacing.roundToPx() > maxRowWidth && currentRow.isNotEmpty()) {
                rows.add(currentRow)
                currentRow = mutableListOf()
                rowWidth = 0
            }
            currentRow.add(placeable)
            rowWidth += placeable.width + mainAxisSpacing.roundToPx()
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
        }

        var totalHeight = 0
        rows.forEachIndexed { index, row ->
            val maxRowHeight = row.maxOf { it.height }
            totalHeight += maxRowHeight + (if (index < rows.size - 1) crossAxisSpacing.roundToPx() else 0)
        }

        layout(constraints.maxWidth, totalHeight.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var y = 0
            rows.forEach { row ->
                var x = 0
                val maxRowHeight = row.maxOf { it.height }
                row.forEach { placeable ->
                    placeable.placeRelative(x, y + (maxRowHeight - placeable.height) / 2)
                    x += placeable.width + mainAxisSpacing.roundToPx()
                }
                y += maxRowHeight + crossAxisSpacing.roundToPx()
            }
        }
    }
}

// ==========================================
// CENTRALIZED SUBJECT DASHBOARD COMPONENT
// ==========================================
@Composable
fun SubjectDashboardView(
    subject: Subject,
    viewModel: StudyViewModel,
    allNotes: List<Note>,
    allFlashcards: List<Flashcard>,
    allStudyBlocks: List<StudyBlock>,
    allQuizScores: List<QuizScore>,
    onClose: () -> Unit,
    currentFont: FontFamily
) {
    val clipboardManager = LocalClipboardManager.current
    
    val subjectNotes = remember(allNotes, subject.id) { allNotes.filter { it.subjectId == subject.id } }
    val subjectFlashcards = remember(allFlashcards, subject.id) { allFlashcards.filter { it.subjectId == subject.id } }
    val subjectBlocks = remember(allStudyBlocks, subject.id) { allStudyBlocks.filter { it.subjectId == subject.id } }
    val subjectScores = remember(allQuizScores, subject.id) { allQuizScores.filter { it.subjectId == subject.id } }
    
    var activeTab by remember { mutableStateOf("overview") } // overview, notes, flashcards
    val subColor = try { Color(android.graphics.Color.parseColor(subject.colorHex)) } catch(e: Exception) { MaterialTheme.colorScheme.primary }
    
    // Form Inputs State
    var noteTitleInput by remember { mutableStateOf("") }
    var noteBodyInput by remember { mutableStateOf("") }
    var noteTagsInput by remember { mutableStateOf("") }
    
    var fcQuestionInput by remember { mutableStateOf("") }
    var fcAnswerInput by remember { mutableStateOf("") }
    
    var flippedCardId by remember { mutableStateOf<Int?>(null) }
    var notificationBannerText by remember { mutableStateOf("") }
    
    // Auto clear notification banner after a few seconds
    LaunchedEffect(notificationBannerText) {
        if (notificationBannerText.isNotEmpty()) {
            kotlinx.coroutines.delay(3000)
            notificationBannerText = ""
        }
    }

    Dialog(onDismissRequest = onClose) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
            border = BorderStroke(2.dp, subColor.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // PREMIUM GRADIENT HEADER BUBBLE
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawRect(
                                Brush.verticalGradient(
                                    colors = listOf(subColor.copy(alpha = 0.9f), subColor.copy(alpha = 0.6f))
                                )
                            )
                        }
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "DASHBODI YA SOMO",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                letterSpacing = 1.5.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                var showDeleteConfirm by remember { mutableStateOf(false) }
                                if (showDeleteConfirm) {
                                    AlertDialog(
                                        onDismissRequest = { showDeleteConfirm = false },
                                        title = { Text("Futa Somo?") },
                                        text = { Text("Je, una uhakika unataka kufuta kabisa masomo ya \"${subject.name}\"? Madokezo, kadi na ratiba zote zitaondolewa milele.") },
                                        confirmButton = {
                                            Button(
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                onClick = {
                                                    viewModel.removeSubject(subject.id)
                                                    showDeleteConfirm = false
                                                    onClose()
                                                }
                                            ) {
                                                Text("Ndio, Futa kabisa", color = Color.White)
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { showDeleteConfirm = false }) {
                                                Text("Ghairi / Cancel")
                                            }
                                        }
                                    )
                                }
                                
                                IconButton(
                                    onClick = { showDeleteConfirm = true },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Futa Somo hili",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close Dashboard",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = subject.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            fontFamily = currentFont,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.25f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Target Grade: ${subject.targetGrade}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = "Prioridade: ${"★".repeat(subject.priority.coerceIn(1, 5))}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // DYNAMIC STATUS TOAST BANNER
                if (notificationBannerText.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(vertical = 8.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = notificationBannerText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // DUAL TAB NAVIGATION
                TabRow(
                    selectedTabIndex = when (activeTab) {
                        "overview" -> 0
                        "notes" -> 1
                        else -> 2
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = subColor
                ) {
                    Tab(
                        selected = activeTab == "overview",
                        onClick = { activeTab = "overview" },
                        text = { Text("Muhtasari", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = activeTab == "notes",
                        onClick = { activeTab = "notes" },
                        text = { Text("Madokezo (${subjectNotes.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = activeTab == "flashcards",
                        onClick = { activeTab = "flashcards" },
                        text = { Text("Flashcards (${subjectFlashcards.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }

                // TAB CONTENTS (SCROLLABLE CONTAINER)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (activeTab) {
                        "overview" -> {
                            // 1. EXAM DEADLINE COUNTDOWN VISUAL
                            val daysRemaining = if (subject.examDate > System.currentTimeMillis()) {
                                ((subject.examDate - System.currentTimeMillis()) / (1000 * 3600 * 24L)).toInt()
                            } else 0

                            val deadlineWarningColor = when {
                                daysRemaining <= 7 -> Color(0xFFE53935)
                                daysRemaining <= 14 -> Color(0xFFFFB300)
                                else -> Color(0xFF43A047)
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = deadlineWarningColor.copy(alpha = 0.12f)),
                                border = BorderStroke(1.5.dp, deadlineWarningColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("📅", fontSize = 34.sp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Kikumbusho cha Mtihani:",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val examDateStr = if (subject.examDate > 0L) {
                                            SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ROOT).format(Date(subject.examDate))
                                        } else "Hujapanga mtihani"
                                        Text(
                                            text = examDateStr,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                        Text(
                                            text = "$daysRemaining siku zimesalia / days remaining",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp,
                                            color = deadlineWarningColor
                                        )
                                    }
                                }
                            }

                            // 2. EXPORT SYSTEM (ICS & TEXT CALENDAR ACTION ROW)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "📤 Hamisha Kwenye Kalenda / Export",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = subColor
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Tengeneza faili maalum la Kikumbusho la Kalenda (Calendar ICS File) ili uweze kuunganisha na Google au Apple Calendar.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val icsContent = generateIcsFileContent(subject, subjectBlocks)
                                                clipboardManager.setText(AnnotatedString(icsContent))
                                                notificationBannerText = "iCal (.ics) copied! Paste/Save into calendar."
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = subColor),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Copy ICS", fontSize = 11.sp)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT)
                                                val examDateStr = if (subject.examDate > 0) formatter.format(Date(subject.examDate)) else "Unscheduled"
                                                val blocksText = if (subjectBlocks.isEmpty()) "Hakuna vipindi / No study blocks registered" else {
                                                    subjectBlocks.joinToString("\n") { block ->
                                                        val dayName = when (block.dayOfWeek) {
                                                            1 -> "Jumatatu / Monday"
                                                            2 -> "Jumanne / Tuesday"
                                                            3 -> "Jumatano / Wednesday"
                                                            4 -> "Alhamisi / Thursday"
                                                            5 -> "Ijumaa / Friday"
                                                            6 -> "Jumamosi / Saturday"
                                                            else -> "Jumapili / Sunday"
                                                        }
                                                        "- $dayName saa ${block.startTime} (${block.type})"
                                                    }
                                                }
                                                val summary = """
                                                    --- RATIBA NA VIKUMBUSHO ---
                                                    Somo / Course: ${subject.name}
                                                    Malengo / Target: Grade ${subject.targetGrade}
                                                    Tarehe ya Mtihani: $examDateStr
                                                    
                                                    Vipindi vya Masomo vya Kila Wiki:
                                                    $blocksText
                                                    --- Imesafirishwa kutoka Study OS ---
                                                """.trimIndent()
                                                clipboardManager.setText(AnnotatedString(summary))
                                                notificationBannerText = "Study plan summary copied to clipboard!"
                                            },
                                            modifier = Modifier.weight(1f),
                                            border = BorderStroke(1.dp, subColor),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Share Text", fontSize = 11.sp, color = subColor)
                                        }
                                    }
                                }
                            }

                            // 3. WEEKLY TIMETABLE SLOTS FOR THIS SUBJECT (100% REAL)
                            Column {
                                Text(
                                    text = "🗓️ Ratiba ya Kila Wiki / Allocated Classes",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))

                                if (subjectBlocks.isEmpty()) {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Hakuna vipindi bado kwa somo hili. Ongeza kipindi ukitumia sehemu ya Ratiba.",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(14.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    subjectBlocks.forEach { block ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(10.dp)
                                                    .fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Checkbox(
                                                        checked = block.isCompleted,
                                                        onCheckedChange = { viewModel.toggleStudyBlockComplete(block.id, it) }
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Column {
                                                        val dayText = when (block.dayOfWeek) {
                                                            1 -> "Jumatatu / Monday"
                                                            2 -> "Jumanne / Tuesday"
                                                            3 -> "Jumatano / Wednesday"
                                                            4 -> "Alhamisi / Thursday"
                                                            5 -> "Ijumaa / Friday"
                                                            6 -> "Jumamosi / Saturday"
                                                            else -> "Jumapili / Sunday"
                                                        }
                                                        Text(
                                                            text = dayText,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp,
                                                            color = if (block.isCompleted) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "Muda: ${block.startTime} (${block.durationMins} mins)",
                                                            fontSize = 11.sp,
                                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                                        )
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(subColor.copy(alpha = 0.15f))
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = block.type,
                                                        color = subColor,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. PERFORMANCE ASSESSMENT STATISTICS (100% FACTUAL MATCH)
                            Column {
                                Text(
                                    text = "📊 Historia ya Mtihani / Focus Quiz Performance",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))

                                if (subjectScores.isEmpty()) {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Hakuna majaribio yaliyorekodiwa bado. Fanya jaribio kwenye maktaba!",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(14.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    subjectScores.forEach { score ->
                                        val percent = ((score.score.toDouble() / score.total) * 100).toInt()
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(12.dp)
                                                    .fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(text = "Jaribio / Quiz Focus Test", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    if (score.weakTopics.isNotEmpty()) {
                                                        Text(text = "Weaknesses: ${score.weakTopics}", fontSize = 10.sp, color = Color(0xFFC62828))
                                                    }
                                                }
                                                Text(
                                                    text = "$percent% (${score.score}/${score.total})",
                                                    fontWeight = FontWeight.Black,
                                                    color = if (percent >= 70) Color(0xFF2E7D32) else Color(0xFFC62828),
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "notes" -> {
                            // WRITE NOTES SECTION
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, subColor.copy(alpha = 0.2f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("📝 Andika Dokezo Jipya / Add Note", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = subColor)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    
                                    OutlinedTextField(
                                        value = noteTitleInput,
                                        onValueChange = { noteTitleInput = it },
                                        label = { Text("Kichwa cha Dokezo / Title") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    
                                    OutlinedTextField(
                                        value = noteBodyInput,
                                        onValueChange = { noteBodyInput = it },
                                        label = { Text("Yaliyomo kwenye dokezo / Content...") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(80.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    
                                    OutlinedTextField(
                                        value = noteTagsInput,
                                        onValueChange = { noteTagsInput = it },
                                        label = { Text("Lebo (eg: #mitihani, #muhimu)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Button(
                                        onClick = {
                                            if (noteTitleInput.isNotBlank() && noteBodyInput.isNotBlank()) {
                                                viewModel.saveNote(subject.id, noteTitleInput, noteBodyInput, noteTagsInput)
                                                noteTitleInput = ""
                                                noteBodyInput = ""
                                                noteTagsInput = ""
                                                notificationBannerText = "Dokezo limehifadhiwa kwa ufanisi!"
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = subColor),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Hifadhi Dokezo / Save Note", fontSize = 12.sp)
                                    }
                                }
                            }

                            Divider(modifier = Modifier.padding(vertical = 4.dp))

                            // PERSISTED NOTES LIST
                            if (subjectNotes.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Hakuna madokezo yaliyoandikwa bado kwa somo hili.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                subjectNotes.forEach { note ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(note.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                                                IconButton(onClick = { viewModel.removeNote(note.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color.Gray)
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(note.content, style = MaterialTheme.typography.bodyMedium)
                                            if (note.tags.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(subColor.copy(alpha = 0.1f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(note.tags, color = subColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "flashcards" -> {
                            // WRITE FLASHCARDS FORM SECTION
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, subColor.copy(alpha = 0.2f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("📇 Unda Kadi Mpya / Add Flashcard", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = subColor)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    
                                    OutlinedTextField(
                                        value = fcQuestionInput,
                                        onValueChange = { fcQuestionInput = it },
                                        label = { Text("Swali kwenye Kadi (Question)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    
                                    OutlinedTextField(
                                        value = fcAnswerInput,
                                        onValueChange = { fcAnswerInput = it },
                                        label = { Text("Jibu (Answer explanation)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Button(
                                        onClick = {
                                            if (fcQuestionInput.isNotBlank() && fcAnswerInput.isNotBlank()) {
                                                viewModel.addManualFlashcard(subject.id, fcQuestionInput, fcAnswerInput)
                                                fcQuestionInput = ""
                                                fcAnswerInput = ""
                                                notificationBannerText = "Kadi imehifadhiwa kwa ufanisi!"
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = subColor),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Unda Kadi / Add Flashcard", fontSize = 12.sp)
                                    }
                                }
                            }

                            Divider(modifier = Modifier.padding(vertical = 4.dp))

                            // CARD STACK RECALL LOOP (INTEGRATIVE SM-2 CHECKS)
                            if (subjectFlashcards.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Hakuna kadi zilizosajiliwa bado kwa somo hili.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                Text(
                                    text = "Review Cards Spaced Repetition (Gusa Kadi kugeuza / Flip)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))

                                subjectFlashcards.forEach { card ->
                                    val isFlipped = flippedCardId == card.id
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { flippedCardId = if (isFlipped) null else card.id },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = if (isFlipped) subColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, if (isFlipped) subColor else Color.Gray.copy(alpha = 0.3f))
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = if (isFlipped) "ANSWER / JIBU" else "QUESTION / SWALI",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isFlipped) subColor else Color.Gray
                                                )
                                                Text(
                                                    text = "Mastery: ${card.mastery}%",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = subColor
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = if (isFlipped) card.answer else card.question,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            
                                            if (isFlipped) {
                                                Spacer(modifier = Modifier.height(14.dp))
                                                Text(
                                                    text = "Je, umeweza kukumbuka? (Rate your recall):",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    listOf(
                                                        "Again" to "Hapana ❌",
                                                        "Hard" to "Ngumu ⚠️",
                                                        "Medium" to "Sawa 🤔",
                                                        "Easy" to "Rahisi ✅"
                                                    ).forEach { (ratingKey, ratingLabel) ->
                                                        Button(
                                                            onClick = {
                                                                viewModel.submitFlashcardReview(card.id, ratingKey)
                                                                flippedCardId = null
                                                                notificationBannerText = "Ukaguzi wa kadi umewasilishwa!"
                                                            },
                                                            modifier = Modifier.weight(1f),
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = when (ratingKey) {
                                                                    "Again" -> Color(0xFFE53935)
                                                                    "Hard" -> Color(0xFFF57C00)
                                                                    "Medium" -> Color(0xFF1976D2)
                                                                    else -> Color(0xFF43A047)
                                                                }
                                                            ),
                                                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                                                            shape = RoundedCornerShape(6.dp)
                                                        ) {
                                                            Text(ratingLabel, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
            }
        }
    }
}

// RFC 2445 Standard iCalendar (.ics) String Generator
fun generateIcsFileContent(subject: Subject, blocks: List<StudyBlock>): String {
    val sb = java.lang.StringBuilder()
    sb.append("BEGIN:VCALENDAR\r\n")
    sb.append("VERSION:2.0\r\n")
    sb.append("PRODID:-//StudyOS//NONSGML Calendar 1.0//EN\r\n")
    sb.append("CALSCALE:GREGORIAN\r\n")
    sb.append("METHOD:PUBLISH\r\n")
    
    val utcFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
       timeZone = SimpleTimeZone(0, "UTC")
    }
    val nowStr = utcFormat.format(Date())
    
    // 1. Add Exam Reminder
    if (subject.examDate > 0L) {
        val startStr = utcFormat.format(Date(subject.examDate))
        val endStr = utcFormat.format(Date(subject.examDate + 2 * 3600 * 1000L))
        sb.append("BEGIN:VEVENT\r\n")
        sb.append("UID:exam_${subject.id}_${System.currentTimeMillis()}@studyos.com\r\n")
        sb.append("DTSTAMP:$nowStr\r\n")
        sb.append("DTSTART:$startStr\r\n")
        sb.append("DTEND:$endStr\r\n")
        sb.append("SUMMARY:MTIHANI: ${subject.name} (Exam)\r\n")
        sb.append("DESCRIPTION:Kikumbusho cha mtihani wa ${subject.name}. Daraja linalolengwa: ${subject.targetGrade}\r\n")
        sb.append("BEGIN:VALARM\r\n")
        sb.append("TRIGGER:-PT24H\r\n")
        sb.append("ACTION:DISPLAY\r\n")
        sb.append("DESCRIPTION:Kumbusho la Mtihani: ${subject.name} utakuwa kesho!\r\n")
        sb.append("END:VALARM\r\n")
        sb.append("END:VEVENT\r\n")
    }
    
    // 2. Add Scheduled study sessions
    blocks.forEachIndexed { index, b ->
        val timeParts = b.startTime.split(":")
        val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: 9
        val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0
        
        val cal = Calendar.getInstance()
        val curDay = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
        val diff = (b.dayOfWeek - curDay + 7) % 7
        cal.add(Calendar.DAY_OF_YEAR, diff)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        
        val bStart = utcFormat.format(cal.time)
        cal.add(Calendar.MINUTE, b.durationMins)
        val bEnd = utcFormat.format(cal.time)
        
        val dayName = when (b.dayOfWeek) {
            1 -> "MO"
            2 -> "TU"
            3 -> "WE"
            4 -> "TH"
            5 -> "FR"
            6 -> "SA"
            else -> "SU"
        }
        
        sb.append("BEGIN:VEVENT\r\n")
        sb.append("UID:block_${subject.id}_${b.id}_${index}@studyos.com\r\n")
        sb.append("DTSTAMP:$nowStr\r\n")
        sb.append("DTSTART:$bStart\r\n")
        sb.append("DTEND:$bEnd\r\n")
        sb.append("RRULE:FREQ=WEEKLY;BYDAY=$dayName\r\n")
        sb.append("SUMMARY:Kipindi Masomo: ${subject.name} (${b.type})\r\n")
        sb.append("DESCRIPTION:Ratiba ya kujifunza somo la ${subject.name}. Aina ya Kipindi: ${b.type}\r\n")
        sb.append("BEGIN:VALARM\r\n")
        sb.append("TRIGGER:-PT15M\r\n")
        sb.append("ACTION:DISPLAY\r\n")
        sb.append("DESCRIPTION:Kipindi chako cha ${subject.name} kitaanza baada ya dakika 15!\r\n")
        sb.append("END:VALARM\r\n")
        sb.append("END:VEVENT\r\n")
    }
    
    sb.append("END:VCALENDAR\r\n")
    return sb.toString()
}
