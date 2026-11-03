# Vendor Master API

Who material is bought from: the supplier's name and code, what they supply, where they are, who
to speak to, and where to pay them.

- **Base URL:** `https://erp-production-2e6f.up.railway.app/api/v1/vendors` - running it locally, the host is `http://localhost:8080` instead
- **Authentication:** Required. Send `Authorization: Bearer <token>` on every request. Get the token from `POST /public/v1/auth/login` (see [AuthAPIDOCS.md](AuthAPIDOCS.md)).
- **Who can use it:** Only a logged-in `SUPER_ADMIN` or `ADMIN`. Every other role gets `403`.

| # | Method | Path | Purpose |
|---|---|---|---|
| 1 | POST | `/api/v1/vendors` | Create one |
| 2 | GET | `/api/v1/vendors` | All of them |
| 3 | GET | `/api/v1/vendors/active` | The ones still in use |
| 4 | GET | `/api/v1/vendors/inactive` | The ones switched off |
| 5 | GET | `/api/v1/vendors/{uid}` | One |
| 6 | PATCH | `/api/v1/vendors/{uid}` | Change one |
| 7 | DELETE | `/api/v1/vendors/{uid}` | Delete one |

## Two things to know first

### Every field is optional

A vendor is usually started as a name and filled in as the paperwork arrives, so **nothing is
required** - not even the name. `POST` with `{}` will create a vendor.

What is checked is the **shape** of a value, not whether it is there. A pin code has to be six
digits *if* one is given; an email has to look like an email *if* one is given. Leave it out and
nothing is checked.

### Four fields cannot be repeated

The four that identify a supplier - **`code`, `supplierName`, `gstNumber` and `panNumber`** -
are each unique on their own, ignoring case. A second vendor repeating any one of them is refused
with `409`, and the message names the one that clashed.

**An empty value never clashes.** Two vendors with no GST number yet are two different vendors,
not the same one twice, so both save. The check only applies to a value that was actually given.

```
vendor A: code "V-01", no GST        ->  saves
vendor B: code "V-02", no GST        ->  saves, the empty GST does not clash
vendor C: code "v-01"                ->  409, the code is A's, ignoring case
```

Every create, update and delete is written to the audit log (see [AuditLogAPIDOCS.md](AuditLogAPIDOCS.md)).

---

## 1. Create a vendor

**Request**

```
POST /api/v1/vendors
```

```json
{
  "supplierName": "Acme Yarns",
  "code": "V-001",
  "vendorTypeUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "supplierLocality": "OUTSIDE",
  "gstNumber": "09AAACH7409R1ZZ",
  "panNumber": "AAACH7409R",
  "status": true,
  "addressLine1": "Plot 14, Industrial Area",
  "addressLine2": "Phase II",
  "city": "Panipat",
  "pinCode": "132103",
  "state": "Haryana",
  "contactPerson": "R. Sharma",
  "mobile": "+91 98765 43210",
  "email": "sales@acmeyarns.in",
  "ifsc": "HDFC0001234",
  "accountNo": "50100123456789",
  "bankName": "HDFC Bank",
  "branch": "Panipat Main",
  "paymentTermsDays": 30
}
```

| Field | Type | Rules |
|---|---|---|
| `supplierName` | String | Up to 150 characters. **Unique**, ignoring case |
| `code` | String | Up to 50 characters. **Unique**, ignoring case |
| `vendorTypeUid` | String | `uid` of an existing vendor type (see [VendorTypeMasterAPIDOCS.md](VendorTypeMasterAPIDOCS.md)); `404` if it does not exist |
| `supplierLocality` | String | `IN_HOUSE` or `OUTSIDE`, in any case. Anything else is a `400` |
| `gstNumber` | String | Up to 50 characters. **Unique**, ignoring case. Saved upper case |
| `panNumber` | String | Up to 20 characters. **Unique**, ignoring case. Saved upper case |
| `status` | Boolean | Defaults to `true` when not sent |
| `addressLine1` / `addressLine2` | String | Up to 500 characters each |
| `city` / `state` | String | Up to 100 characters each |
| `pinCode` | String | **Exactly 6 digits** when given |
| `contactPerson` | String | Up to 100 characters |
| `mobile` | String | 6 to 20 characters: digits, spaces, `+` and `-`, starting with a digit or `+` |
| `email` | String | Must be a valid address, up to 128 characters. Saved lower case |
| `ifsc` | String | Up to 20 characters. Saved upper case |
| `accountNo` | String | Up to 50 characters |
| `bankName` / `branch` | String | Up to 150 characters each |
| `paymentTermsDays` | Number | A whole number, 0 or more. How many days after a bill the supplier is paid |

**All of them are optional.**

Text is saved trimmed, with runs of spaces collapsed - `  Acme   Yarns ` is stored as
`Acme Yarns`. A field sent as an empty string counts as not sent.

**Success: `201 Created`**

```json
{
  "id": 1,
  "uid": "01M6863DZ2PPWRP53DJ3S9YPX8",
  "supplierName": "Acme Yarns",
  "code": "V-001",
  "vendorType": "Dyeing",
  "vendorTypeUid": "01M6862WR5F0EWFR5P3K1D8T7Y",
  "supplierLocality": "OUTSIDE",
  "gstNumber": "09AAACH7409R1ZZ",
  "panNumber": "AAACH7409R",
  "status": true,
  "addressLine1": "Plot 14, Industrial Area",
  "addressLine2": "Phase II",
  "city": "Panipat",
  "pinCode": "132103",
  "state": "Haryana",
  "contactPerson": "R. Sharma",
  "mobile": "+91 98765 43210",
  "email": "sales@acmeyarns.in",
  "ifsc": "HDFC0001234",
  "accountNo": "50100123456789",
  "bankName": "HDFC Bank",
  "branch": "Panipat Main",
  "paymentTermsDays": 30,
  "createdDate": "2026-11-03T14:33:58",
  "lastModifiedDate": null
}
```

Every field but `id`, `uid` and `status` can come back `null`, because every one of them is
optional. `vendorType` is the type's name and `vendorTypeUid` its uid; both are `null` when no
type was given.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | A value is the wrong shape - a five digit pin code, a bad email, a negative `paymentTermsDays` | `Validation failed` with the field in `errors` |
| 400 | `supplierLocality` is something other than `IN_HOUSE` or `OUTSIDE` | `supplierLocality must be IN_HOUSE or OUTSIDE` |
| 404 | No vendor type with that uid | `Vendor type not found with uid: NOPE123` |
| 409 | Another vendor already has that code | `Vendor already exists with code: V-001` |
| 409 | ... or that name, GST number or PAN | `Vendor already exists with supplierName: Acme Yarns` |

---

## 2-5. Read them

```
GET /api/v1/vendors            every vendor
GET /api/v1/vendors/active     status true - the list people pick from
GET /api/v1/vendors/inactive   status false
GET /api/v1/vendors/{uid}      one
```

The first three return an array in the shape above, `[]` when there are none. The last returns
one, or `404`.

`/active` is the one a dropdown should use: switching a vendor off with `status: false` takes it
out of that list without deleting it or disturbing anything already pointing at it.

---

## 6. Change a vendor

**Request**

```
PATCH /api/v1/vendors/01M6863DZ2PPWRP53DJ3S9YPX8
```

```json
{ "paymentTermsDays": 45, "contactPerson": "S. Gupta" }
```

Takes the same fields as section 1, all optional. **Only what is sent changes** - leaving a field
out means "do not touch it", not "clear it". Sending a field the value it already has changes
nothing and writes no audit entry.

The same four uniqueness checks apply, and a vendor never clashes with itself: sending a vendor
its own code back is fine.

**Clearing a field is not supported.** There is no way to set a value back to empty through this
call, because an omitted field and an empty one would be indistinguishable. Tell us if you need
it and we will add an explicit way.

**Errors** - the same as section 1, plus:

| Status | When | `message` |
|---|---|---|
| 404 | No vendor with this uid | `Vendor not found with uid: NOPE123` |

---

## 7. Delete a vendor

```
DELETE /api/v1/vendors/01M6863DZ2PPWRP53DJ3S9YPX8
```

```json
{
  "status": 200,
  "message": "Vendor deleted successfully with uid: 01M6863DZ2PPWRP53DJ3S9YPX8"
}
```

Nothing points at a vendor yet, so there is nothing to stop the delete. Once purchase orders
reference vendors that will change, and a vendor in use will be refused the way a vendor type in
use already is - prefer `status: false` over deleting, so the history stays readable.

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
