package com.careerpilot.career

import com.careerpilot.career.jobs.JobDraft
import com.careerpilot.core.database.ProfileEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JobScoringTest {

    private val profile = ProfileEntity(
        fullName = "Ada",
        email = "ada@example.com",
        location = "Berlin",
        headline = "Android developer",
        skills = "kotlin, android, compose, rest apis",
        experience = "3 years building android apps with kotlin",
        education = "BSc computer science",
        preferredRoles = "android developer",
        preferredLocations = "berlin",
        salaryExpectation = "60000",
        employmentType = "full-time",
        remotePreference = "remote"
    )

    private fun draft(
        title: String,
        description: String,
        location: String = "Remote",
        remote: Boolean = true,
        salary: String? = "65000"
    ) = JobDraft(
        title = title,
        company = "Example",
        location = location,
        remote = remote,
        salary = salary,
        url = "https://example.com/${title.hashCode()}",
        description = description,
        source = "test"
    )

    @Test
    fun `strong match outscores unrelated listing`() {
        val strong = JobScoring.score(
            profile,
            draft(
                title = "Junior Android Developer",
                description = "Kotlin, Android and Compose. 3 years experience. BSc computer science."
            )
        )
        val weak = JobScoring.score(
            profile,
            draft(
                title = "Senior Accountant",
                description = "Payroll, tax filings, audit preparation.",
                location = "Onsite Berlin",
                remote = false,
                salary = "38000"
            )
        )
        assertTrue(
            "expected ${strong.total} > ${weak.total}",
            strong.total > weak.total
        )
    }

    @Test
    fun `score is bounded and always reports every criterion`() {
        val result = JobScoring.score(
            profile,
            draft(title = "Android Developer", description = "kotlin android compose bsc 3 years")
        )
        assertTrue(result.total in 0..100)
        assertEquals(6, result.breakdown.size)
        assertEquals(
            result.total,
            result.breakdown.values.sum()
        )
    }

    @Test
    fun `empty profile yields zero score`() {
        val result = JobScoring.score(null, draft("Any", "Any"))
        assertEquals(0, result.total)
    }
}
