# Audit Log API

Shows what was changed in the master data, who changed it and when.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/audit-logs` - running it locally, the host is `http://localhost:8080` instead
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

Every create, update and delete on User, Role, Department and Buyer writes one entry. Entries are **read only**: there is no API to edit or delete them.

**What each action records**

| Action | `changes` |
|---|---|
| `CREATE` | Empty. The record is new, so there is nothing to compare against |
| `UPDATE` | One entry per field that actually changed, with its old and new value |
| `DELETE` | Empty. `entityName` says which record was deleted |

An update that changes nothing (sending the same values again) writes no entry at all.

**`status`**

| Status | Meaning |
|---|---|
| `DONE` | The change was applied |
| `PENDING` | Waiting for an admin to approve the change |

**Every entry written today is `DONE`.** `PENDING` is reserved for the approval flow that is not built yet, where an update or a delete will wait until an admin accepts it. The field and its filter already exist so nothing has to change here when that arrives.

A change that fails writes no entry at all: the log entry is saved in the same transaction as the change, so if the change is rolled back the entry goes with it. The log therefore only ever shows what really happened.

**Who made the change**

The user's uid, name and login id are stored as plain text, not as a link to the user record. So the log still shows who did it after that user is renamed or deleted, and it shows the name **as it was at the time**.

`performedByUid`, `performedByName` and `performedByLoginId` are `null` for the default super admin and the `SUPER_ADMIN` / `ADMIN` roles created at startup, because nobody was logged in yet.

**Passwords**

A password change is recorded as a change to the field `password` with both values shown as `********`. Password values are never stored in the log.

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | GET | `/api/v1/audit-logs` | Get the change history, newest first |

---

## Audit entry (response)

```json
{
  "uid": "01M3585220WWEC40H6THJZCRXW",
  "entityType": "User",
  "entityUid": "01M35851WE4JY4XV9ETD6582SG",
  "entityName": "Rahul Sharma",
  "action": "UPDATE",
  "status": "DONE",
  "changes": [
    {
      "field": "email",
      "oldValue": "rahul@old.com",
      "newValue": "rahul@new.com"
    },
    {
      "field": "department",
      "oldValue": "Cutting",
      "newValue": "Sewing"
    }
  ],
  "performedByUid": "01K5B8Z3Q4M7X9V2N6T8R1C0DE",
  "performedByName": "Super Admin",
  "performedByLoginId": "superadmin",
  "performedAt": "2026-09-23T00:35:47.328100"
}
```

| Field | Type | Description |
|---|---|---|
| `uid` | String | Unique id of this log entry |
| `entityType` | String | Which master was changed: `User`, `Role`, `Department` or `Buyer` |
| `entityUid` | String | `uid` of the changed record |
| `entityName` | String / null | Readable name of the record: username, role name, department name or buyer name |
| `action` | String | `CREATE`, `UPDATE` or `DELETE` |
| `status` | String | `DONE` today; `PENDING` once the approval flow exists (see above) |
| `changes` | Array | Empty for `CREATE` and `DELETE`; one entry per changed field for `UPDATE` |
| `changes[].field` | String | Name of the field that changed |
| `changes[].oldValue` | String / null | Value before the change; `null` if the field was empty |
| `changes[].newValue` | String / null | Value after the change |
| `performedByUid` | String / null | `uid` of the user who made the change; `null` for startup changes |
| `performedByName` | String / null | That user's name at the time of the change |
| `performedByLoginId` | String / null | That user's login id at the time of the change |
| `performedAt` | DateTime | When the change was made |

Values longer than 500 characters are cut to 500.

---

## 1. Get the change history

Returns entries newest first. Every filter is optional; leaving one out means "any value". Filters combine with AND.

**Request**

```
GET /api/v1/audit-logs
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `entityType` | String | any | `User`, `Role`, `Department` or `Buyer`. Case does not matter |
| `entityUid` | String | any | Show only the history of one record |
| `action` | String | any | `CREATE`, `UPDATE` or `DELETE`. Case does not matter |
| `status` | String | any | `DONE` or `PENDING`. Case does not matter. Everything is `DONE` until the approval flow exists |
| `performedByUid` | String | any | Show only what one user changed |
| `from` | DateTime | any | Only entries at or after this time, e.g. `2026-09-01T00:00:00` |
| `to` | DateTime | any | Only entries at or before this time |
| `limit` | Number | `100` | How many entries to return, 1 to 500 |

**Examples**

```
GET /api/v1/audit-logs
GET /api/v1/audit-logs?entityType=User&limit=20
GET /api/v1/audit-logs?entityUid=01K5B90A7F3K2P8W4Y6H1J9MNB
GET /api/v1/audit-logs?action=DELETE
GET /api/v1/audit-logs?status=DONE
GET /api/v1/audit-logs?performedByUid=01K5B8Z3Q4M7X9V2N6T8R1C0DE
GET /api/v1/audit-logs?from=2026-09-01T00:00:00&to=2026-09-30T23:59:59
```

**Success: `200 OK`**

An array of [audit entries](#audit-entry-response), newest first. Returns `[]` when nothing matches.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `action` is not `CREATE`, `UPDATE` or `DELETE` | `action must be one of CREATE, UPDATE, DELETE` |
| 400 | `status` is not `PENDING` or `DONE` | `status must be one of PENDING, DONE` |
| 400 | `limit` is below 1 or above 500 | `Validation failed` (details in `errors`) |
| 400 | `from` or `to` is not a date-time like `2026-09-01T00:00:00` | `Validation failed` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `POST` | `POST method is not supported for this API` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
