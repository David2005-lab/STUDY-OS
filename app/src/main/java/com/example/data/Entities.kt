package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val fullName: String = "",
    val university: String = "",
    val courseProgram: String = "",
    val yearSemester: String = "",
    val studentId: String = "",
    val isCompleted: Boolean = false,
    val dailyStudyHours: Float = 4.0f,
    val preferredTime: String = "Afternoon", // Morning / Afternoon / Evening / Night
    val studyStyle: String = "Practice", // Visual / Reading / Practice
    val restDays: String = "Sunday", // comma-separated
    val targetGpa: Double = 4.0,
    val prioritySubjects: String = "", // comma-separated list of subject IDs
    val currentLanguage: String = "en", // "en" or "sw" (Kiswahili)
    val dyslexiaModeOn: Boolean = false,
    val darkModeOn: Boolean = false
)

@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val colorHex: String,
    val targetGrade: String,
    val priority: Int = 3, // 1 to 5 (highest)
    val examDate: Long = 0L,
    val semesterStart: Long = 0L,
    val semesterEnd: Long = 0L
)

@Entity(tableName = "study_blocks")
data class StudyBlock(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subjectId: Int,
    val subjectName: String,
    val dayOfWeek: Int, // 1 = Monday, ..., 7 = Sunday
    val startTime: String, // e.g. "09:00"
    val durationMins: Int = 60,
    val isCompleted: Boolean = false,
    val type: String = "Review" // e.g., "Review", "Practice", "Lecture"
)

@Entity(tableName = "documents")
data class Document(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val rawText: String,
    val parsedKeywords: String = "", // comma separated or simple JSON string representation
    val parsedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subjectId: Int,
    val title: String,
    val content: String,
    val tags: String = "", // comma separated, eg: "#important,#exam"
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "flashcards")
data class Flashcard(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subjectId: Int,
    val documentId: Int? = null,
    val question: String,
    val answer: String,
    // SM-2 Spaced Repetition Fields
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewDate: Long = System.currentTimeMillis(),
    val mastery: Int = 0 // 0 to 100%
)

@Entity(tableName = "study_logs")
data class StudyLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subjectId: Int,
    val minutes: Int,
    val date: Long = System.currentTimeMillis(),
    val focusType: String = "Pomodoro",
    val notes: String = ""
)

@Entity(tableName = "quiz_scores")
data class QuizScore(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subjectId: Int,
    val score: Int,
    val total: Int,
    val date: Long = System.currentTimeMillis(),
    val weakTopics: String = "" // comma separated list of topics
)

@Entity(tableName = "roadmap_milestones")
data class RoadmapMilestone(
    @PrimaryKey val milestoneId: String,
    val isCompleted: Boolean = false,
    val courseType: String = "" // e.g. "Computer Science", "Medicine"
)

@Entity(tableName = "study_streak")
data class StudyStreak(
    @PrimaryKey val id: Int = 1,
    val currentStreak: Int = 0,
    val maxStreak: Int = 0,
    val lastStudyDate: Long = 0L,
    val streakFreezesLeft: Int = 1
)
