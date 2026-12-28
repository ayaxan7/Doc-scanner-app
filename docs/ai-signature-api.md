# AI Signature Comparison API

Base URL: `https://api.kagzio.in`

Verified against the local backend source at `/Users/ayaan/development/Kagzio-backend`. Response values and comparison text below are illustrative, not captured production responses.

## Process

1. Upload 2–4 signature images to create a comparison job.
2. Use the returned job ID to poll until the status is `done` or `failed`.
3. Display the comparison from `result.data`.

| Method | Endpoint | Purpose |
| --- | --- | --- |
| POST | `/api/jobs/ai-signature` | Start signature comparison |
| GET | `/api/jobs/:id?wait=20` | Retrieve progress or the completed comparison |

Notification endpoints are not required for this process. The comparison returns structured analysis, not a generated PDF or downloadable image.

## Authentication and headers

- Signed-in requests use the `sf_at` access-token cookie. Replace `YOUR_ACCESS_TOKEN` in the examples with a valid session token.
- POST requests require `X-Requested-With: XMLHttpRequest`. Omitting it returns `403 CSRF_HEADER`.
- Job routes also support anonymous visitors, subject to usage limits. For anonymous requests, preserve the server-issued visitor cookie with a cURL cookie jar (`-b cookies.txt -c cookies.txt`) across submission and polling.
- Retrieve a job with the same authenticated user or visitor identity that owns it.
- Browser headers such as `sec-ch-ua` and `User-Agent` are unnecessary. Do not manually set the multipart boundary.

## 1. Submit signatures

**POST `/api/jobs/ai-signature`**

Content type: `multipart/form-data`.

| Field | Type | Requirement |
| --- | --- | --- |
| `files` | Repeated file part | 2–4 actual images; JPG, JPEG, PNG or WEBP |
| `options` | JSON string | Optional; use `{}` for default behavior |
| `options.language` | String | Optional supported language name, such as `English` |

### Request

```bash
curl 'https://api.kagzio.in/api/jobs/ai-signature' \
  --cookie 'sf_at=YOUR_ACCESS_TOKEN' \
  -H 'X-Requested-With: XMLHttpRequest' \
  -F 'files=@/absolute/path/signature1.jpeg' \
  -F 'files=@/absolute/path/signature2.jpeg' \
  -F 'options={"language":"English"}'
```

To omit the language preference, use `-F 'options={}'`. Supported language names are English, Hindi, Marathi, Gujarati, Punjabi, Bengali, Assamese, Odia, Tamil, Telugu, Kannada, Malayalam, Urdu, Nepali, Spanish, French, German, Arabic, Portuguese, Russian, Japanese and Chinese.

The `@` syntax uploads file bytes. A browser-copied multipart body containing filenames but no image bytes is not a valid replacement.

### Queued response — HTTP 202

Core fields are shown below. The actual response also includes an account/configuration-dependent `usage` object, omitted here.

```json
{
  "id": "9bfd8cf9-4ca7-426a-a874-9bc0bb21b306",
  "status": "queued",
  "lane": "ai"
}
```

### Cached response — HTTP 200

When an existing completed result for this owner can be reused, the core fields are:

```json
{
  "id": "9bfd8cf9-4ca7-426a-a874-9bc0bb21b306",
  "status": "done",
  "cached": true
}
```

This response also includes `usage`. Fetch the job by ID to obtain the comparison itself, including when submission returns `done`.

## 2. Poll status and retrieve the result

**GET `/api/jobs/:id?wait=20`**

```bash
curl 'https://api.kagzio.in/api/jobs/9bfd8cf9-4ca7-426a-a874-9bc0bb21b306?wait=20' \
  --cookie 'sf_at=YOUR_ACCESS_TOKEN'
```

`wait=20` waits for a job event or up to 20 seconds before returning the current state. The maximum wait is 25 seconds. Omitting `wait` returns the current state immediately. Repeat while the status is `queued` or `active`; stop on `done` or `failed`.

### Processing response — HTTP 200

```json
{
  "id": "9bfd8cf9-4ca7-426a-a874-9bc0bb21b306",
  "tool": "ai-signature",
  "status": "active",
  "progress": {
    "pct": 55,
    "stage": "analyzing"
  },
  "result": null,
  "error": null,
  "expiresAt": "2026-12-29T12:00:00.000Z"
}
```

The signature workflow reports `reading` at 10% and `analyzing` at 55%. These are stage updates, not continuously measured percentages. Progress may include additional queue fields or be `null`.

### Completed response — HTTP 200

```json
{
  "id": "9bfd8cf9-4ca7-426a-a874-9bc0bb21b306",
  "tool": "ai-signature",
  "status": "done",
  "progress": null,
  "result": {
    "files": [],
    "data": {
      "title": "Signature comparison",
      "summary": "The signatures share some visual features but differ in spacing and flourishes. This is a visual comparison, not forensic verification or proof of authenticity.",
      "sections": [
        {
          "heading": "Similarities",
          "items": ["Both signatures have a rightward slant."]
        },
        {
          "heading": "Differences",
          "items": ["The second signature has a longer ending flourish."]
        }
      ],
      "tables": [
        {
          "title": "Visual features",
          "columns": ["Feature", "Signature 1", "Signature 2"],
          "rows": [
            ["Slant", "Rightward", "Rightward"],
            ["Spacing", "Compact", "Wider"],
            ["Flourish", "Short", "Longer"]
          ]
        }
      ],
      "truncated": false
    }
  },
  "error": null,
  "expiresAt": "2026-12-29T12:00:00.000Z"
}
```

Render `title`, `summary`, `sections`, and `tables` from `result.data`. Section headings, table contents, and the number of columns vary with the input and generated analysis; do not hardcode the sample text or a two-image table layout. The backend requests comparison of slant, proportions, stroke shape, spacing and flourishes. It does not provide an identity verdict or a guaranteed authenticity/match score.

### Failed job response — HTTP 200

A successful status lookup can report a failed job:

```json
{
  "id": "9bfd8cf9-4ca7-426a-a874-9bc0bb21b306",
  "tool": "ai-signature",
  "status": "failed",
  "progress": null,
  "result": null,
  "error": {
    "code": "AI_BAD_OUTPUT",
    "message": "The AI service returned an unexpected response."
  },
  "expiresAt": "2026-12-29T12:00:00.000Z"
}
```

## Request errors

| HTTP status | Error code | Meaning |
| --- | --- | --- |
| 400 | `NO_FILES` | No files uploaded |
| 400 | `TOO_FEW_FILES` | Fewer than two files |
| 400 | `TOO_MANY_FILES` | More than four files |
| 400 | `EMPTY_FILE` | Uploaded file has no bytes |
| 400 | `VALIDATION_ERROR` | Invalid options or unsupported language value |
| 401 | `TOKEN_EXPIRED` | Access token needs refreshing |
| 403 | `CSRF_HEADER` | Required POST header is missing |
| 404 | `JOB_NOT_FOUND` | Job unavailable, expired, or inaccessible to this identity |
| 415 | `UNSUPPORTED_TYPE` | Unsupported format or invalid image contents |
| 503 | `AI_UNAVAILABLE` | AI service is not configured/available |
| 503 | `QUEUE_UNAVAILABLE` | Job could not be queued |

Usage limits and rate limits can also reject requests. Handle the returned status and error message rather than assuming every failure is an AI processing error.

## Backend references

- Routes: `src/routes/jobs.routes.js`
- Submission/status handlers: `src/controllers/jobs.controller.js`
- Submission validation and public result format: `src/services/jobs.service.js`
- Signature workflow, options and result schema: `src/tools/aiWorkflows.js`
- Supported languages: `src/processors/ai.js`
- Required POST header: `src/middleware/security.js`
