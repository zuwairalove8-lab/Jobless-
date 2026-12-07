package com.careerpilot.career

import com.careerpilot.career.jobs.JobDraft
import com.careerpilot.core.database.ProfileEntity

data class ScoreResult(val total: Int, val breakdown: Map<String, Int>)

/**
 * Transparent, deterministic ranking aid. It never promises employability; it only
 * orders listings by how well they line up with the stored profile.
 *
 * Weights: skills 30, experience 20, education 10, location 15, salary 10, level 15.
 */
object JobScoring {

    private val SKILL_STOPWORDS = setOf(
        "and", "or", "with", "the", "a", "an", "of", "for", "to", "in", "on",
        "experience", "skills", "ability", "work", "team", "years"
    )

    fun score(profile: ProfileEntity?, job: JobDraft): ScoreResult {
        if (profile == null) {
            return ScoreResult(0, emptyMap())
        }
        val jobText = "${job.title} ${job.description} ${job.tags}".lowercase()

        val skills = tokens(profile.skills)
        val matchedSkills = skills.count { jobText.contains(it) }
        val skillScore = if (skills.isEmpty()) 0 else {
            (matchedSkills.toDouble() / skills.size * 30).toInt().coerceIn(0, 30)
        }

        val experienceTokens = tokens(profile.experience).take(24)
        val expMatched = experienceTokens.count { it.length > 3 && jobText.contains(it) }
        val experienceScore = if (experienceTokens.isEmpty()) 0 else {
            (expMatched.toDouble() / experienceTokens.size * 20 * 2).toInt().coerceIn(0, 20)
        }

        val educationScore = when {
            profile.education.isBlank() -> 0
            tokens(profile.education).any { it.length > 4 && jobText.contains(it) } -> 10
            jobText.contains("degree") || jobText.contains("bachelor") -> 6
            else -> 4
        }

        val preferredLocations = tokens(profile.preferredLocations)
        val locationText = job.location.lowercase()
        val locationScore = when {
            job.remote && profile.remotePreference.lowercase() in listOf("remote", "remote only", "fully remote") -> 15
            preferredLocations.isEmpty() -> 8
            preferredLocations.any { locationText.contains(it) } -> 15
            job.remote && profile.remotePreference.lowercase().contains("hybrid") -> 11
            job.remote -> 10
            else -> 3
        }

        val salaryScore = salaryScore(profile.salaryExpectation, job.salary)

        val levelScore = levelScore(profile, job)

        val total = skillScore + experienceScore + educationScore + locationScore + salaryScore + levelScore
        return ScoreResult(
            total = total.coerceIn(0, 100),
            breakdown = mapOf(
                "Skills" to skillScore,
                "Experience" to experienceScore,
                "Education" to educationScore,
                "Location" to locationScore,
                "Salary" to salaryScore,
                "Level" to levelScore
            )
        )
    }

    private fun salaryScore(expectation: String, salary: String?): Int {
        if (salary.isNullOrBlank()) return 6
        val expected = firstNumber(expectation)
        val offered = firstNumber(salary)
        if (expected == null || offered == null) return 7
        return when {
            offered >= expected -> 10
            offered >= expected * 0.85 -> 8
            offered >= expected * 0.70 -> 5
            else -> 2
        }
    }

    private fun levelScore(profile: ProfileEntity, job: JobDraft): Int {
        val title = job.title.lowercase()
        val years = Regex("(\\d{1,2})\\+?\\s*years?").find(profile.experience.lowercase())
            ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        return when {
            title.contains("intern") || title.contains("graduate") ->
                if (years <= 1) 15 else 8
            title.contains("junior") || title.contains("entry") ->
                if (years <= 2) 15 else 10
            title.contains("senior") || title.contains("lead") || title.contains("principal") ->
                if (years >= 5) 15 else 5
            title.contains("manager") || title.contains("head") ->
                if (years >= 6) 14 else 4
            else -> 11
        }
    }

    private fun tokens(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9+#.]+"))
            .map { it.trim('.', '#', '+') }
            .filter { it.length > 2 && it !in SKILL_STOPWORDS }
            .distinct()

    private fun firstNumber(text: String): Double? =
        Regex("\\d+(?:[.,]\\d+)?").find(text.replace(",", ""))?.value?.toDoubleOrNull()
}
