package com.example.data

import java.util.Locale

data class ParsedFlashcard(val question: String, val answer: String)
data class ParsedMCQ(val question: String, val correctAnswer: String, val options: List<String>)
data class SearchResult(val paragraphText: String, val paragraphIndex: Int, val score: Int)

object DocumentEngine {

    private val STOP_WORDS = setOf(
        "the", "and", "is", "of", "to", "in", "a", "that", "it", "for", "on", "with", "as", "at", "by", "an", "this", "from", "be", "or", "are", "which",
        "na", "ya", "wa", "kwa", "katika", "ni", "la", "za", "vya", "cha", "hivi", "hiyo", "huu", "hao", "sisi", "mimi", "yao", "wake", "yake", "kazi"
    )

    // 1. Keyword Extraction (TF-IDF inspired term-frequency ranking)
    fun extractKeywords(text: String, maxCount: Int = 10): List<String> {
        val words = text.lowercase(Locale.ROOT)
            .replace(Regex("[^a-zA-Z0-9-ãáâàéêíóôõúçññ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 3 && it !in STOP_WORDS }

        val frequencies = mutableMapOf<String, Int>()
        for (w in words) {
            frequencies[w] = (frequencies[w] ?: 0) + 1
        }

        return frequencies.entries
            .sortedByDescending { it.value }
            .take(maxCount)
            .map { it.key.replaceFirstChar { char -> if (char.isLowerCase()) char.titlecase(Locale.ROOT) else char.toString() } }
    }

    // 2. Extractive Summarization (First and Last sentence of each paragraph)
    fun generateSummary(text: String): String {
        val paragraphs = text.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (paragraphs.isEmpty()) return ""

        val summaryLines = mutableListOf<String>()
        for (par in paragraphs) {
            // Split paragraph into sentences
            val sentences = par.split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            if (sentences.isEmpty()) continue

            if (sentences.size == 1) {
                summaryLines.add(sentences.first())
            } else {
                summaryLines.add(sentences.first() + " ... " + sentences.last())
            }
        }
        return summaryLines.joinToString("\n\n")
    }

    // 3. Spaced Repetition / Rule-Based Definition Flashcard System
    // Match definitions like "X is defined as...", "X refers to...", "X means..."
    fun generateFlashcards(text: String): List<ParsedFlashcard> {
        val flashcards = mutableListOf<ParsedFlashcard>()
        val paragraphs = text.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Compile regexes for definition match
        val regexIsDefined = Regex("(\\b[A-Za-z0-9\\s\'-]{3,40}\\b)\\s+(?:is defined as|refers to|means|ni sawa na|maana yake ni)\\s+([^.]+)\\.", RegexOption.IGNORE_CASE)
        val regexSimpleIs = Regex("(\\b[A-Za-z0-9\\s\'-]{3,30}\\b)\\s+is\\s+([^.\\b]{10,200})\\.", RegexOption.IGNORE_CASE)

        for (par in paragraphs) {
            // Check defined as
            var matches = regexIsDefined.findAll(par)
            for (m in matches) {
                val subject = m.groupValues[1].trim()
                val definition = m.groupValues[2].trim()
                if (subject.isNotEmpty() && definition.isNotEmpty()) {
                    flashcards.add(
                        ParsedFlashcard(
                            question = "What is $subject?",
                            answer = "${subject.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }} is defined as: $definition."
                        )
                    )
                }
            }

            // Fallback checking simplest "is" if we don't have enough definition items
            if (flashcards.size < 5) {
                matches = regexSimpleIs.findAll(par)
                for (m in matches) {
                    val subject = m.groupValues[1].trim()
                    val definition = m.groupValues[2].trim()
                    if (subject.isNotEmpty() && !subject.lowercase().contains("it") && !subject.lowercase().contains("this")) {
                        flashcards.add(
                            ParsedFlashcard(
                                question = "Explain what $subject is.",
                                answer = "$subject is $definition."
                            )
                        )
                    }
                }
            }
        }

        // Add default card if list is completely empty
        if (flashcards.isEmpty()) {
            val keywords = extractKeywords(text, 2)
            if (keywords.isNotEmpty()) {
                val kw = keywords.first()
                flashcards.add(
                    ParsedFlashcard(
                        question = "What is the importance of $kw in this material?",
                        answer = "According to the uploaded material, $kw is a high-frequency concept discussed significantly in the content."
                    )
                )
            } else {
                flashcards.add(
                    ParsedFlashcard(
                        question = "What is the summary of this document?",
                        answer = "This document contains generic study material. Please write your own questions or notes to extend."
                    )
                )
            }
        }

        return flashcards.distinctBy { it.question }
    }

    // 4. MCQ Practice Question Generator
    // Takes a sentence with an extracted keyword, replaces keyword with _____, and finds distractors
    fun generateMCQs(text: String, keywords: List<String>): List<ParsedMCQ> {
        val mcqs = mutableListOf<ParsedMCQ>()
        val sentences = text.split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length > 40 && it.length < 250 }

        val keywordCandidates = keywords.map { it.lowercase(Locale.ROOT) }

        for (sentence in sentences) {
            for (kw in keywordCandidates) {
                val sentenceLower = sentence.lowercase(Locale.ROOT)
                // Ensure keyword exists in sentence as a separate word
                val kwPattern = Regex("\\b${kw}\\b")
                if (kwPattern.containsMatchIn(sentenceLower)) {
                    val blankedSentence = sentence.replace(Regex("\\b${kw}\\i", RegexOption.IGNORE_CASE), "__________")
                    
                    // Distractors: other keywords in the same document
                    val otherKeywords = keywords.filter { it.lowercase(Locale.ROOT) != kw }
                    if (otherKeywords.size >= 3) {
                        val shuffledDistractors = otherKeywords.shuffled().take(3)
                        val options = (shuffledDistractors + kw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() })
                            .map { it.trim() }
                            .shuffled()

                        mcqs.add(
                            ParsedMCQ(
                                question = blankedSentence,
                                correctAnswer = kw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() },
                                options = options
                            )
                        )
                        break // Move to next sentence to keep quiz diverse
                    }
                }
            }
            if (mcqs.size >= 10) break // limit to 10 MCQs
        }

        // If list is empty, generate generic MCQs
        if (mcqs.isEmpty()) {
            val kws = keywords.take(4)
            if (kws.size >= 2) {
                val correct = kws[0]
                val options = kws.shuffled()
                mcqs.add(
                    ParsedMCQ(
                        question = "Which of the following describes the core theme: '$correct'?",
                        correctAnswer = correct,
                        options = options
                    )
                )
            }
        }

        return mcqs
    }

    // 5. Key Points Extraction (Extract lists, bold points, high-impact short sentences)
    fun extractKeyPoints(text: String): List<String> {
        val lines = text.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val points = mutableListOf<String>()
        // Add typical list-based points
        for (line in lines) {
            if (line.startsWith("-") || line.startsWith("*") || line.startsWith("•") || Regex("^\\d+\\.\\s+").containsMatchIn(line)) {
                points.add(line.replace(Regex("^[-*•\\d+\\.]\\s*"), "").trim())
            }
        }

        // Add bolded text
        val boldRegex = Regex("\\*\\*(.*?)\\*\\*")
        boldRegex.findAll(text).forEach {
            val boldText = it.groupValues[1].trim()
            if (boldText.length in 5..80) {
                points.add(boldText)
            }
        }

        // If no bullet/bold points found, get top 4 longest high-scoring sentences
        if (points.isEmpty()) {
            val sentences = text.split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.length > 30 && it.length < 150 }
                .shuffled()
                .take(5)
            points.addAll(sentences)
        }

        return points.distinct().take(15)
    }

    // 6. Ask / Search Engine (returns best ranking paragraph matched with query)
    fun searchContext(text: String, query: String): SearchResult? {
        val cleanQuery = query.lowercase(Locale.ROOT).trim()
        if (cleanQuery.isEmpty()) return null

        val queryWords = cleanQuery.split(Regex("\\s+")).filter { it !in STOP_WORDS }
        if (queryWords.isEmpty()) return null

        val paragraphs = text.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var bestMatch: SearchResult? = null

        paragraphs.forEachIndexed { index, paragraph ->
            var score = 0
            val parLower = paragraph.lowercase(Locale.ROOT)
            for (word in queryWords) {
                if (parLower.contains(word)) {
                    score += 10
                    // Add extra points for consecutive words/exact sub-phrases
                    if (parLower.contains(cleanQuery)) {
                        score += 30
                    }
                }
            }

            if (score > 0 && (bestMatch == null || score > bestMatch!!.score)) {
                bestMatch = SearchResult(paragraphText = paragraph, paragraphIndex = index + 1, score = score)
            }
        }

        return bestMatch
    }
}
