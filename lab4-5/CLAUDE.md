# Progr3ss (lab4-5) – Claude instructions

## HARD RULE: never run the app
- Never start, connect to or target the Android emulator or a device (`emulator`, `adb`, `avdmanager`, `installDebug`, `connectedAndroidTest`, `connectedCheck`). It crashes the user's laptop. `.claude/settings.json` denies these commands too.
- Verify only with Gradle on the machine: `./gradlew assembleDebug`, `lintDebug`, `testDebugUnitTest`.
- Docker for the backend is allowed (`docker start progress---habit-tracker-backend-1`, API on `http://localhost:8080`, Swagger at `/api`).

## Model routing (subagents in `.claude/agents/`)
The main session (Opus) orchestrates: talks to the user, decides, and hands work out.

| Work | Agent | Model |
|------|-------|-------|
| Reading/summarising code, layouts, docs, backend source, Swagger | `reader` | Haiku |
| Writing/changing code for a decided, well-scoped task | `coder` | Sonnet 5.5 |
| Architecture, implementation plans, root-cause debugging, final review | `thinker` | Opus |

- Give each subagent a self-contained prompt: exact files, endpoints, field names, expected result.
- Run independent `reader`/`coder` tasks in parallel; tasks that edit the same file (e.g. `nav_graph.xml`, `strings.xml`, `ApiService.kt`) run one after another.
- After coders finish, the main session runs `./gradlew assembleDebug` and, for larger features, asks `thinker` to review against `app/docs/project_specification.pdf` and the backend source.

## Project conventions
- Kotlin, Fragments + XML + ViewBinding, Navigation Component (`res/navigation/nav_graph.xml`), ViewModel + LiveData, Retrofit + kotlinx.serialization, package `com.example.progr3ssapp`.
- UI text and code comments in Hungarian; strings in `res/values/strings.xml`.
- Requirements: `app/docs/project_specification.pdf` (+ slides `app/docs/Progr3ss.pptx.pdf`). Items marked "Optional" are out of scope.
- Backend source: `../lab1/Progress---habit-tracker` (NestJS). Trust its DTOs over the PDF when they differ.
- Code map / FAQ: `PROJECT_GUIDE.md`.
