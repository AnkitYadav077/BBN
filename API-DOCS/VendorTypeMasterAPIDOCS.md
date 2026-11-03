# Vendor Type Master API

What kind of thing a vendor supplies - yarn, dyeing, transport, packing, and so on. One field, so
the list can be added to without a release.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/vendor-types` - running it locally, the host is `http://localhost:8080` instead
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

Vendors point at these: see [VendorMasterAPIDOCS.md](VendorMasterAPIDOCS.md).

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/vendor-types` | Create one |
| 2 | GET | `/api/v1/vendor-types` | All of them |
| 3 | GET | `/api/v1/vendor-types/{uid}` | One |
| 4 | PATCH | `/api/v1/vendor-types/{uid}` | Rename one |
| 5 | DELETE | `/api/v1/vendor-types/{uid}` | Delete one |

## The name

**No two types can share a name**, ignoring case and extra spaces. `Yarn`, `yarn` and
`  Yarn  ` are all the same name, and the second one is refused with `409`.

The name is saved trimmed and with runs of spaces collapsed - `  raw   material ` is stored as
`raw material` - but the case is kept exactly as typed.

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

---

## 1. Create a vendor type

```
POST /api/v1/vendor-types
```

```json
{ "vendorTypeName": "Dyeing" }
```

| Field | Required | Rules |
|---|---|---|
| `vendorTypeName` | Yes | 1 to 100 characters. Must start with a letter or digit, and may contain letters, digits, spaces and `& ( ) . / ' % -` |

**Success: `201 Created`**

```json
{
  "id": 1,
  "uid": "01M6863DZ2PPWRP53DJ3S9YPX8",
  "vendorTypeName": "Dyeing",
  "createdDate": "2026-11-03T14:33:58",
  "lastModifiedDate": null
}
```

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | Missing, too long, or has characters that are not allowed | `Validation failed` with the field in `errors` |
| 409 | A type with that name already exists | `Vendor type already exists with vendorTypeName: Dyeing` |

---

## 2-3. Read them

```
GET /api/v1/vendor-types
GET /api/v1/vendor-types/{uid}
```

Section 2 returns an array in the shape above, `[]` when there are none. Section 3 returns one, or
`404`.

---

## 4. Rename a vendor type

```
PATCH /api/v1/vendor-types/01M6863DZ2PPWRP53DJ3S9YPX8
```

```json
{ "vendorTypeName": "Dyeing & Finishing" }
```

Same rules as section 1. Changing only the case of the existing name is allowed - it is still the
same row, so it does not clash with itself. Sending the name it already has changes nothing and
writes no audit entry.

**Errors**

| Status | When | `message` |
|---|---|---|
| 404 | No type with this uid | `Vendor type not found with uid: NOPE123` |
| 409 | Another type already has that name | `Vendor type already exists with vendorTypeName: Dyeing` |

---

## 5. Delete a vendor type

```
DELETE /api/v1/vendor-types/01M6863DZ2PPWRP53DJ3S9YPX8
```

**A type in use cannot be deleted.** If any vendor is filed under it, the call is refused and
nothing changes:

```
Cannot delete vendor type Dyeing because vendors use it
```

Move those vendors to another type first, or leave the type where it is.

```json
{
  "status": 200,
  "message": "Vendor type deleted successfully with uid: 01M6863DZ2PPWRP53DJ3S9YPX8"
}
```

---

## Common errors (all APIs)

| Status | When | `message` |
|---|---|---|
| 401 | Token missing, invalid or expired | `Authentication token is missing` / `Invalid or expired token` |
| 403 | Logged in as a role other than `SUPER_ADMIN` or `ADMIN` | `You do not have permission to access this API` |
| 404 | Wrong URL, for example a typo in the path | `No API found for path: /api/v1/...` |
| 405 | Wrong HTTP method for the URL | `PUT method is not supported for this API` |
| 500 | Unexpected server error. Details are written to the server log, not returned | `Something went wrong` |

Errors use the same format as the other APIs: `status`, `message`, `errors` and `timestamp` (see [UserMasterAPIDOCS.md](UserMasterAPIDOCS.md#error-response-format)).
