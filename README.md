# MIN Messenger Server

Ktor backend for the MIN coursework messenger. The server uses PostgreSQL, JWT authentication, WebSocket message events and a Matrix-compatible message payload produced through the Trixnity integration layer.

## Run

Set environment variables before starting:

```bash
export MIN_DATABASE_URL='postgresql://user:password@host/db?sslmode=require'
export MIN_JWT_SECRET='change-me-to-a-long-secret'
export MIN_MATRIX_SERVER_NAME='min.local'
./gradlew run
```

The API is available at `http://localhost:8080`.

## Main API

- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/profile`
- `GET /api/users/search?query=...`
- `GET /api/chats`
- `POST /api/chats/direct`
- `GET /api/chats/{chatId}/messages`
- `POST /api/chats/{chatId}/messages`
- `WS /api/chats/{chatId}/events?token=...`
