# MIN Messenger Server

Ktor backend for the MIN coursework messenger. The server uses PostgreSQL, JWT authentication, WebSocket message events and a Matrix-compatible message payload produced through the Trixnity integration layer.

## Run

Set environment variables before starting:

```bash
export MIN_DATABASE_URL='postgresql://user:password@host/db?sslmode=require'
export MIN_JWT_SECRET='change-me-to-a-long-secret'
export MIN_MATRIX_SERVER_NAME='min.local'
export MIN_SMTP_HOST='smtp.gmail.com'
export MIN_SMTP_PORT='587'
export MIN_SMTP_USERNAME='your-email@gmail.com'
export MIN_SMTP_PASSWORD='app-password'
export MIN_SMTP_FROM='your-email@gmail.com'
./gradlew run
```

For local development without SMTP, print confirmation codes to the server console:

```bash
export MIN_EMAIL_MODE='console'
```

The API is available at `http://localhost:8080`.

## Main API

- `POST /api/auth/register/request-code`
- `POST /api/auth/register/confirm`
- `POST /api/auth/login`
- `GET /api/profile`
- `GET /api/users/search?query=...`
- `GET /api/chats`
- `POST /api/chats/direct`
- `GET /api/chats/{chatId}/messages`
- `POST /api/chats/{chatId}/messages`
- `WS /api/chats/{chatId}/events?token=...`
