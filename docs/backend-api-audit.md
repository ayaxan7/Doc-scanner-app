# Backend / Android contract audit — 11 December 2026

Compared local backend `dev` with pre-merge commit `85f65ec`, and Android Retrofit declarations and callers. No deployment or remote fetch performed for this audit.

| Endpoint | Backend change | Android status |
| --- | --- | --- |
| GET /api/billing/plans | Database plans: UUID id, name, price (paise), durationDays, billingCycle, features, tool restrictions, dailyJobs/dailyMinutes | Integrated; new and legacy field mappings, validated plans, dynamic features and limit display |
| POST /api/billing/orders | Accepts planId UUID or plan slug, exactly one; response uses planId | Integrated; UUID sent as planId, legacy slug retained |
| POST /api/billing/verify | Returns ok, premium, planId, planName | Integrated; response fields mapped; refreshes subscription after verification |
| GET /api/billing/me | Adds active plans array; retains premium, plan, currentPeriodEnd | Integrated for aggregate status; active-plan breakdown not displayed |
| GET /api/usage?tool=... | Tool-specific access; premium no longer implies unlimited tools/usage; plan limits, reset and usage metadata | Integrated; tool sent before entry, denial dialog distinguishes plan exhaustion and excluded tools |
| POST /api/usage/consume | Charges applicable plan daily usage or free allowance; PLAN_LIMIT_REACHED errors | Integrated at completion; backend error message shown on failure |
| POST /api/usage/completed | New idempotent authenticated completion report | Integrated through JobStatsWorker with account binding and retries |
| GET /api/notifications | New paginated in-app inbox | Not integrated; Android has no inbox screen |
| POST /api/notifications/read | New mark-read operation | Not integrated |
| GET /api/notifications/stream | New authenticated SSE stream | Not integrated; not device push notifications |
| GET/POST /api/admin/plans; GET/PATCH/DELETE /api/admin/plans/:id; PATCH /api/admin/plans/:id/visibility | New plan administration | Admin-only; intentionally absent from consumer Android app |
| GET/POST /api/admin/notifications; DELETE /api/admin/notifications/:id | New notification administration | Admin-only; intentionally absent from consumer Android app |
| POST /api/admin/subscriptions | Grants by planId or slug | Admin-only; not an Android purchase endpoint |

## Unchanged integrated contracts

- POST /api/auth/otp/request and /otp/verify, POST /api/auth/refresh and /logout, GET /api/auth/me. OTP resend uses cooldownSec and Retry-After.
- GET /api/sync/manifest, PUT/GET /api/sync/blobs/:hash, PUT/DELETE /api/sync/:kind/:syncId.

## Other backend routes not used by Android

Public config and server OCR language/capability routes, server jobs/sharing, logout-all, admin settings/users/stats/queues, and payment webhooks. Document processing remains local. Webhooks are provider-to-server operations, not app calls.

## Remaining boundaries

- Notifications are a new feature rather than a compatibility repair; inbox/read/live-stream UI remains unimplemented.
- Usage prechecks are not reservations: another device or a time-window expiry can cause completion consumption to be rejected; Android shows the server error. No claim of offline tamper-proof enforcement.
- Subscription copy now describes the actual one-time Razorpay order flow, rather than incorrectly promising automatic renewal or unlimited access for every plan.
