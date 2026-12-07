package com.careerpilot.career.documents

import com.careerpilot.core.database.ProfileEntity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds documents purely from stored profile fields. Nothing is invented: missing
 * facts become an explicit "[add ...]" marker the user can fill in.
 */
@Singleton
class DocumentWriter @Inject constructor() {

    fun cv(profile: ProfileEntity, job: String?): String = buildString {
        appendLine(profile.fullName.ifBlank { "[add your name]" })
        val contact = listOf(profile.email, profile.phone, profile.location)
            .filter { it.isNotBlank() }
        if (contact.isNotEmpty()) appendLine(contact.joinToString(" · "))
        if (profile.links.isNotBlank()) appendLine(profile.links)
        appendLine()

        val headline = profile.headline.ifBlank { profile.preferredRoles }
        if (headline.isNotBlank()) {
            appendLine(headline)
            appendLine()
        }

        if (job != null && job.isNotBlank()) {
            appendLine("TARGET ROLE")
            appendLine(job.lines().first().take(160))
            appendLine()
        }

        appendLine("SUMMARY")
        appendLine(
            profile.summary.ifBlank {
                buildString {
                    append(profile.headline.ifBlank { "[add a one-line professional headline]" })
                    if (profile.skills.isNotBlank()) append(". Core skills: ${profile.skills.take(180)}.")
                    if (profile.experience.isNotBlank()) append(" Experience: ${profile.experience.take(180)}.")
                }
            }
        )
        appendLine()

        appendLine("SKILLS")
        appendLine(profile.skills.ifBlank { "[add skills, comma separated]" })
        appendLine()

        appendLine("EXPERIENCE")
        appendLine(profile.experience.ifBlank { "[add role, company, dates and 2-3 measurable achievements]" })
        appendLine()

        appendLine("EDUCATION")
        appendLine(profile.education.ifBlank { "[add degree, institution, year]" })
        appendLine()

        if (profile.projects.isNotBlank()) {
            appendLine("PROJECTS")
            appendLine(profile.projects)
            appendLine()
        }

        appendLine("---")
        appendLine("Generated locally by CareerPilot from your stored profile. Review before sending.")
    }

    fun coverLetter(profile: ProfileEntity, job: String): String = buildString {
        val firstLine = job.lines().firstOrNull()?.trim().orEmpty()
        val role = firstLine.ifBlank { "the advertised role" }
        val company = Regex("(?i)(?:at|@)\\s+([A-Za-z0-9&.\\- ]{2,40})")
            .find(job)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        appendLine(profile.fullName.ifBlank { "[your name]" })
        appendLine(listOf(profile.email, profile.phone).filter { it.isNotBlank() }.joinToString(" · "))
        appendLine()
        appendLine("Dear Hiring Team${if (company.isNotBlank()) " at $company" else ""},")
        appendLine()
        appendLine("I am applying for $role.")
        appendLine()
        if (profile.summary.isNotBlank()) {
            appendLine(profile.summary)
        } else if (profile.headline.isNotBlank()) {
            appendLine("I work as ${profile.headline}.")
        } else {
            appendLine("[add two sentences about your background]")
        }
        appendLine()
        if (profile.skills.isNotBlank()) {
            appendLine(
                "My strongest skills are ${profile.skills.take(220)}, which map directly to the " +
                    "requirements described in the posting."
            )
            appendLine()
        }
        if (profile.experience.isNotBlank()) {
            appendLine("Most relevant experience: ${profile.experience.take(320)}")
            appendLine()
        }
        if (profile.projects.isNotBlank()) {
            appendLine("Relevant project work: ${profile.projects.take(220)}")
            appendLine()
        }
        appendLine(
            "I would welcome the chance to discuss how I can contribute. Thank you for your time."
        )
        appendLine()
        appendLine("Sincerely,")
        appendLine(profile.fullName.ifBlank { "[your name]" })
    }
}
