# Design Check-In: Reserve-a-Table

*One page for the reviewer, written before any code. The feature: a diner picks a table, a date and time, and a party size, and the API books it once and only once.*

## 1. Resource model

| Resource | What it is | Notes |
|---|---|---|
| `DiningTable` | Existing, unchanged | Seats and area. |
| `Reservation` | Existing, **extended** | Gains `status` (`CONFIRMED`, `CANCELLED`) and `createdAt`. Rows are never physically removed. |
| `ReservationEvent` | **New**, append-only | One row per change: `CREATED`, `UPDATED`, `CANCELLED`. Each row holds a full snapshot, a timestamp and the idempotency key. Rows are never edited or deleted. This is how a disputed booking gets reconstructed. |
| `IdempotencyRecord` | **New**, internal | `key → (request fingerprint, reservation id, original response)`. Kept for 24 h. Never exposed as a resource. |

A **slot** is one table on one date, starting at a given time and lasting a fixed sitting length (**2 h**, configurable). Two reservations clash when their sittings on the same table overlap.

## 2. New endpoints

| Verb + URI | Purpose | Success |
|---|---|---|
| `POST /api/tables/{tableId}/reservations` | Reserve a table. Requires the `Idempotency-Key` header. | **201 Created**, `Location: /api/reservations/{id}` |
| `GET /api/reservations/{id}/history` | Full event trail, including for cancelled bookings | **200 OK** |
| `GET /api/tables/availability?date=&time=&partySize=` | *Improvement:* tables that are free and big enough for this party | **200 OK** |

Why the table sits in the URI: "a diner picks a table" means the reservation is created *under* that table. A sub-resource expresses that directly, and the canonical URI of the result stays `/api/reservations/{id}`.

Request body (`ReserveTableRequest`):

```json
{ "date": "2026-12-24", "time": "19:30", "partySize": 3, "guestName": "Yaa Boateng", "phone": "0209988776" }
```

| Field | Rules |
|---|---|
| `date` | `@NotNull @FutureOrPresent` |
| `time` | `@NotNull` |
| `partySize` | `@Min(1) @Max(20)` |
| `guestName` | `@NotBlank @Size(max=100)` |
| `phone` | `@NotBlank @Pattern` |

The response is `ReservationResponse` plus `status` and `createdAt`. Entities never leave the service layer.

## 3. Status codes

| Code | When | `code` in the error body |
|---|---|---|
| **201** | Booked. A **replay of the same request** also returns 201. | — |
| **400** | Bean Validation failure (with field-level `fields` map), or `Idempotency-Key` missing or malformed | `VALIDATION_FAILED`, `IDEMPOTENCY_KEY_REQUIRED` |
| **404** | `tableId` does not exist | `TABLE_NOT_FOUND` |
| **409** | Table already booked for an overlapping sitting | `TABLE_ALREADY_BOOKED` |
| **409** | Same key still being processed (concurrent retry) | `REQUEST_IN_PROGRESS` |
| **422** | Party larger than the table's seats | `PARTY_TOO_LARGE` |
| **422** | Same key reused with a **different** body | `IDEMPOTENCY_KEY_REUSED` |

Every error uses the existing `ApiError` shape. The only change is one **new** `code` field, which is additive, so current clients are unaffected. The 409 body gives the slot that clashed but **no other guest's name or phone**.

## 4. Exactly what happens when the same request arrives twice

The client generates a UUID once per *booking attempt* and resends it on every retry.

1. **First request, key `K`:**
   - Inside one service-level critical section:
     - Validate the request.
     - Check the table exists and that capacity is enough.
     - Check for a slot clash.
   - Save the reservation, write a `CREATED` event, and store `K → (fingerprint, id, response)`.
   - Return **201**.
2. **Retry with `K` and the same body** (the client timed out and never saw step 1): **no new reservation is created**. The stored response comes back again: **201**, the same `Location`, the same body, plus the header `Idempotent-Replayed: true`. The client gets exactly the answer it missed.
3. **`K` again with a different body:** **422 `IDEMPOTENCY_KEY_REUSED`**. This is a client bug, and we refuse to guess which body was meant.
4. **`K` while step 1 is still running:** **409 `REQUEST_IN_PROGRESS`**. The client retries shortly afterwards and lands in step 2.
5. **A different key, same table and slot** (a genuinely different diner): **409 `TABLE_ALREADY_BOOKED`**.

All of this lives in `ReservationService` (backed by a small `IdempotencyStore`), never in the controller.

**Why a key and not just "same table + time = duplicate":** a natural-key check alone cannot tell *my retry* from *someone else's booking*. Both would return 409, so the diner whose first request actually succeeded would be told they failed. The key identifies the *attempt*, and the slot check protects the *table*. We need both.

## 5. Existing endpoints: untouched

- All ten existing routes keep their paths, request and response shapes, and status codes. All 13 existing tests stay green.
- `DELETE /api/reservations/{id}` still returns 204, and a later `GET` still returns 404, as the tests require. Internally the row is marked `CANCELLED` and a `CANCELLED` event is written, so **history is no longer lost**.
- Legacy `POST /api/reservations` keeps today's behaviour and is marked `deprecated` in OpenAPI. It points clients to the new route (see the open questions).

## 6. Ready for the waitlist

- `status` is the extension point. The waitlist later adds `WAITLISTED → OFFERED → CONFIRMED`, with no change to the URIs or the reserve contract.
- Slot availability is decided in **one** service method. The waitlist reuses it to ask "has this slot freed up?"
- `CANCELLED` events are the trigger for offering the table to the next diner in the queue.
- The idempotency mechanism is a reusable component. `POST /api/waitlist-entries` gets retry safety for free.
- The 409 `TABLE_ALREADY_BOOKED` body can later carry a link to join the waitlist. That is an additive change.

## 7. Open questions for the reviewer

1. Should the **legacy `POST`/`PUT`** also refuse clashing slots with a 409? My lean is to leave them exactly as they are and deprecate them, as the brief asks. The cost is that the double-booking hole stays open on the old route until the app migrates.
2. Is a **2-hour sitting** the right clash rule, or should only an exact time match count?
3. Is **24 h** long enough to keep idempotency keys?
