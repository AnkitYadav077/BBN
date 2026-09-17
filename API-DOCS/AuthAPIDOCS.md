# Auth API

Login and how to call protected APIs.

- **Base URL:** `http://localhost:8080`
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

When the application starts and there is no super admin in the database, it creates one:

| Field | Value |
|---|---|
| `loginId` | `superadmin` |
| `password` | `SuperAdmin@123` (or the `ERP_SUPER_ADMIN_PASSWORD` environment variable) |

Log in with this super admin first, then create other users. Change this password before going live.

## Roles

| Role | Can do |
|---|---|
| `SUPER_ADMIN` | Everything, including `POST /api/v1/superadmin` and `POST /api/v1/users` |
| `ADMIN` | Everything except `POST /api/v1/superadmin` (returns `403`) |
| `MANAGER`, `EMPLOYEE` | All other `/api/` APIs. `POST /api/v1/superadmin` and `POST /api/v1/users` return `403` |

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
  "expiresIn": 86400,
  "user": {
    "id": 1,
    "uid": "01M2PYS5FVSVPQGV53VFS93J9T",
    "username": "Super Admin",
    "email": "superadmin@erp.local",
    "role": "SUPER_ADMIN",
    "unit": null,
    "department": null,
    "phoneNo": null,
    "loginId": "superadmin",
    "createdByAdminUid": null,
    "createdDate": "2026-09-17T11:22:38",
    "lastModifiedDate": null
  }
}
```

| Field | Type | Description |
|---|---|---|
| `token` | String | Access token. Send it as `Authorization: Bearer <token>` |
| `tokenType` | String | Always `Bearer` |
| `expiresIn` | Number | Seconds until the token expires (default 24 hours) |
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

- If a user's details or role are changed with `PATCH /api/v1/users/{uid}`, the change applies to their next request; they do not need to log in again.
- If a user is deleted, their existing token stops working immediately.
- If a user's password is changed with `PATCH /api/v1/users/{uid}/password`, all their existing tokens stop working; they must log in again.
- `created_by_id` and `last_modified_by_id` on every table are now filled automatically with the logged-in user.
