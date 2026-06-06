package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class StudyViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: StudyRepository

    init {
        val database = AppDatabase.getDatabase(application)
        repository = StudyRepository(database.studyDao)
        
        // Initialize default streak if none exists
        viewModelScope.launch {
            val s = repository.getStudyStreakDirect()
            if (s == null) {
                repository.saveStudyStreak(StudyStreak(id = 1, currentStreak = 0, maxStreak = 0))
            }
            // Initialize default profile if none exists
            val p = repository.getProfileDirect()
            if (p == null) {
                repository.saveProfile(UserProfile())
            }
        }
    }

    // --- State Stream Observers ---
    val userProfile: StateFlow<UserProfile> = repository.userProfile
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfile())

    val allSubjects: StateFlow<List<Subject>> = repository.allSubjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudyBlocks: StateFlow<List<StudyBlock>> = repository.allStudyBlocks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDocuments: StateFlow<List<Document>> = repository.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNotes: StateFlow<List<Note>> = repository.allNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFlashcards: StateFlow<List<Flashcard>> = repository.allFlashcards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudyLogs: StateFlow<List<StudyLog>> = repository.allStudyLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allQuizScores: StateFlow<List<QuizScore>> = repository.allQuizScores
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMilestones: StateFlow<List<RoadmapMilestone>> = repository.allMilestones
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyStreak: StateFlow<StudyStreak> = repository.studyStreak
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyStreak())

    // --- Active/Temporary States ---
    private val _pomodoroTimerLeft = MutableStateFlow(25 * 60) // in seconds
    val pomodoroTimerLeft = _pomodoroTimerLeft.asStateFlow()

    private val _isPomodoroRunning = MutableStateFlow(false)
    val isPomodoroRunning = _isPomodoroRunning.asStateFlow()

    private val _activePomodoroMode = MutableStateFlow("Study") // Study, Short Break, Long Break
    val activePomodoroMode = _activePomodoroMode.asStateFlow()

    private val _selectedPomodoroSubjectId = MutableStateFlow<Int?>(null)
    val selectedPomodoroSubjectId = _selectedPomodoroSubjectId.asStateFlow()

    private val _studyMinutesToday = MutableStateFlow(0)
    val studyMinutesToday = _studyMinutesToday.asStateFlow()

    // Timer Job simulation
    private var timerJob: java.util.Timer? = null

    // Locale Translations lookup helper
    fun translate(key: String): String {
        val lang = userProfile.value.currentLanguage
        return TRANSLATIONS[lang]?.get(key) ?: TRANSLATIONS["en"]?.get(key) ?: key
    }

    // --- Onboarding / Setup Complete action ---
    fun saveOnboardingProfile(
        name: String,
        college: String,
        course: String,
        yearSem: String,
        stdId: String,
        dailyHours: Float,
        prefTime: String,
        style: String,
        restDaysList: List<String>,
        gpa: Double
    ) {
        viewModelScope.launch {
            val restDaysStr = restDaysList.joinToString(",")
            val current = userProfile.value
            val updated = current.copy(
                fullName = name,
                university = college,
                courseProgram = course,
                yearSemester = yearSem,
                studentId = stdId,
                dailyStudyHours = dailyHours,
                preferredTime = prefTime,
                studyStyle = style,
                restDays = restDaysStr,
                targetGpa = gpa,
                isCompleted = true
            )
            repository.saveProfile(updated)
            // Automatically regenerate timetable
            generateWeeklyTimetable()
        }
    }

    // --- Language and System Style triggers ---
    fun setLanguage(langCode: String) {
        viewModelScope.launch {
            val current = userProfile.value
            repository.saveProfile(current.copy(currentLanguage = langCode))
        }
    }

    fun toggleDyslexiaMode(enabled: Boolean) {
        viewModelScope.launch {
            val current = userProfile.value
            repository.saveProfile(current.copy(dyslexiaModeOn = enabled))
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            val current = userProfile.value
            repository.saveProfile(current.copy(darkModeOn = enabled))
        }
    }

    // --- Subjects Management ---
    fun addSubject(
        name: String,
        colorHex: String,
        targetGrade: String,
        priority: Int,
        examDate: Long,
        semStart: Long,
        semEnd: Long
    ) {
        viewModelScope.launch {
            val subject = Subject(
                name = name,
                colorHex = colorHex,
                targetGrade = targetGrade,
                priority = priority,
                examDate = examDate,
                semesterStart = semStart,
                semesterEnd = semEnd
            )
            repository.saveSubject(subject)
            generateWeeklyTimetable()
        }
    }

    fun removeSubject(id: Int) {
        viewModelScope.launch {
            repository.deleteSubject(id)
            generateWeeklyTimetable()
        }
    }

    // --- Timetable Generation (Local Logic Scheduling Algorithm) ---
    // Assigns study blocks proportionally based on priority and exam proximity
    fun generateWeeklyTimetable() {
        viewModelScope.launch {
            val subjects = repository.getSubjectsDirect()
            if (subjects.isEmpty()) return@launch

            val profile = repository.getProfileDirect() ?: UserProfile()
            val quizzes = repository.getQuizScoresDirect()

            // Calculate weight for each subject
            // Weight = Priority + ProximityFactor + WeaknessFactor
            val subjectWeights = mutableMapOf<Int, Double>()
            val now = System.currentTimeMillis()

            for (sub in subjects) {
                var weight = sub.priority.toDouble()

                // Exam proximity: within 14 days adds 6, within 30 days adds 3
                if (sub.examDate > now) {
                    val daysRemaining = (sub.examDate - now) / (1000 * 3600 * 24L)
                    when {
                        daysRemaining in 1..14 -> weight += 6.0
                        daysRemaining in 15..30 -> weight += 3.0
                    }
                }

                // Weakness factor from quiz scores: average score < 60% adds 4
                val subScores = quizzes.filter { it.subjectId == sub.id }
                if (subScores.isNotEmpty()) {
                    val avgScore = subScores.map { (it.score.toDouble() / it.total) * 100 }.average()
                    if (avgScore < 60.0) {
                        weight += 4.0
                    }
                }

                subjectWeights[sub.id] = weight
            }

            val totalWeight = subjectWeights.values.sum()
            if (totalWeight <= 0.0) return@launch

            // Filter out rest days
            val restDays = profile.restDays.split(",").map { it.trim().lowercase() }
            val daysToStudy = (1..7).filter { dayNum ->
                val dayStr = when(dayNum) {
                    1 -> "monday"
                    2 -> "tuesday"
                    3 -> "wednesday"
                    4 -> "thursday"
                    5 -> "friday"
                    6 -> "saturday"
                    else -> "sunday"
                }
                dayStr !in restDays
            }

            if (daysToStudy.isEmpty()) return@launch

            // Total hours per week study slots
            val dailyHours = profile.dailyStudyHours
            // We model study blocks as 1 hour each
            val totalWeeklyBlocks = (dailyHours * daysToStudy.size).toInt().coerceIn(1, 40)

            val blocksToGenerate = mutableListOf<StudyBlock>()
            var allocatedBlocksCount = 0

            // Distribute blocks based on proportional weights
            val subjectBlockCounts = mutableMapOf<Int, Int>()
            subjects.forEach { sub ->
                val proportion = subjectWeights[sub.id]!! / totalWeight
                var blockCount = (proportion * totalWeeklyBlocks).toInt()
                if (blockCount == 0 && subjects.size <= totalWeeklyBlocks) {
                    blockCount = 1 // At least 1 block if space permits
                }
                subjectBlockCounts[sub.id] = blockCount
                allocatedBlocksCount += blockCount
            }

            // Fill leftover blocks
            var leftover = totalWeeklyBlocks - allocatedBlocksCount
            while (leftover > 0) {
                val highestWeightSub = subjectWeights.entries.maxByOrNull { it.value }?.key
                if (highestWeightSub != null) {
                    subjectBlockCounts[highestWeightSub] = (subjectBlockCounts[highestWeightSub] ?: 0) + 1
                }
                leftover--
            }

            // Schedule blocks into the active study days
            val timeSlots = when (profile.preferredTime.lowercase()) {
                "morning" -> listOf("08:00", "09:30", "11:00")
                "evening" -> listOf("16:00", "17:30", "19:00")
                "night" -> listOf("20:00", "21:30", "23:00")
                else -> listOf("13:00", "14:30", "16:00") // Afternoon default
            }

            var dayIndex = 0
            var slotIndex = 0

            for (sub in subjects) {
                val blocksNeeded = subjectBlockCounts[sub.id] ?: 0
                for (b in 1..blocksNeeded) {
                    if (daysToStudy.isEmpty()) break
                    val day = daysToStudy[dayIndex % daysToStudy.size]
                    val time = timeSlots[slotIndex % timeSlots.size]

                    blocksToGenerate.add(
                        StudyBlock(
                            subjectId = sub.id,
                            subjectName = sub.name,
                            dayOfWeek = day,
                            startTime = time,
                            durationMins = 60,
                            isCompleted = false,
                            type = if (b % 2 == 0) "Practice" else "Review"
                        )
                    )

                    // Advance appointment schedules
                    slotIndex++
                    if (slotIndex >= timeSlots.size) {
                        slotIndex = 0
                        dayIndex++
                    }
                }
            }

            repository.clearAllStudyBlocks()
            repository.saveStudyBlocks(blocksToGenerate)
        }
    }

    fun toggleStudyBlockComplete(id: Int, completed: Boolean) {
        viewModelScope.launch {
            val blocks = repository.getStudyBlocksDirect()
            val target = blocks.find { it.id == id }
            if (target != null) {
                val updated = target.copy(isCompleted = completed)
                repository.addStudyBlock(updated)

                // If completed, let's automatically log it and process streak checks!
                if (completed) {
                    logCompletedSession(target.subjectId, target.durationMins)
                }
            }
        }
    }

    fun deleteStudyBlock(id: Int) {
        viewModelScope.launch {
            repository.deleteStudyBlock(id)
        }
    }

    fun addStudyBlock(block: StudyBlock) {
        viewModelScope.launch {
            repository.addStudyBlock(block)
        }
    }

    // --- Spaced Repetition (SM-2 Spaced Repetition Algorithm) ---
    fun submitFlashcardReview(cardId: Int, rating: String) {
        viewModelScope.launch {
            val cards = repository.getFlashcardsDirect()
            val card = cards.find { it.id == cardId } ?: return@launch

            var ef = card.easeFactor
            var reps = card.repetitions
            var interval = card.intervalDays

            when (rating) {
                "Again" -> {
                    reps = 0
                    interval = 1
                    ef = (ef - 0.2).coerceAtLeast(1.3)
                }
                "Hard" -> {
                    reps += 1
                    interval = when (reps) {
                        1 -> 1
                        2 -> 3
                        else -> (interval * ef * 0.8).toInt()
                    }.coerceAtLeast(1)
                    ef = (ef - 0.15).coerceAtLeast(1.3)
                }
                "Medium" -> {
                    reps += 1
                    interval = when (reps) {
                        1 -> 1
                        2 -> 5
                        else -> (interval * ef).toInt()
                    }.coerceAtLeast(1)
                }
                "Easy" -> {
                    reps += 1
                    interval = when (reps) {
                        1 -> 2
                        2 -> 7
                        else -> (interval * ef * 1.3).toInt()
                    }.coerceAtLeast(1)
                    ef = (ef + 0.15).coerceAtLeast(1.3)
                }
            }

            val nextReview = System.currentTimeMillis() + interval * 24L * 3600 * 1000
            val mastery = (reps * 20).coerceIn(0, 100)

            val updated = card.copy(
                easeFactor = ef,
                repetitions = reps,
                intervalDays = interval,
                nextReviewDate = nextReview,
                mastery = mastery
            )
            repository.saveFlashcard(updated)

            // Increment streak or study logs for completing reviews!
            logCompletedSession(card.subjectId, 5)
        }
    }

    fun addManualFlashcard(subjectId: Int, question: String, answer: String) {
        viewModelScope.launch {
            repository.saveFlashcard(
                Flashcard(
                    subjectId = subjectId,
                    question = question,
                    answer = answer
                )
            )
        }
    }

    // --- Document Processing (Local Client-Side Parser) ---
    fun uploadDocumentText(title: String, rawContent: String, subjectId: Int) {
        viewModelScope.launch {
            // 1. Process keywords using local TF-IDF helper
            val keywords = DocumentEngine.extractKeywords(rawContent, 6)
            val keywordsStr = keywords.joinToString(",")

            // 2. Save Document structure
            val docId = repository.saveDocument(
                Document(
                    title = title,
                    rawText = rawContent,
                    parsedKeywords = keywordsStr
                )
            ).toInt()

            // 3. Extract and save auto-generated definition flashcards
            val autoCards = DocumentEngine.generateFlashcards(rawContent)
            for (ac in autoCards) {
                repository.saveFlashcard(
                    Flashcard(
                        subjectId = subjectId,
                        documentId = docId,
                        question = ac.question,
                        answer = ac.answer
                    )
                )
            }
        }
    }

    fun deleteDocument(id: Int) {
        viewModelScope.launch {
            repository.deleteDocument(id)
        }
    }

    // --- Notes Management ---
    fun saveNote(subjectId: Int, title: String, content: String, tags: String) {
        viewModelScope.launch {
            repository.saveNote(
                Note(
                    subjectId = subjectId,
                    title = title,
                    content = content,
                    tags = tags,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun removeNote(id: Int) {
        viewModelScope.launch {
            repository.deleteNote(id)
        }
    }

    // --- Quiz Mock Exam Generator (100% Client-Side Grounded Content) ---
    fun runMockQuizForSubject(subjectId: Int, scoreNum: Int, totalNum: Int, weakTopicsList: List<String>) {
        viewModelScope.launch {
            repository.saveQuizScore(
                QuizScore(
                    subjectId = subjectId,
                    score = scoreNum,
                    total = totalNum,
                    weakTopics = weakTopicsList.joinToString(",")
                )
            )
            // Quiz score updates weights/timetables
            generateWeeklyTimetable()
        }
    }

    // --- Streaks & Study Logs Core Logic ---
    private fun logCompletedSession(subjectId: Int, mins: Int) {
        viewModelScope.launch {
            // Log study session
            repository.saveStudyLog(
                StudyLog(
                    subjectId = subjectId,
                    minutes = mins
                )
            )
            _studyMinutesToday.value += mins

            // Streak check
            val streakData = repository.getStudyStreakDirect() ?: StudyStreak()
            val now = System.currentTimeMillis()
            val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.ROOT)
            val todayStr = dateFormat.format(Date(now))
            val lastStudyStr = dateFormat.format(Date(streakData.lastStudyDate))

            if (todayStr == lastStudyStr) {
                // Done today already, don't modify streak
                return@launch
            }

            val calToday = Calendar.getInstance()
            val calLast = Calendar.getInstance()
            calLast.timeInMillis = streakData.lastStudyDate

            // Check if last study was yesterday
            calLast.add(Calendar.DAY_OF_YEAR, 1)
            val isYesterday = dateFormat.format(calLast.time) == todayStr

            if (isYesterday || streakData.lastStudyDate == 0L) {
                // Incremental sequence
                val nextStreak = streakData.currentStreak + 1
                val nextMax = maxOf(nextStreak, streakData.maxStreak)
                repository.saveStudyStreak(
                    streakData.copy(
                        currentStreak = nextStreak,
                        maxStreak = nextMax,
                        lastStudyDate = now
                    )
                )
            } else {
                // Days skipped! Check streak freeze
                if (streakData.streakFreezesLeft > 0) {
                    // Use a streak freeze on active saving!
                    repository.saveStudyStreak(
                        streakData.copy(
                            streakFreezesLeft = streakData.streakFreezesLeft - 1,
                            lastStudyDate = now // set to now so streak is preserved
                        )
                    )
                } else {
                    // Freeze exhausted: reset sequence to 1
                    repository.saveStudyStreak(
                        streakData.copy(
                            currentStreak = 1,
                            lastStudyDate = now
                        )
                    )
                }
            }
        }
    }

    // Streak Freeze activation
    fun checkAndRecoverStreakOnInactivity() {
        viewModelScope.launch {
            val streakData = repository.getStudyStreakDirect() ?: return@launch
            if (streakData.lastStudyDate == 0L) return@launch

            val now = System.currentTimeMillis()
            val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.ROOT)
            val todayStr = dateFormat.format(Date(now))
            val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            val yesterdayStr = dateFormat.format(yesterdayCal.time)
            val lastStudyStr = dateFormat.format(Date(streakData.lastStudyDate))

            if (lastStudyStr == todayStr || lastStudyStr == yesterdayStr) {
                // Active sequence
                return@launch
            }

            // Streak broke because last study date is older than yesterday.
            // Check if streak freeze can rescue!
            if (streakData.streakFreezesLeft > 0) {
                repository.saveStudyStreak(
                    streakData.copy(
                        streakFreezesLeft = streakData.streakFreezesLeft - 1,
                        lastStudyDate = now - (24 * 3600 * 1000) // pretend we studied yesterday to shield the streak
                    )
                )
            } else {
                // Clear streak
                repository.saveStudyStreak(
                    streakData.copy(currentStreak = 0)
                )
            }
        }
    }

    fun refillStreakFreezeWeekly() {
        viewModelScope.launch {
            val streakData = repository.getStudyStreakDirect() ?: return@launch
            repository.saveStudyStreak(streakData.copy(streakFreezesLeft = 1))
        }
    }

    // --- Pomodoro Action Handlers ---
    fun selectPomodoroSubject(subId: Int?) {
        _selectedPomodoroSubjectId.value = subId
    }

    fun startPomodoroTimer(mins: Int = 25) {
        timerJob?.cancel()
        _isPomodoroRunning.value = true
        _pomodoroTimerLeft.value = mins * 60

        timerJob = java.util.Timer()
        timerJob?.scheduleAtFixedRate(object : TimerTask() {
            override fun run() {
                if (_pomodoroTimerLeft.value > 0) {
                    _pomodoroTimerLeft.value -= 1
                } else {
                    timerJob?.cancel()
                    _isPomodoroRunning.value = false
                    // Record successful block studied in database
                    val subId = _selectedPomodoroSubjectId.value
                    if (subId != null) {
                        logCompletedSession(subId, mins)
                    }
                }
            }
        }, 1000, 1000)
    }

    fun togglePauseTimer() {
        if (_isPomodoroRunning.value) {
            timerJob?.cancel()
            _isPomodoroRunning.value = false
        } else {
            // Resume with remaining time
            _isPomodoroRunning.value = true
            val remainingMins = _pomodoroTimerLeft.value / 60
            startPomodoroTimer(if (remainingMins <= 0) 1 else remainingMins)
        }
    }

    fun resetPomodoroTimer() {
        timerJob?.cancel()
        _isPomodoroRunning.value = false
        _pomodoroTimerLeft.value = 25 * 60
    }

    // --- Milestones ---
    fun toggleRoadmapMilestone(milestoneId: String, isCompleted: Boolean, courseType: String) {
        viewModelScope.launch {
            repository.saveMilestone(
                RoadmapMilestone(
                    milestoneId = milestoneId,
                    isCompleted = isCompleted,
                    courseType = courseType
                )
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }


    companion object {
        // Bi-lingual local definitions list
        val TRANSLATIONS = mapOf(
            "en" to mapOf(
                "title" to "STUDY OS",
                "subtitle" to "Personal Academic Operating System",
                "nav_home" to "Home",
                "nav_planner" to "Planner",
                "nav_library" to "Library",
                "nav_flashcards" to "Flashcards",
                "nav_progress" to "Progress",
                "onboarding" to "Initial Wizard Plan",
                "profile_title" to "Step 1: Personal Profile",
                "setup_title" to "Step 2: Academic Setup",
                "prefs_title" to "Step 3: Preferences",
                "goals_title" to "Step 4: target Goals",
                "study_streak" to "Study Streak",
                "exam_days" to "Days to Exam",
                "hours_studied" to "Min studied",
                "start_focus" to "Start Focus Timer",
                "mock_exam" to "Create Mock Exam",
                "notes_editor" to "Rich Notes Editor",
                "dyslexia_font" to "Sustained Font Space",
                "dark_mode" to "Dark Visual Canvas",
                "language" to "Bilingual Mode",
                "streak_badge" to "Days Streak",
                "exam_at_glance" to "Exams Countdown",
                "weak_areas" to "Weakness Focus Recommendation",
                "no_materials" to "This topic was not found in your uploaded materials. Consider uploading a relevant document or textbook chapter.",
                "save" to "Save",
                "setup_guide" to "Please complete onboarding to initialize your custom dashboard",
                "suggest_sound" to "Suggested Break Tip: stretch your shoulders, hydrate fully, and relax focus."
            ),
            "sw" to mapOf(
                "title" to "STUDY OS",
                "subtitle" to "Mfumo Kibinafsi wa Masomo",
                "nav_home" to "Nyumbani",
                "nav_planner" to "Ratiba",
                "nav_library" to "Maktaba",
                "nav_flashcards" to "Kadi za Flash",
                "nav_progress" to "Maendeleo",
                "onboarding" to "Mpango wa Awali wa Mchawi",
                "profile_title" to "Hatua ya 1: Wasifu wa Kibinafsi",
                "setup_title" to "Hatua ya 2: Usanidi wa Chuo",
                "prefs_title" to "Hatua ya 3: Upendeleo wa Masomo",
                "goals_title" to "Hatua ya 4: Malengo Yako",
                "study_streak" to "Mfululizo wa Siku za Masomo",
                "exam_days" to "Siku zilizobaki kufanya mtihani",
                "hours_studied" to "Dakika ulizosoma leo",
                "start_focus" to "Anza Kipima-muda cha Focus",
                "mock_exam" to "Fungua Mtihani wa Majaribio",
                "notes_editor" to "Mhariri wa Vidokezo",
                "dyslexia_font" to "Utofauti wa herufi kwa kusoma",
                "dark_mode" to "Mwonekano mweusi wa Skrini",
                "language" to "Toleo la Lugha mbili",
                "streak_badge" to "Siku za Mfululizo",
                "exam_at_glance" to "Muda wa Mtihani",
                "weak_areas" to "Maeneo ya Kurejelea Upya ya Haraka",
                "no_materials" to "Mada hii haijapatikana kwenye nyaraka ulizopakia. Fikiria kupakia hati husika au sura ya kitabu cha kiada hapa.",
                "save" to "Hifadhi",
                "setup_guide" to "Tafadhali kamilisha hatua za kwanza ili kupata Dashibodi yako ya masomo",
                "suggest_sound" to "Kidokezo cha mapumziko: nyoosha mikono, kunywa maji ya kutosha, pumzika."
            )
        )
    }
}
