# Test Note: What Is and Isn't Covered

Run everything with `mvn test`. **87 tests, all passing.** The 13 original tests in `ReservationApiTest` and `TableApiTest` pass unedited.

## What the tests prove

| Test class | Runs | What it proves |
|---|---|---|
| `ReserveTableApiTest` | 24 | **Happy path:** 201, `Location`, body, `CONFIRMED`. **Every error path:** 404 unknown table; 409 taken (without naming who holds it); 422 party too large; 400 for each missing or invalid field, a time already passed (fixed clock), a value in the wrong format and a body that isn't JSON. Sittings clash only when they overlap, including across midnight. A cancelled booking frees its slot, and a legacy booking holds one. |
| `RetrySafetyApiTest` | 16 | **Retry safety over HTTP:** the same key twice gives one reservation, the same 201 and `Idempotent-Replayed: true`. The same request written differently is still a retry. A key reused with any field or the table changed gives 422. Another diner's key gives 409. A refused request isn't remembered, so it can succeed later. A late retry after cancellation doesn't book again. Missing and malformed keys give 400. |
| `ReservationServiceTest` | 6 | **Concurrency:** four diners race for one slot, 1,000 times over, and exactly one wins each time. Four copies of one request arrive together, 1,000 times over, and create one reservation. A PUT racing a DELETE never brings the booking back. Keys are remembered for exactly 24 h. An update keeps `status` and `createdAt`. |
| `TableAvailabilityApiTest` | 19 | Lists only free tables that fit, smallest first. Whatever it lists, reserve accepts, and whatever it leaves out, reserve refuses. 400 for each missing or unreadable parameter. `/api/tables/availability` doesn't fall through to `/api/tables/{id}`. |
| `ReservationHistoryApiTest` | 6 | Legacy POST, PUT and DELETE leave `CREATED`, `UPDATED` and `CANCELLED` events. Seeded bookings have a `SEED` event. A cancelled booking is gone from the legacy routes but keeps its history. Legacy response bodies have no new fields. |
| `DeprecationApiTest` | 2 | The legacy POST's 201 has `Deprecation`, `Sunset` and `Link` headers. The legacy GET and PUT have none. |
| `OpenApiSpecTest` | 1 | `docs/openapi.yaml` matches what the running code generates, so the contract can't drift silently. |
| `ReservationApiTest`, `TableApiTest` | 13 | The original contract, unchanged. |

**Checked by hand, outside the test suite:** every one of the 36 responses in `openapi.yaml` was triggered against the running app and matched on status, body fields and headers. Twenty identical requests sent at the same time to the running app gave twenty 201s and one reservation.

**Checked by breaking the code on purpose:** removing the lock, ignoring the key, leaving the table out of the fingerprint, letting cancelled bookings hold a slot, and letting the availability list show taken tables each made at least one test fail.

## What isn't covered, and why

| Gap | Why it's acceptable for now |
|---|---|
| **Restart.** Reservations, history and keys are in memory and lost on restart. Nothing tests persistence because there is none. | The lab keeps the existing in-memory design. Production needs a database (see the rationale, section 5). |
| **More than one instance.** The lock is a JVM lock; tests run in one JVM. | Correct for one instance only. Several instances need database constraints. |
| **Legacy routes can still double-book.** Tests confirm the legacy POST and PUT keep their contract, not that they refuse clashes. | Refusing would break the booking app. The route is deprecated instead. |
| **Deleting a table that has bookings** isn't under the reservation lock and isn't tested. It could leave a reservation pointing at a missing table. | Existing table behaviour, outside the feature. Worth fixing before the waitlist. |
| **After 24 h a key is forgotten.** Tested: a duplicate is still stopped by the slot check. Not stopped: if the booking was cancelled in between, a very late retry books it again. | No realistic client retries a day later. |
| **Framework errors** such as 405 (wrong verb) and 415 (wrong content type) aren't in the spec or the tests. | They come from Spring, not from this feature. |
| **Security.** No login; history shows names and phone numbers. Not tested. | The existing API has no login either. Listed for production. |
| **Load.** The concurrency tests prove correctness under contention, not speed. | One lock is ample for one restaurant's booking rate. |
