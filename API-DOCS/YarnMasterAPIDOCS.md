# Yarn Master API

Manages yarns. A yarn is a name and a colour; the same yarn in another colour is a row of its own.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/yarns` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body -> raw -> **JSON**, not Text)
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

## How it works

Every field is **required**. Together they are what makes a row unique, so leaving one out would
produce rows nobody could tell apart.

The links below are chosen by **`uid`, never by name**, and each must already exist:

| Field | Comes from | Required |
|---|---|---|
| `colourUid` | [ColourMasterAPIDOCS.md](ColourMasterAPIDOCS.md) - `GET /api/v1/colours` | Yes |

Responses give both the **name and the uid** for each of them, so a list can be shown without a
second call.

### What counts as a duplicate

Unlike the simpler masters, **the name on its own may repeat**. What cannot repeat is the whole
combination of `yarnName + colour`:

```
Cotton 2/20 + Ivory                        OK
Cotton 2/20 + Indigo                       OK   <- same yarnName, something else differs
Cotton 2/20 + Ivory                        409  <- exactly the same combination
```

Case is ignored, so `cotton 2/20` and `Cotton 2/20` are the same name. The error names every field
involved, not just the name:

```
Yarn already exists with yarnName + colour: Cotton 2/20 / Ivory
```

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)),
filed under the whole combination so one row can be told from another.

## Identifiers

| Field | Type | Example | Used by |
|---|---|---|---|
| `id` | Number | `1` | Internal database id (not used in any URL) |
| `uid` | String (ULID, 26 chars) | `01M63APG8FGCJEBAK0QJ30093J` | GET by uid, PATCH, DELETE |

## Endpoints

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/yarns` | Create |
| 2 | GET | `/api/v1/yarns` | Get all |
| 3 | GET | `/api/v1/yarns/{uid}` | Get one |
| 4 | PATCH | `/api/v1/yarns/{uid}` | Update |
| 5 | DELETE | `/api/v1/yarns/{uid}` | Delete |

---

## Yarn object (response)

```json
{
  "id": 1,
  "uid": "01M63APG8FGCJEBAK0QJ30093J",
  "yarnName": "Cotton 2/20",
  "colour": "Ivory",
  "colourUid": "01M5VHYPD41W6H6JNBWX2EA059",
  "createdDate": "2026-10-29T13:28:52.458758",
  "lastModifiedDate": null
}
```

| Field | Type | Description |
|---|---|---|
| `id` | Number | Database id |
| `uid` | String | Unique public id, used in URLs |
| `yarnName` | String | Yarn name |
| `colour` / `colourUid` | String | Name and uid of the colour |
| `createdDate` | DateTime | When it was created |
| `lastModifiedDate` | DateTime / null | When it was last updated; `null` if never updated |

---

## 1. Create

**Request**

```
POST /api/v1/yarns
```

```json
{
  "yarnName": "Cotton 2/20",
  "colourUid": "01M5VHYPD41W6H6JNBWX2EA059"
}
```

| Field | Required | Rules |
|---|---|---|
| `yarnName` | Yes | Max 150 characters |
| `colourUid` | Yes | `uid` of an existing colour; `404` if it does not exist |

**Success: `201 Created`** - returns the [Yarn object](#yarn-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A required field is missing, or a value breaks its rules | `Validation failed` (details in `errors`) |
| 400 | Invalid JSON | `Malformed request body` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | One of the uids does not exist | `Colour not found with uid: NOPE123` |
| 409 | This exact combination already exists | `Yarn already exists with yarnName + colour: Cotton 2/20 / Ivory` |

---

## 2. Get all

**Request**

```
GET /api/v1/yarns
```

**Success: `200 OK`** - an array of [Yarn objects](#yarn-object-response), or `[]` when none exist.

There is no filter or paging yet: every row comes back.

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |

---

## 3. Get one

**Request**

```
GET /api/v1/yarns/01M63APG8FGCJEBAK0QJ30093J
```

**Success: `200 OK`** - returns the [Yarn object](#yarn-object-response).

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No yarn with this uid | `Yarn not found with uid: 01M63APG8FGCJEBAK0QJ30093J` |

---

## 4. Update

Send only the fields you want to change. A field left out, or **sent as `null`, stays as it is** -
this API cannot clear a value or unlink a master.

The duplicate check runs on how the row will look **after** the change, so an edit that would
collide with another row is refused.

**Request**

```
PATCH /api/v1/yarns/01M63APG8FGCJEBAK0QJ30093J
```

```json
{
  "colourUid": "01M5VHYPD41W6H6JNBWX2EA059"
}
```

| Field | Required | Rules |
|---|---|---|
| every field | No | Same rules as create |

**Success: `200 OK`** - returns the updated [Yarn object](#yarn-object-response).

Sending values that are all the same as the current ones changes nothing: no audit entry is
written and `lastModifiedDate` stays as it was.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value breaks its rules | `Validation failed` (details in `errors`) |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No yarn with this uid | `Yarn not found with uid: 01M63APG8FGCJEBAK0QJ30093J` |
| 404 | One of the uids you sent does not exist | `Colour not found with uid: NOPE123` |
| 409 | The change would make it a copy of another row | `Yarn already exists with yarnName + colour: Cotton 2/20 / Ivory` |

---

## 5. Delete

Permanently deletes the row. Nothing points at yarns yet, so there is no dependency check.

**Request**

```
DELETE /api/v1/yarns/01M63APG8FGCJEBAK0QJ30093J
```

**Success: `200 OK`**

```json
{
  "status": 200,
  "message": "Yarn deleted successfully with uid: 01M63APG8FGCJEBAK0QJ30093J",
  "timestamp": "2026-10-29T13:30:15.696441"
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | No yarn with this uid | `Yarn not found with uid: 01M63APG8FGCJEBAK0QJ30093J` |

---

## A note on deleting the masters this points at

A colour that a yarn uses **cannot be deleted** until the
yarn is gone. Trying gives `400`:

```
Cannot delete colour Ivory because yarns use it
```

The same holds for every master listed in [How it works](#how-it-works).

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
