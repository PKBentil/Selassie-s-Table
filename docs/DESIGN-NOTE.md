# Design Check-In: Reserve-a-Table (rev. 4)

*The design, written before any code. The feature: a diner picks a table, a date and time, and a party size, and the API books it once and only once. Revision 2 took in the reviewer's feedback (section 9). Revision 3 records the details the build settled, and revision 4 the changes after the hygiene check (both in section 10). The reasons behind the main choices are in [DESIGN-RATIONALE.md](DESIGN-RATIONALE.md).*

## 1. Resource model

| Resource | What it is | Notes |
|---|---|---|
| `DiningTable` | Existing, unchanged | Seats and area. |
| `Reservation` | Existing, **extended** | Gains `status`, `createdAt` and `updatedAt`. Rows are never physically removed. Every rebuild of the immutable object (`save`, `update`) **carries `status` and `createdAt` across**. A PUT can never reset them. |
| `ReservationEvent` | **New**, append-only | `CREATED`, `UPDATED` or `CANCELLED`. Each event holds a full snapshot, a timestamp, a `source` (`RESERVE_API`, `LEGACY_API` or `SEED`) and the idempotency key if there was one. Events are never edited or deleted. |
| `IdempotencyRecord` | **New**, internal | `key → (fingerprint, reservation id, stored 201 response)`. Kept for 24 h. Never exposed as a resource. |

**Status and slots.** `ReservationStatus` has `CONFIRMED` and `CANCELLED`, and a method `holdsSlot()`. Today only `CONFIRMED` holds a slot. A slot is one table on one date, starting at a time and lasting a 2-hour sitting (configurable). **The clash check counts only reservations whose status `holdsSlot()`.** A cancelled booking frees its slot at once.

**Seed data.** At startup, each of the two seeded reservations gets a `CREATED` event with `source = SEED`. Their history is never empty.

## 2. Endpoints

| Verb + URI | Purpose | Success |
|---|---|---|
| `POST /api/tables/{tableId}/reservations` | **New.** Reserve a table. Requires the `Idempotency-Key` header, a UUID. | **201**, `Location: /api/reservations/{id}` |
| `GET /api/reservations/{id}/history` | **New.** Full event trail, including for cancelled bookings | **200** |
| `GET /api/tables/availability?date=&time=&partySize=` | **New**, the improvement (section 7) | **200** |

**Request body** (`ReserveTableRequest`):

| Field | Rules |
|---|---|
| `date` | `@NotNull` |
| `time` | `@NotNull` |
| `partySize` | `@Min(1) @Max(20)` |
| `guestName` | `@NotBlank @Size(max=100)` |
| `phone` | `@NotNull @Pattern`: 7 to 15 digits, an optional leading `+`, single spaces or hyphens between groups. Stored with the separators removed. |

**Checking that the booking is in the future.** `@FutureOrPresent` on `date` alone would accept a time earlier today. So the service combines date and time into one moment and compares it with the current time from an **injected `Clock`**. The clock uses the restaurant's time zone (`restaurant.time-zone`, default `Africa/Accra`). A time in the past gives **400** with a field-level entry. Tests fix the clock, so they never depend on the real date.

**Response** (`ReservationDetailsResponse`): the same fields as `ReservationResponse`, plus `status` and `createdAt`. Entities never leave the service layer.

## 3. Status codes (new route)

| Code | When | `code` in the error body |
|---|---|---|
| **201** | Booked, or a replay of an earlier successful request | — |
| **400** | Validation failure (field-level `fields`), a time in the past, or a missing or malformed `Idempotency-Key` | `VALIDATION_FAILED`, `IDEMPOTENCY_KEY_REQUIRED` (missing), `IDEMPOTENCY_KEY_INVALID` (not a UUID) |
| **404** | `tableId` does not exist | `TABLE_NOT_FOUND` |
| **409** | Table already held for an overlapping sitting | `TABLE_ALREADY_BOOKED` |
| **422** | Party larger than the table's seats | `PARTY_TOO_LARGE` |
| **422** | Same key reused with a different request | `IDEMPOTENCY_KEY_REUSED` |

Every error uses the existing `ApiError` shape. The only change is one new `code` field, which is additive. A 409 gives the slot that clashed, never another guest's name or phone.

## 4. Exactly what happens when the same request arrives twice

**Locks.** This is an in-memory, single-instance app. `ReservationService` uses **one write lock** for every reservation write, legacy routes included. A booking through the new route runs inside `IdempotencyStore.runOnce`, a `synchronized` method, in this order:

1. Look up the key (store lock).
2. Validate the booking and run the clash check (write lock, taken inside the store lock).
3. Save the reservation and write the event (still under the write lock).
4. Store the key (store lock).

The locks are always taken in that order, so they can't deadlock.

A per-table lock or a database constraint is the path for scaling out. It isn't needed yet.

**The fingerprint** is a SHA-256 hash of the **`tableId` from the URI** plus the normalised body: `date`, `time`, `partySize`, `guestName` with spaces trimmed, and `phone`. If the same key and body are sent to a different table, the fingerprints differ, so the result is 422, not a replay of the first booking.

**Only successes are stored.** A key is stored only when the outcome is a **201**. A 4xx is never stored: on a retry it is **worked out again from scratch**. So a retry that comes in after a clashing booking was cancelled can succeed, and never replays an out-of-date 409.

| Case | Result |
|---|---|
| First request with key `K` | All checks pass. Save, write a `CREATED` event, store `K`. **201**. |
| Retry with `K` and the same fingerprint (the client never saw the first reply) | No new reservation. Returns the stored **201** again: same `Location`, same body, plus `Idempotent-Replayed: true`. |
| Retry with `K` **while the first request is still running** | It waits on the lock, then finds `K` stored and gets the replayed **201**. There is no "in progress" error: with one lock that situation can't happen. |
| `K` with a different fingerprint | **422 `IDEMPOTENCY_KEY_REUSED`** |
| `K` whose first attempt got a 409 or 422 | Worked out again as if new (nothing was stored) |
| Different key, same table and sitting (another diner) | **409 `TABLE_ALREADY_BOOKED`** |

**Why both a key and a slot check?** A slot check alone can't tell my own retry from someone else's booking. Both would get 409, and a diner whose first request succeeded would be told it failed. The key identifies the **attempt**, and the slot check protects the **table**.

## 5. Existing endpoints: same contract, safer inside

The paths, request and response bodies and status codes stay **exactly** as they are, and all 13 existing tests stay green. Inside, legacy writes now go through the same service code:

- **`POST /api/reservations`**
  - Takes the same lock, so it can't race the new clash check.
  - Writes a `CREATED` event with `source = LEGACY_API`.
  - Does **not** refuse a clashing booking, because that would change its contract. The known cost is that the old route can still double-book until the app migrates.
  - Is **deprecated**. Its 201 responses gain the headers `Deprecation`, `Sunset: Wed, 30 Jun 2027 23:59:59 GMT` and `Link: </api/tables/3/reservations>; rel="successor-version"` (filled in with the `tableId` from the request), and OpenAPI marks it `deprecated`.
  - Adding headers is additive, so current clients keep working.
- **`PUT /api/reservations/{id}`**
  - Takes the same lock and writes an `UPDATED` event.
  - Keeps `status` and `createdAt`.
  - Like legacy `POST`, does not refuse a clashing slot.
  - **Returns 404 on a cancelled reservation**, which matches `GET`.
  - It has no successor yet, so it isn't deprecated.
- **`DELETE /api/reservations/{id}`**
  - Still returns 204, and a later `GET` still returns 404.
  - Inside, the status becomes `CANCELLED` and a `CANCELLED` event is written. A second `DELETE` returns 404.
- **`GET /api/reservations`** (with or without `?date=`) leaves out cancelled bookings, so the list looks the same as today.

**Why `GET /{id}` returns 404 while `/{id}/history` returns 200, on purpose:** `GET /api/reservations/{id}` represents the **live booking**, and the existing contract says a cancelled booking is gone. `/history` is the **audit record**, and it keeps working after cancellation so a dispute can be reconstructed. History returns 404 only for an id that never existed.

## 6. Ready for the waitlist

- **`holdsSlot()` is the extension point.** The waitlist adds `WAITLISTED` (doesn't hold the slot) and `OFFERED` (holds it while the offer is open). Setting `holdsSlot()` for each new status is all the clash check needs. The URIs and the reserve contract don't change.
- **Availability is decided in one service method,** which the waitlist reuses to ask "has this slot freed up?"
- **A `CANCELLED` event is the trigger** to offer the slot to the next diner in the queue.
- **Idempotency is a reusable component,** so `POST /api/waitlist-entries` is retry-safe from the start.

## 7. The improvement: `GET /api/tables/availability`

- **What it does.** It returns the tables that are **free and big enough** for a date, time and party size. It applies the same `holdsSlot()` and capacity rules as booking.
- **Why it matters to the business.** Today the app can only find out a table is taken by trying to book it and failing. A diner on a busy night can hit several 409s in a row, and that's the moment they give up and book elsewhere. Showing only bookable tables turns "try and fail" into "pick from what's free". Diners give up less often, the API gets fewer failed writes, and staff get a quick view of what's still free tonight.
- **It's advisory.** Another diner can take the table between "available" and "book", so the booking can still return 409. The OpenAPI description says so.
- **Smallest suitable table first.** The list is sorted by seats, so a party of two is offered a two-seater before a six-seater, and big tables stay free for big parties.
- **Route clash.** `/api/tables/availability` shares a prefix with `/api/tables/{id}`. Spring prefers the literal path, and a test pins this down.

## 8. How I will prove it

- **Concurrency:** two threads book the same table and sitting with **different keys**. The result is exactly one 201 and one 409.
- **Retry:** the **same key sent twice** gives one reservation. Both replies are 201 with the same `Location`, and the second has `Idempotent-Replayed: true`.
- **Key reuse:** the same key with a different body, or with a different `tableId`, gives 422 and no new reservation.
- **Stale errors:** a key that got a 409 succeeds after the clashing booking is cancelled.
- **Errors:** 400 (fields, a time in the past using a fixed clock, missing key), 404 (unknown table), 409, and 422 (party too large).
- **History:** history after a legacy POST, PUT and DELETE shows `CREATED`, `UPDATED` and `CANCELLED`. Seeded bookings have a `SEED` event. After cancellation, the list leaves the booking out, `GET /{id}` returns 404 and `/history` returns 200.
- **Legacy contract:** `PUT` on a cancelled booking returns 404, and the deprecation headers are present on legacy `POST`.
- **Routing:** `GET /api/tables/availability` doesn't fall through to `/{id}`.
- **Existing tests:** all 13 stay green, untouched.

## 9. Changes after review

| # | Change |
|---|---|
| 1 | Removed `409 REQUEST_IN_PROGRESS`. One lock means a retry mid-request waits and gets the replay. |
| 2 | Legacy writes take the lock and write events. `POST` gets `Deprecation`, `Sunset` and `Link` headers. |
| 3 | `status` and `createdAt` are carried through on every rebuild. The seeded bookings get `SEED` events. `PUT` on a cancelled booking returns 404. |
| 4 | Only a 201 is stored per key. A 4xx is worked out again on retry. |
| 5 | The fingerprint includes `tableId` from the URI. |
| 6 | The clash check counts only statuses where `holdsSlot()` is true, which is the waitlist extension point. |
| 7 | The future-time check uses date and time together with an injected `Clock`. The availability endpoint is described as advisory and has a business case, a routing test is planned, the history/GET difference is explained, and the proof list is added. |

## 10. Settled during the build

| Point | What was decided |
|---|---|
| Key format | `Idempotency-Key` must be a full UUID (36 characters, with hyphens). A missing or blank key is 400 `IDEMPOTENCY_KEY_REQUIRED`; anything else that isn't a UUID is 400 `IDEMPOTENCY_KEY_INVALID`. |
| Key lifetime | 24 h (`restaurant.idempotency-key-lifetime`), counted from the first success. |
| Deprecation headers | Only on the legacy `POST`'s **201**. Error responses are unchanged. |
| Unreadable input | A body, header or path value that can't be read (for example `"partySize": "four"` or `/history` with id `abc`) gives 400 with the field named, **on the new routes only**. The legacy routes keep Spring Boot's default error body, as before. |
| Availability order | Smallest suitable table first (section 7). |
| Contract file | The generated spec is checked in as `docs/openapi.yaml`, and a test fails if it drifts from the code. |
| Key handling enforced | The key look-up, the booking and remembering the result are one `synchronized` method, `IdempotencyStore.runOnce`. A caller can no longer split them. The booking itself still takes the service's write lock inside it, always in that order. |
| Canonical values | On the new route the guest name is stored trimmed and the phone without separators, so `024 400-0111` and `0244000111` are the same number in lists, history and the fingerprint. The legacy routes still store both exactly as sent. |
| Unexpected errors | Anything no handler expected is logged with its stack trace and answered **500 `INTERNAL_ERROR`** in the `ApiError` shape, without the exception's message. Spring's own answers (404, 405, 415, the legacy 400) are unchanged. |
| Seed data | Tables, bookings and their `SEED` events are loaded by one component, `SeedData`, before the server accepts requests. The repositories start empty. |
