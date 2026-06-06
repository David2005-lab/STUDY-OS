package com.example.data

import kotlinx.coroutines.flow.Flow

class StudyRepository(private val dao: StudyDao) {

    // Profile
    val userProfile: Flow<UserProfile?> = dao.getUserProfileFlow()
    suspend fun getProfileDirect(): UserProfile? = dao.getUserProfileDirect()
    suspend fun saveProfile(profile: UserProfile) = dao.insertUserProfile(profile)

    // Subjects
    val allSubjects: Flow<List<Subject>> = dao.getAllSubjects()
    suspend fun getSubjectsDirect(): List<Subject> = dao.getAllSubjectsDirect()
    suspend fun getSubjectById(id: Int): Subject? = dao.getSubjectById(id)
    suspend fun saveSubject(subject: Subject): Long = dao.insertSubject(subject)
    suspend fun deleteSubject(id: Int) = dao.deleteSubject(id)

    // Study Blocks
    val allStudyBlocks: Flow<List<StudyBlock>> = dao.getAllStudyBlocksFlow()
    suspend fun getStudyBlocksDirect(): List<StudyBlock> = dao.getAllStudyBlocksDirect()
    suspend fun addStudyBlock(block: StudyBlock) = dao.insertStudyBlock(block)
    suspend fun saveStudyBlocks(blocks: List<StudyBlock>) = dao.insertStudyBlocks(blocks)
    suspend fun deleteStudyBlock(id: Int) = dao.deleteStudyBlock(id)
    suspend fun clearAllStudyBlocks() = dao.clearAllStudyBlocks()

    // Documents
    val allDocuments: Flow<List<Document>> = dao.getAllDocuments()
    suspend fun getDocumentsDirect(): List<Document> = dao.getAllDocumentsDirect()
    suspend fun getDocumentById(id: Int): Document? = dao.getDocumentById(id)
    suspend fun saveDocument(document: Document): Long = dao.insertDocument(document)
    suspend fun deleteDocument(id: Int) = dao.deleteDocument(id)

    // Notes
    val allNotes: Flow<List<Note>> = dao.getAllNotesFlow()
    suspend fun getNotesDirect(): List<Note> = dao.getAllNotesDirect()
    suspend fun getNoteById(id: Int): Note? = dao.getNoteById(id)
    suspend fun saveNote(note: Note) = dao.insertNote(note)
    suspend fun deleteNote(id: Int) = dao.deleteNote(id)

    // Flashcards
    val allFlashcards: Flow<List<Flashcard>> = dao.getAllFlashcardsFlow()
    suspend fun getFlashcardsDirect(): List<Flashcard> = dao.getAllFlashcardsDirect()
    fun getFlashcardsBySubject(subId: Int): Flow<List<Flashcard>> = dao.getFlashcardsBySubjectFlow(subId)
    fun getDueFlashcards(time: Long): Flow<List<Flashcard>> = dao.getDueFlashcardsFlow(time)
    suspend fun getDueFlashcardsDirect(time: Long): List<Flashcard> = dao.getDueFlashcardsDirect(time)
    suspend fun saveFlashcard(flashcard: Flashcard) = dao.insertFlashcard(flashcard)
    suspend fun saveFlashcards(flashcards: List<Flashcard>) = dao.insertFlashcards(flashcards)
    suspend fun deleteFlashcard(id: Int) = dao.deleteFlashcard(id)

    // Study Logs
    val allStudyLogs: Flow<List<StudyLog>> = dao.getAllStudyLogsFlow()
    suspend fun getStudyLogsDirect(): List<StudyLog> = dao.getAllStudyLogsDirect()
    suspend fun saveStudyLog(log: StudyLog) = dao.insertStudyLog(log)

    // Quiz Scores
    val allQuizScores: Flow<List<QuizScore>> = dao.getAllQuizScoresFlow()
    suspend fun getQuizScoresDirect(): List<QuizScore> = dao.getAllQuizScoresDirect()
    suspend fun saveQuizScore(score: QuizScore) = dao.insertQuizScore(score)

    // Milestones
    val allMilestones: Flow<List<RoadmapMilestone>> = dao.getAllRoadmapMilestonesFlow()
    suspend fun getMilestonesDirect(): List<RoadmapMilestone> = dao.getAllRoadmapMilestonesDirect()
    suspend fun saveMilestone(milestone: RoadmapMilestone) = dao.insertMilestone(milestone)

    // Study Streak
    val studyStreak: Flow<StudyStreak?> = dao.getStudyStreakFlow()
    suspend fun getStudyStreakDirect(): StudyStreak? = dao.getStudyStreakDirect()
    suspend fun saveStudyStreak(streak: StudyStreak) = dao.insertStudyStreak(streak)
}
