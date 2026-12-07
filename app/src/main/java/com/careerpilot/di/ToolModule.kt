package com.careerpilot.di

import com.careerpilot.ai.tools.AgentTool
import com.careerpilot.ai.tools.BrowserClickTool
import com.careerpilot.ai.tools.BrowserExtractTool
import com.careerpilot.ai.tools.BrowserFindFormTool
import com.careerpilot.ai.tools.BrowserOpenTool
import com.careerpilot.ai.tools.BrowserScreenshotTool
import com.careerpilot.ai.tools.BrowserScrollTool
import com.careerpilot.ai.tools.BrowserTypeTool
import com.careerpilot.ai.tools.BrowserWaitTool
import com.careerpilot.ai.tools.GenerateCoverLetterTool
import com.careerpilot.ai.tools.GenerateCvTool
import com.careerpilot.ai.tools.GetProfileTool
import com.careerpilot.ai.tools.ListJobsTool
import com.careerpilot.ai.tools.SaveJobTool
import com.careerpilot.ai.tools.SaveMemoryTool
import com.careerpilot.ai.tools.ScheduleWorkflowTool
import com.careerpilot.ai.tools.SearchJobsTool
import com.careerpilot.ai.tools.SearchMemoryTool
import com.careerpilot.ai.tools.TrackApplicationTool
import com.careerpilot.career.jobs.ArbeitnowSource
import com.careerpilot.career.jobs.JobSource
import com.careerpilot.career.jobs.RemoteOkSource
import com.careerpilot.career.jobs.RemotiveSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object ToolModule {

    @Provides
    @IntoSet
    fun browserOpen(tool: BrowserOpenTool): AgentTool = tool

    @Provides
    @IntoSet
    fun browserExtract(tool: BrowserExtractTool): AgentTool = tool

    @Provides
    @IntoSet
    fun browserClick(tool: BrowserClickTool): AgentTool = tool

    @Provides
    @IntoSet
    fun browserType(tool: BrowserTypeTool): AgentTool = tool

    @Provides
    @IntoSet
    fun browserScroll(tool: BrowserScrollTool): AgentTool = tool

    @Provides
    @IntoSet
    fun browserWait(tool: BrowserWaitTool): AgentTool = tool

    @Provides
    @IntoSet
    fun browserScreenshot(tool: BrowserScreenshotTool): AgentTool = tool

    @Provides
    @IntoSet
    fun browserFindForm(tool: BrowserFindFormTool): AgentTool = tool

    @Provides
    @IntoSet
    fun searchJobs(tool: SearchJobsTool): AgentTool = tool

    @Provides
    @IntoSet
    fun saveJob(tool: SaveJobTool): AgentTool = tool

    @Provides
    @IntoSet
    fun listJobs(tool: ListJobsTool): AgentTool = tool

    @Provides
    @IntoSet
    fun generateCv(tool: GenerateCvTool): AgentTool = tool

    @Provides
    @IntoSet
    fun generateCoverLetter(tool: GenerateCoverLetterTool): AgentTool = tool

    @Provides
    @IntoSet
    fun saveMemory(tool: SaveMemoryTool): AgentTool = tool

    @Provides
    @IntoSet
    fun searchMemory(tool: SearchMemoryTool): AgentTool = tool

    @Provides
    @IntoSet
    fun trackApplication(tool: TrackApplicationTool): AgentTool = tool

    @Provides
    @IntoSet
    fun scheduleWorkflow(tool: ScheduleWorkflowTool): AgentTool = tool

    @Provides
    @IntoSet
    fun getProfile(tool: GetProfileTool): AgentTool = tool
}

@Module
@InstallIn(SingletonComponent::class)
object SourceModule {

    @Provides
    @IntoSet
    fun remoteOkSource(http: OkHttpClient, json: Json): JobSource = RemoteOkSource(http, json)

    @Provides
    @IntoSet
    fun remotiveSource(http: OkHttpClient, json: Json): JobSource = RemotiveSource(http, json)

    @Provides
    @IntoSet
    fun arbeitnowSource(http: OkHttpClient, json: Json): JobSource = ArbeitnowSource(http, json)
}
