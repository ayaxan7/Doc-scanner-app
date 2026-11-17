# Scan App

Android document scanner built with Kotlin and Jetpack Compose. Scan paper documents with the device camera, crop and enhance pages, run on-device OCR, organize scans into folders, and get AI-powered document analysis (title, summary, key points, hashtags) through Azure OpenAI.

## What this app does

- **Scan** documents with the camera (CameraX), with auto page detection, manual crop, rotate, flip, and filters.
- **Import** images and supported files (PDF, DOCX, XLS/DOC) from the device.
- **Organize** scans into folders; search documents by title and content tags.
- **Analyze** documents with AI: Azure OpenAI reads OCR text (or page images when OCR fails) and returns a structured `DocumentAnalysis` — a specific title, 5–6 sentence summary, key points, and hashtags.
- **Edit** documents: add text or drawn signatures, rotate/flip pages, apply filters, merge/split/compress/convert files.
- **Export** documents to PDF and share via Android share sheet.
- **Persist** everything locally with Room (documents, pages, folders, analysis results).

## Tech stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3
- **Architecture:** Layered (presentation → domain → data), Hilt dependency injection, Coroutines + Flow, unidirectional UI state (ViewModel + UiState)
- **Camera:** AndroidX Camera (camera-core, camera2, camera-lifecycle, camera-view)
- **OCR:** Google ML Kit Text Recognition
- **AI:** Azure OpenAI Chat Completions (Retrofit + Gson), structured outputs (`json_schema`) with plain-JSON fallback; API version `2024-10-21`
- **Database:** Room (entities, DAOs, migrations)
- **Image loading:** Coil
- **Networking:** OkHttp + Retrofit
- **File formats:** Apache POI (DOCX/DOC), AndroidX ExifInterface
- **Build:** Gradle Kotlin DSL, KSP (Room, Hilt), AGP, compileSdk 37 / minSdk 26

## Project structure (`app/src/main/java/com/chirag/scanapp`)

```
core/            AppResult, AppError, dispatchers, UI text constants
data/
  ai/            Azure OpenAI service, config, request factory, response parser, analyzer impl
  local/         Room database, DAO, document entity
domain/
  model/         Document, DocumentAnalysis, AnalysisInput, Folder, DocumentType, Quad, etc.
  repository/    Repository interfaces (DocumentRepository, DocumentAnalyzer, OcrEngine, ...)
  usecase/       Use cases (scan session, process capture, analyse document, search, export PDF, ...)
presentation/
  common/        Shared components (bottom nav, document cards, AI smart tags banner)
  document/      Document viewer/editor (signatures, filters, rotate, flip, segmented tabs)
  folders/       Folders list and folder detail screens
  home/          Home screen, tool grid, import
  profile/       Profile screen
  scanner/       Camera screen, crop screen, camera controller, pending pages holder
  search/        Search screen
  theme/         Compose theme (color, type, shape)
```

## AI document analysis (key context)

The AI integration lives in `data/ai/` and is wired through the `DocumentAnalyzer` domain interface (`domain/repository/DocumentAnalyzer.kt`).

- `AzureOpenAiConfig` reads `AZURE_OPENAI_API_KEY`, `AZURE_OPENAI_ENDPOINT`, and `AZURE_OPENAI_DEPLOYMENT` from `local.properties` (gitignored — never commit real credentials).
- `AzureOpenAiService` is a Retrofit interface hitting `deployments/{deployment}/chat/completions`.
- `ChatRequestFactory` builds the chat payload (OCR-text path or vision/image path), toggling `response_format` between structured outputs and plain JSON on retry.
- `AzureOpenAiDocumentAnalyzer` sends the request, handles schema rejection by retrying in JSON mode, and parses the reply with `AnalysisResponseParser` into a `DocumentAnalysis`.
- System prompt (in `AzureOpenAiConfig.SYSTEM_PROMPT`): the model must reply with JSON only, matching the `document_analysis` schema (`title`, `summary`, `keyPoints[6]`, `hashtags[4]`), never invent details, and avoid generic titles like "Scanned Document".

## Configuration

Create `app/local.properties` (it is gitignored):

```
AZURE_OPENAI_API_KEY=your-azure-openai-key
AZURE_OPENAI_ENDPOINT=https://<resource>.openai.azure.com/
AZURE_OPENAI_DEPLOYMENT=<your-deployment-name>
```

If any value is blank, AI analysis is simply disabled (no crash).

## Build

```bash
./gradlew assembleDebug        # debug build
./gradlew test                 # unit tests (JUnit, Robolectric, Turbine, MockWebServer)
./gradlew connectedAndroidTest # instrumented tests
```

Tests use JUnit 5, Robolectric, Turbine (Flow testing), OkHttp MockWebServer, Room in-memory testing, Compose UI tests, and `org.json` for AI response parsing.

## Requirements

- Android Studio (Giraffe or newer recommended)
- JDK 17
- Android SDK compileSdk 37

## License

Private project — no license specified.

---

### Context for AI assistants

If you paste this README into a model conversation, you have enough context to work on this codebase without re-explaining the project: it is an Android document-scanner app (`com.chirag.scanapp`) with camera scanning, OCR, folder organization, document editing, PDF export, and Azure OpenAI-powered AI document analysis. Key integration files: `data/ai/AzureOpenAiDocumentAnalyzer.kt`, `data/ai/AzureOpenAiService.kt`, `data/ai/AzureOpenAiConfig.kt`, `domain/repository/DocumentAnalyzer.kt`, `domain/model/DocumentAnalysis.kt`. Credentials go in gitignored `app/local.properties`.
