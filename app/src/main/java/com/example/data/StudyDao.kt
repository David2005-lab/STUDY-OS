package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {

    // --- User Profile ---
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun getUserProfileFlow(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    suspend fun getUserProfileDirect(): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserProfile(userProfile: UserProfile)

    // --- Subjects ---
    @Query("SELECT * FROM subjects ORDER BY name ASC")
    fun getAllSubjects(): Flow<List<Subject>>

    @Query("SELECT * FROM subjects ORDER BY name ASC")
    suspend fun getAllSubjectsDirect(): List<Subject>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun getSubjectById(id: Int): Subject?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: Subject): Long

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun deleteSubject(id: Int)

    // --- Study Blocks ---
    @Query("SELECT * FROM study_blocks")
    fun getAllStudyBlocksFlow(): Flow<List<StudyBlock>>

    @Query("SELECT * FROM study_blocks")
    suspend fun getAllStudyBlocksDirect(): List<StudyBlock>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyBlock(block: StudyBlock)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyBlocks(blocks: List<StudyBlock>)

    @Query("DELETE FROM study_blocks WHERE id = :id")
    suspend fun deleteStudyBlock(id: Int)

    @Query("DELETE FROM study_blocks")
    suspend fun clearAllStudyBlocks()

    // --- Documents ---
    @Query("SELECT * FROM documents ORDER BY parsedAt DESC")
    fun getAllDocuments(): Flow<List<Document>>

    @Query("SELECT * FROM documents ORDER BY parsedAt DESC")
    suspend fun getAllDocumentsDirect(): List<Document>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getDocumentById(id: Int): Document?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: Document): Long

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocument(id: Int)

    // --- Notes ---
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun getAllNotesFlow(): Flow<List<Note>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesDirect(): List<Note>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNoteById(id: Int): Note?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: Note)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: Int)

    // --- Flashcards ---
    @Query("SELECT * FROM flashcards")
    fun getAllFlashcardsFlow(): Flow<List<Flashcard>>

    @Query("SELECT * FROM flashcards")
    suspend fun getAllFlashcardsDirect(): List<Flashcard>

    @Query("SELECT * FROM flashcards WHERE subjectId = :subjectId")
    fun getFlashcardsBySubjectFlow(subjectId: Int): Flow<List<Flashcard>>

    @Query("SELECT * FROM flashcards WHERE nextReviewDate <= :time")
    fun getDueFlashcardsFlow(time: Long): Flow<List<Flashcard>>

    @Query("SELECT * FROM flashcards WHERE nextReviewDate <= :time")
    suspend fun getDueFlashcardsDirect(time: Long): List<Flashcard>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlashcard(flashcard: Flashcard)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlashcards(flashcards: List<Flashcard>)

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun deleteFlashcard(id: Int)

    // --- Study Logs ---
    @Query("SELECT * FROM study_logs ORDER BY date DESC")
    fun getAllStudyLogsFlow(): Flow<List<StudyLog>>

    @Query("SELECT * FROM study_logs ORDER BY date DESC")
    suspend fun getAllStudyLogsDirect(): List<StudyLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyLog(log: StudyLog)

    // --- Quiz Scores ---
    @Query("SELECT * FROM quiz_scores ORDER BY date DESC")
    fun getAllQuizScoresFlow(): Flow<List<QuizScore>>

    @Query("SELECT * FROM quiz_scores ORDER BY date DESC")
    suspend fun getAllQuizScoresDirect(): List<QuizScore>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizScore(score: QuizScore)

    // --- Roadmap Milestones ---
    @Query("SELECT * FROM roadmap_milestones")
    fun getAllRoadmapMilestonesFlow(): Flow<List<RoadmapMilestone>>

    @Query("SELECT * FROM roadmap_milestones")
    suspend fun getAllRoadmapMilestonesDirect(): List<RoadmapMilestone>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestone(milestone: RoadmapMilestone)

    // --- Study Streak ---
    @Query("SELECT * FROM study_streak WHERE id = 1 LIMIT 1")
    fun getStudyStreakFlow(): Flow<StudyStreak?>

    @Query("SELECT * FROM study_streak WHERE id = 1 LIMIT 1")
    suspend fun getStudyStreakDirect(): StudyStreak?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyStreak(streak: StudyStreak)
}
