# Yarn Group Master API

Manages the groups yarns are filed under - Cotton, Jute, Wool and so on.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/yarn-groups` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

One field: `groupName`. It is **unique, ignoring case** - `cotton` and `Cotton` are the same
name - and it is saved trimmed, with runs of spaces collapsed to one.

This master exists to be pointed at. [YarnMasterAPIDOCS.md](YarnMasterAPIDOCS.md) chooses one by `uid`, and
a row that yarns are using **cannot be deleted** until they let go of it.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M63N061K3R3JEFE915VCGGDM` | GET by uid, PATCH, DELETE |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/yarn-groups` | Create |
| 2 | GET | `/api/v1/yarn-groups` | Get all |
| 3 | GET | `/api/v1/yarn-groups/{uid}` | Get one |
| 4 | PATCH | `/api/v1/yarn-groups/{uid}` | Rename |
| 5 | DELETE | `/api/v1/yarn-groups/{uid}` | Delete |

---

## Yarn group object (response)

```json
{
  "id": 1,
  "uid": "01M63N061K3R3JEFE915VCGGDM",
  "groupName": "Cotton",
  "createdDate": "2026-10-29T16:29:11.795774",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id, used in URLs |
| `groupName` | String | The name (unique, ignoring case) |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last renamed; `null` if never |

---

## 1. Create

```
POST /api/v1/yarn-groups
```

```json
{ "groupName": "Cotton" }
```

| Field | Required | Rules |
|---|---|---|
| `groupName` | Yes | Max 100 characters. Must start with a letter or digit. Unique, ignoring case |

**Success: `201 Created`** - returns the [Yarn group object](#yarn-group-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `groupName` missing or breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 409 | This name already exists | `Yarn group already exists with groupName: Cotton` |

---

## 2. Get all

```
GET /api/v1/yarn-groups
```

**Success: `200 OK`** - an array of [Yarn group objects](#yarn-group-object-response), or `[]` when none exist.

---

## 3. Get one

```
GET /api/v1/yarn-groups/01M63N061K3R3JEFE915VCGGDM
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | No yarn group with this uid | `Yarn group not found with uid: 01M63N061K3R3JEFE915VCGGDM` |

---

## 4. Rename

```
PATCH /api/v1/yarn-groups/01M63N061K3R3JEFE915VCGGDM
```

```json
{ "groupName": "Cotton Premium" }
```

Sending the same name changes nothing: no audit entry, and `lastModifiedDate` stays as it was.
Changing only the case of the name is allowed - it is still the same row.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | The name breaks its rules | `Validation failed` (details in `errors`) |
| 404 | No yarn group with this uid | `Yarn group not found with uid: 01M63N061K3R3JEFE915VCGGDM` |
| 409 | Another row already has this name | `Yarn group already exists with groupName: Cotton Premium` |

---

## 5. Delete

```
DELETE /api/v1/yarn-groups/01M63N061K3R3JEFE915VCGGDM
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Yarn group deleted successfully with uid: 01M63N061K3R3JEFE915VCGGDM",
  "timestamp": "2026-10-29T16:30:15.696441"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | Yarns are using it | `Cannot delete yarn group Cotton because yarns use it` |
| 404 | No yarn group with this uid | `Yarn group not found with uid: 01M63N061K3R3JEFE915VCGGDM` |

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL, for example `PUT` | `PUT method is not supported for this API` |
| 409 | The database rejected the save | `Request conflicts with existing data` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
