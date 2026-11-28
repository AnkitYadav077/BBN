# Auth API

Login and how to call protected APIs.

- **Base URL:** `https://erp-production-2e6f.up.railway.app` - running it locally, the host is `http://localhost:8080` instead
- **Content-Type:** `application/json` (in Postman: Body → raw → **JSON**, not Text)

## Public and protected APIs

| Path starts with | Login needed | Example |
|---|---|---|
| `/public/` | No | `POST /public/v1/auth/login` |
| `/api/` | Yes, send the token in the `Authorization` header | `GET /api/v1/users` |

Every `/api/` request must include this header:

```
Authorization: Bearer <token>
```

In Postman: **Authorization** tab → Type **Bearer Token** → paste the token.

## Default super admin

When the application starts it creates the `SUPER_ADMIN` and `ADMIN` roles if they do not exist, and, if there is no super admin user, it creates one:

| Field | Value |
|---|---|
| `loginId` | `superadmin` |
| `password` | `SuperAdmin@123` (or the `ERP_SUPER_ADMIN_PASSWORD` environment variable) |

Log in with this super admin first, then create roles (`POST /api/v1/roles`) and users. Change this password before going live.

## Roles

Roles are stored in the database and managed with the Role Master API (see [RoleMasterAPIDOCS.md](RoleMasterAPIDOCS.md)). `SUPER_ADMIN` and `ADMIN` are created at startup. These two role names have special permissions:

| Role | Can do |
|---|---|
| `SUPER_ADMIN` | Everything, including `POST /api/v1/superadmin` |
| `ADMIN` | Manage roles, users and the masters (color, item type, quality, unit, size, customer, item). Approve and reject rent order requests, and delete rent orders. Cannot create super admins (`403`) or change a super admin's role or password (`403`) |
| Any other role, e.g. `MANAGER` | Only the APIs open to every logged-in user, for example viewing users (`GET /api/v1/users`), reading rent orders, and raising, changing and cancelling their own rent order requests (see [RentOrderRequestAPIDOCS.md](RentOrderRequestAPIDOCS.md)). Role, user and master management, approving or rejecting a request, and deleting a rent order return `403` |

---

## 1. Login

Checks the login id and password and returns an access token.

**Request**

```
POST /public/v1/auth/login
```

```json
{
  "loginId": "superadmin",
  "password": "SuperAdmin@123"
}
```

| Field | Required | Rules |
|---|---|---|
| `loginId` | Yes | Must not be blank |
| `password` | Yes | Must not be blank |

**Success: `200 OK`**

```json
{
  "token": "T7bS_42J_VHSkvRAK2pzndgJiCpGYeW890D8Rbv7Zp6On_HyrMukWAm...",
  "tokenType": "Bearer",
  "expiresIn": 2592000,
  "user": {
    "id": 1,
    "uid": "01M2PYS5FVSVPQGV53VFS93J9T",
    "username": "Super Admin",
    "email": "superadmin@erp.local",
    "role": "SUPER_ADMIN",
    "roleUid": "01K5D0Z9Y8X7W6V5T4S3R2Q1PN",
    "phoneNo": null,
    "loginId": "superadmin",
    "createdByUid": null,
    "createdDate": "2026-09-17T11:22:38",
    "lastModifiedDate": null
  }
}
```

| Field | Type | Description |
|---|---|---|
| `token` | String | Access token. Send it as `Authorization: Bearer <token>` |
| `tokenType` | String | Always `Bearer` |
| `expiresIn` | Number | Seconds until the token expires (default 30 days) |
| `user` | Object | The logged-in user, same shape as the User Master user object |

The token is encrypted, so its contents cannot be read by the client. After it expires, log in again.

**Errors**

| Status | When | `message` |
|---|---|---|
| 400 | `loginId` or `password` missing | `Validation failed` (details in `errors`) |
| 401 | Wrong login id or wrong password | `Invalid login id or password` |

---

## Token errors (all `/api/` APIs)

| Status | When | `message` |
|---|---|---|
| 401 | No `Authorization` header, or it does not start with `Bearer ` | `Authentication token is missing` |
| 401 | Token is invalid, expired, its user has been deleted, or the password was changed after the token was issued | `Invalid or expired token` |
| 403 | Logged in, but the role is not allowed to use this API | `You do not have permission to access this API` |

**Example: `401 Unauthorized`**

```json
{
  "status": 401,
  "message": "Authentication token is missing",
  "errors": {},
  "timestamp": "2026-09-17T11:22:53"
}
```

## Notes for developers

- If a user's details or role are changed with `PATCH /api/v1/users/{uid}`, the change applies to their next request; they do not need to log in again. The same applies when a role is renamed with `PATCH /api/v1/roles/{uid}`.
- If a user is deleted, their existing token stops working immediately.
- If a user's password is changed with `PATCH /api/v1/users/{uid}/password`, all their existing tokens stop working; they must log in again.
- If a user's login id is changed with `PATCH /api/v1/users/{uid}/login-id`, all their existing tokens stop working too; they must log in again with the new login id.
- `created_by_id` and `last_modified_by_id` on every table are filled automatically with the logged-in user. For users this is also what `createdByUid` shows.
