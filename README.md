# CareerPilot AI

An Android-first autonomous career and productivity assistant. Native Kotlin + Jetpack Compose,
a modular multi-agent AI engine, a built-in WebView browser that the agent can drive, local-first
storage and an APK built by GitHub Actions.

## What is in this repository

| Area | Implementation |
| --- | --- |
| UI | Jetpack Compose, Material 3, dark palette, five workspaces + settings |
| Architecture | MVVM, unidirectional data flow, Hilt DI, coroutines/Flow |
| AI providers | Groq, OpenRouter, custom OpenAI-compatible endpoint (one common interface) |
| Agent engine | Orchestrator + 6 specialist agents, planner, tool registry, permission gate |
| Browser | Android WebView, DOM/accessibility extraction via injected JS, no JS bridge |
| Storage | Room (conversations, jobs, applications, documents, workflows, profile, FTS4 memory) |
| Settings | DataStore; API keys in Keystore-backed EncryptedSharedPreferences |
| Background work | WorkManager periodic tick + resumable workflow engine + notifications |
| CI | `.github/workflows/android-build.yml`, signed release workflow |

## Architecture

```
UI (Compose) → ViewModel → Orchestrator
                              ├── Planner (model JSON plan → heuristic fallback)
                              ├── Specialist agents: research, career, browser,
                              │   automation, memory, scheduler
                              ├── Tool registry (18 tools, permission checked)
                              │   └── Browser engine · Job sources · Documents · DB
                              └── Provider router (Groq · OpenRouter · custom)
```

Every model-proposed tool call is resolved against the local registry. Tools marked
`REQUIRES_APPROVAL` (typing into pages, tracking applications, scheduling flows) suspend the
loop and surface an approval dialog. Web page content is always treated as data.

### Project layout

The Gradle module is intentionally a single `:app` with package-level separation rather than a
dozen micro-modules; this keeps CI build time and memory low on a 2 GB phone while preserving the
boundaries from the blueprint:

```
com.careerpilot
├── ai/            orchestrator, agents, providers, routing, prompts, tools
├── browser/       controller, injected DOM scripts
├── career/        job sources, scoring, document writer
├── workflow/      engine, scheduler, worker, notifications
├── core/          models, database, preferences, security
├── ui/            theme, components, screens
└── di/            Hilt modules
```

## Build locally

Requires JDK 17+ and the Android SDK (platform 34).

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Getting the APK from GitHub Actions

1. Push to `main`.
2. Open **Actions → CareerPilot Android CI → latest successful run**.
3. Download the `CareerPilot-Android-APK` artifact and install the APK.

For a signed release, add these repository secrets and run the release workflow (or push a `v*` tag):

```
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

Never commit a keystore, password or API key.

## First run

1. **Settings → Providers**: paste a Groq or OpenRouter key (or configure a custom endpoint) and tap **Test**.
2. **Memory → Edit**: fill in your real name, skills, experience and preferences. The agent is
   instructed never to invent facts about you.
3. **Jobs**: run a search — listings come from public feeds (Remote OK, Remotive, Arbeitnow),
   are de-duplicated and scored against your profile.
4. **Chat**: ask for a CV, a cover letter, a browser task or a recurring sweep.

## Limits worth knowing

- Android cannot keep a live WebView automation running after the OS kills the process.
  Browser workflows resume when the app is reopened; background API work continues via WorkManager.
- Periodic WorkManager runs are best-effort with a 15 minute floor, not exact alarms.
- Job feeds are public APIs; nothing bypasses logins, CAPTCHAs or anti-bot protections.
- The match score is a ranking aid, not a prediction of employment.

## Roadmap

Phase 1 (done): foundation, navigation, database, CI.
Phase 2 (done): provider abstraction, streaming, tool calling, orchestrator, agents.
Phase 3 (done): WebView browser, DOM tools, browser agent.
Phase 4 (done): profile, discovery, matching, CV/cover letter generation, application tracking.
Phase 5 (done): workflow engine, WorkManager, reminders, local memory.
Phase 6: on-device profiling, APK size reduction, instrumented tests on low-end hardware.
