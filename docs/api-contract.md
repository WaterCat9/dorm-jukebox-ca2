# REST API contract draft

Status: Awaiting agreement from all three members in Issue [#2](https://github.com/WaterCat9/dorm-jukebox-ca2/issues/2). The paths, fields, status codes, and error schema remain draft until that confirmation is recorded.

## Shared models

Song request status:

```text
PENDING
PLAYING
PLAYED
REMOVED
```

Error response:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Song title must not be blank",
  "details": {
    "field": "songTitle"
  }
}
```

`details` is optional. `message` supports development and diagnostics, while the CLI uses `code` to select the user-facing message.

## Create a song request

```http
POST /api/requests
Content-Type: application/json
```

```json
{
  "nickname": "Lin",
  "songTitle": "Sunny Day"
}
```

Success:

```http
201 Created
```

```json
{
  "id": "req-001",
  "nickname": "Lin",
  "songTitle": "Sunny Day",
  "status": "PENDING",
  "requestOrder": 1,
  "createdAt": "2026-12-07T10:30:00Z"
}
```

Constraints:

- `nickname` is required after trimming and must not exceed 30 characters
- `songTitle` is required after trimming and must not exceed 100 characters
- The service generates `requestOrder` in the range `1..9999`
- The service generates `id`; clients must not submit it

## Cancel a song request

```http
DELETE /api/requests/{id}
```

Only a request in `PENDING` state may be cancelled.

```http
204 No Content
```

Failure conditions:

- Request not found: `404 REQUEST_NOT_FOUND`
- Already playing or cancelled: `409 INVALID_STATE_TRANSITION`

## View the queue

Implemented by B and confirmed in Issue #8.

```http
GET /api/queue
```

The response lists `PENDING` songs from the next song to the final song. A query must not change rotation state.

## Advance to the next song

Implemented by B and confirmed in Issue #8.

```http
POST /api/queue/next
```

An empty queue returns `409 QUEUE_EMPTY`. A successful transition atomically updates the current song, played status, and rotation progress.

## Error codes

| HTTP status | Code | Scenario |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is absent, blank, or beyond its limit |
| 404 | `REQUEST_NOT_FOUND` | The request ID does not exist |
| 409 | `INVALID_STATE_TRANSITION` | The client attempts to cancel a played or cancelled request |
| 409 | `QUEUE_EMPTY` | No song is available to play |
| 503 | `SERVICE_UNAVAILABLE` | The client cannot connect to the service |
