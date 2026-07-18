# JWT Auth App (Spring Boot)

A basic Spring Boot 3 application with JWT authentication:

- **Signup** → creates the user and immediately returns access + refresh tokens (auto-login)
- **Login** → email + password only; each login creates a new device session
- **Refresh** → when the access token expires, exchange the refresh token for a new one (no re-login needed)
- **Logout** → revokes this device's session only
- **Logout from all devices** → revokes every session of the user
- **Close account** → password-confirmed permanent account deletion
- **Protected endpoint** (`/api/user/me`) to test the token
- Passwords hashed with **BCrypt**, stateless sessions, refresh token rotation, multi-device sessions, H2 in-memory DB

## How session expiry & refresh works

1. Access token is short-lived (**15 min**). Refresh token is long-lived (**7 days**) and stored in the DB.
2. Client calls APIs with `Authorization: Bearer <accessToken>`.
3. When the access token expires, the API returns **401**. The client then calls `POST /api/auth/refresh` with the refresh token.
4. The server verifies it, issues a **new access token**, and **rotates** the refresh token (the old refresh value stops working — protects against replay if it's stolen).
5. If the refresh token itself is expired or revoked (logout), the client must log in again with email + password.

Typical client logic: on any 401 → call `/refresh` → retry the original request with the new access token → if `/refresh` also fails, redirect to the login screen.

## Requirements

- Java 17+
- Maven 3.8+

## Run

```bash
mvn spring-boot:run
```

App starts on `http://localhost:8080`.
H2 console (for inspecting the DB): `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:authdb`, user `sa`, empty password).

## API Endpoints

### 1. Sign up — `POST /api/auth/signup`

Creates the user and returns an access token right away.

```bash
curl -X POST http://localhost:8080/api/auth/signup \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "John Doe",
    "email": "john@example.com",
    "password": "secret123"
  }'
```

Response (201 Created):

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "refreshToken": "u7fK3...long-random-string...",
  "tokenType": "Bearer",
  "expiresInMs": 900000,
  "user": {
    "id": 1,
    "fullName": "John Doe",
    "email": "john@example.com",
    "role": "USER"
  }
}
```

### 2. Login — `POST /api/auth/login`

Email + password only.

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john@example.com",
    "password": "secret123"
  }'
```

Response (200 OK): same shape as signup.

### 3. Refresh session — `POST /api/auth/refresh`

Call this when the access token expires (you got a 401). No password needed.

```bash
curl -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "<refreshToken from signup/login>"
  }'
```

Response (200 OK): a **new** `accessToken` and a **new (rotated)** `refreshToken` — store both, the old refresh token no longer works. If the refresh token is expired/invalid you get 401 and the user must log in again.

### 4. Logout (this device) — `POST /api/auth/logout`

Send the device's refresh token — that session is revoked, other devices stay logged in. Works even if the access token has already expired.

```bash
curl -X POST http://localhost:8080/api/auth/logout \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "<this device refreshToken>"
  }'
```

### 5. Logout from all devices — `POST /api/auth/logout-all` (protected)

Revokes every session of the user. All devices will be kicked out as soon as their short-lived access tokens expire (max 15 min).

```bash
curl -X POST http://localhost:8080/api/auth/logout-all \
  -H "Authorization: Bearer <accessToken>"
```

### 6. Close account — `DELETE /api/user/me` (protected)

Permanently deletes the account. Password is required in the body as confirmation, so a stolen access token alone can't delete an account. All sessions are revoked and the user row is removed.

```bash
curl -X DELETE http://localhost:8080/api/user/me \
  -H "Authorization: Bearer <accessToken>" \
  -H "Content-Type: application/json" \
  -d '{
    "password": "secret123"
  }'
```

Wrong password → 401, account untouched.

### 7. Current user — `GET /api/user/me` (protected)

```bash
curl http://localhost:8080/api/user/me \
  -H "Authorization: Bearer <accessToken>"
```

Response:

```json
{
  "id": 1,
  "fullName": "John Doe",
  "email": "john@example.com",
  "role": "USER"
}
```

Without a valid token you get `401 Unauthorized` / `403`.

## Error responses

- `400` — validation errors (missing/invalid fields), with a `fields` map
- `401` — invalid email or password
- `409` — email already registered

## Configuration

Edit `src/main/resources/application.properties`:

| Property | Description |
|---|---|
| `app.jwt.secret` | HMAC signing key — **change it in production**, must be ≥ 32 chars |
| `app.jwt.expiration-ms` | Access token lifetime in ms (default: 15 min) |
| `app.jwt.refresh-expiration-ms` | Refresh token lifetime in ms (default: 7 days) |

## Switching to MySQL/Postgres

Replace the H2 datasource properties, e.g. for MySQL:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/authdb
spring.datasource.username=root
spring.datasource.password=yourpassword
spring.jpa.hibernate.ddl-auto=update
```

and add the `mysql-connector-j` dependency to `pom.xml`.

## Project structure

```
src/main/java/com/example/jwtauth/
├── JwtAuthAppApplication.java      # main class
├── config/
│   ├── SecurityConfig.java         # Spring Security + JWT filter chain
│   └── GlobalExceptionHandler.java # clean JSON errors
├── controller/
│   ├── AuthController.java         # /api/auth/signup, /api/auth/login
│   └── UserController.java         # /api/user/me (protected)
├── dto/AuthDtos.java               # request/response records
├── entity/User.java                # JPA entity + UserDetails
├── repository/UserRepository.java
├── security/
│   ├── JwtService.java             # generate/validate tokens
│   └── JwtAuthFilter.java          # reads Authorization: Bearer header
└── service/AuthService.java        # signup/login business logic
```
