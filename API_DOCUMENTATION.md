# Project Blanket Run — API & WebSocket Documentation

**Base URL (Local):** `http://localhost:8080/api/v1`  
**Swagger UI:** `http://localhost:8080/swagger-ui.html`  
**OpenAPI Spec:** `http://localhost:8080/v3/api-docs`  
**WebSocket STOMP Endpoint:** `ws://localhost:8080/ws` (also supports SockJS)

---

## Standard Response Envelope

All REST endpoints return:
```json
{
  "success": true,
  "message": "Human-readable status message",
  "data": {},
  "timestamp": "2026-12-17T21:00:00Z"
}
```

### Standard Error Codes
- `400 Bad Request` — Validation failure or invalid confirmation code / parameters
- `401 Unauthorized` — Missing/invalid/expired JWT, wrong password, or refresh-token reuse
- `403 Forbidden` — Role mismatch or resource ownership violation
- `404 Not Found` — Resource not found
- `409 Conflict` — Duplicate email, concurrent quantity conflict, or invalid state transition
- `429 Too Many Requests` — Too many failed verification attempts (max 5)

---

## 1. Health

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `GET` | `/api/v1/health` | Public | Any | Service & active profile health check |

---

## 2. Authentication & User Profiles

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/auth/register` | Public | Any | Register `Volunteer` or `Organizer` (requires `inviteCode` when `REQUIRE_ORGANIZER_INVITE=true`) |
| `POST` | `/api/v1/auth/login` | Public | Any | Authenticate with email & password; returns `accessToken`, `refreshToken`, `user` |
| `POST` | `/api/v1/auth/refresh` | Public | Any | Rotate refresh token (replay of used/revoked token revokes the entire token family) |
| `POST` | `/api/v1/auth/logout` | Bearer | Any | Revoke refresh token / active session |
| `GET` | `/api/v1/users/me` | Bearer | Any | Get current user's profile (`role`, `accountStatus`, coordinates, etc.) |
| `PUT` | `/api/v1/users/me` | Bearer | Any | Update `name`, `phone`, `location`, `profileImageUrl` (`role` cannot be changed) |
| `PATCH` | `/api/v1/users/me/location` | Bearer | Any | Update `latitude`, `longitude`, `location` and recompute `geohash4` |
| `GET` | `/api/v1/users/{userId}` | Bearer | Self | Get own profile (`403` for other users) |
| `PUT` | `/api/v1/users/{userId}` | Bearer | Self | Update own profile (`403` for other users) |

---

## 3. Organizer Requests

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/requests` | Bearer | `ORGANIZER` | Create request; returns `request` + one-time `privateReferenceCode` and broadcasts to `/topic/requests` |
| `GET` | `/api/v1/requests/pending` | Bearer | Any | List `PENDING` requests with `amount > 0` and computed `distance` |
| `GET` | `/api/v1/requests/my` | Bearer | `ORGANIZER` | List organizer's requests (optional `?status=PENDING\|IN_PROGRESS\|COMPLETED\|CANCELLED`) |
| `GET` | `/api/v1/requests/{requestId}` | Bearer | Any | Get request details (never exposes `privateReferenceCode`) |
| `PUT` | `/api/v1/requests/{requestId}` | Bearer | `ORGANIZER` | Edit own request (ownership checked) |
| `DELETE` | `/api/v1/requests/{requestId}` | Bearer | `ORGANIZER` | Cancel own request (ownership checked) |

---

## 4. Volunteer Request Acceptance & Delivery Verification

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/requests/{requestId}/accept` | Bearer | `VOLUNTEER` | Atomically accept partial/full quantity (`TransactWriteItems`); returns 6-digit `code` once |
| `GET` | `/api/v1/deliveries/my` | Bearer | `VOLUNTEER` | List volunteer's accepted offers/deliveries |
| `GET` | `/api/v1/deliveries/ongoing` | Bearer | `ORGANIZER` | List `PENDING_DELIVERY` offers for the organizer's requests |
| `POST` | `/api/v1/deliveries/{deliveryId}/verify` | Bearer | `ORGANIZER` | Verify 6-digit `code` (max 5 attempts); marks `COMPLETED` |
| `POST` | `/api/v1/deliveries/{deliveryId}/withdraw` | Bearer | `VOLUNTEER` | Withdraw `PENDING_DELIVERY`; atomically restores `Requests.amount` |

---

## 5. Volunteer Inventory

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/inventory` | Bearer | `VOLUNTEER` | Add inventory item (`title`, `amount`, `unit`, `note`, `location`, `icon`, `imageUrls`) |
| `GET` | `/api/v1/inventory/my` | Bearer | `VOLUNTEER` | List volunteer's active/depleted inventory |
| `GET` | `/api/v1/inventory/nearby` | Bearer | Any | Browse `ACTIVE` inventory with `amount > 0` |
| `GET` | `/api/v1/inventory/{inventoryId}` | Bearer | Any | Get inventory item details |
| `PUT` | `/api/v1/inventory/{inventoryId}` | Bearer | `VOLUNTEER` | Edit own inventory item / quantity |
| `DELETE` | `/api/v1/inventory/{inventoryId}` | Bearer | `VOLUNTEER` | Soft-delete own inventory item (`status = DELETED`) |

---

## 6. Inventory Claims

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/inventory/{inventoryId}/claim` | Bearer | `ORGANIZER` | Submit claim (`PENDING_APPROVAL`) and notify volunteer |
| `POST` | `/api/v1/claims/{claimId}/approve` | Bearer | `VOLUNTEER` | Atomically reserve `Inventory.amount`, transition to `APPROVED_PENDING_DELIVERY`, return 6-digit `code` |
| `POST` | `/api/v1/claims/{claimId}/reject` | Bearer | `VOLUNTEER` | Decline `PENDING_APPROVAL` claim |
| `POST` | `/api/v1/claims/{claimId}/withdraw` | Bearer | `ORGANIZER` | Withdraw claim (atomically restores inventory if already approved) |
| `POST` | `/api/v1/claims/{claimId}/verify` | Bearer | `ORGANIZER` | Verify 6-digit `code` (max 5 attempts); marks `COMPLETED` |
| `GET` | `/api/v1/claims/my` | Bearer | `ORGANIZER` | List organizer's submitted claims |
| `GET` | `/api/v1/claims/incoming` | Bearer | `VOLUNTEER` | List claims against volunteer's inventory |

---

## 7. Real-Time Chat & Notifications

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/chat/conversations` | Bearer | Any | Start or retrieve 1-to-1 conversation with `recipientId` |
| `GET` | `/api/v1/chat/conversations` | Bearer | Any | List inbox sorted by `lastMessageAt` descending |
| `GET` | `/api/v1/chat/conversations/{conversationId}/messages` | Bearer | Member | Paginated message history (`?page=0&size=50`) |
| `POST` | `/api/v1/chat/conversations/{conversationId}/messages` | Bearer | Member | Send message via REST (also pushes over STOMP) |
| `POST` | `/api/v1/chat/conversations/{conversationId}/read` | Bearer | Member | Mark messages read and reset `unreadCount` |
| `GET` | `/api/v1/notifications` | Bearer | Any | List user's notifications |
| `POST` | `/api/v1/notifications/{notificationId}/read` | Bearer | Any | Mark notification as read |

### WebSocket / STOMP Destinations
- **Connect:** `/ws` with STOMP native header `Authorization: Bearer <accessToken>`
- **Send Chat:** `/app/chat.send` (`{ "conversationId": "...", "content": "..." }`; sender derived from `Principal`)
- **Subscribe Messages:** `/user/queue/messages`
- **Subscribe Notifications:** `/user/queue/notifications`
- **Subscribe New Requests:** `/topic/requests`

---

## 8. Map & Nearby Search

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `GET` | `/api/v1/map/nearby` | Bearer | Any | Query nearby `volunteers`, `organizers`, `requests`, `inventory` (`?lat=&lng=&radiusKm=25&page=0&size=20`) via `GSI_GEOHASH` |

---

## 9. Image & File Storage (AWS S3 / Local)

| Method | Endpoint | Auth | Role | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/files/presigned-upload` | Bearer | Any | Generate private pre-signed PUT URL (`resourceType`: `requests`\|`inventory`, `contentType`: `image/jpeg`\|`image/png`\|`image/webp`, `fileSizeBytes <= 5 MB`) |
| `PUT` | `/api/v1/files/local-upload/{resourceType}/{userId}/{filename}` | Bearer | Self (`local` only) | Local-profile upload target matching S3 pre-signed PUT contract |
| `GET` | `/api/v1/files/local/{resourceType}/{userId}/{filename}` | Bearer | Any (`local` only) | Retrieve locally uploaded image |

---

## 9. Local Seed Accounts (`SPRING_PROFILES_ACTIVE=local`)

All seeded accounts use password **`Password123!`**:
- **Volunteers:** `alex.morgan@email.com` (`Alex Morgan`), `maya.lin@email.com` (`Maya Lin`)
- **Organizers:** `harbor@example.org` (`Harbor House`), `northside@example.org` (`Northside Community`), `opendoor@example.org` (`Open Door Outreach`)
