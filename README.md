# MIN Messenger Server

Ktor backend for the MIN coursework messenger. The server uses PostgreSQL, Firebase authentication, WebSocket message events and a Matrix-compatible message payload produced through the Trixnity integration layer.

## Run

Set environment variables before starting:

```bash
export MIN_DATABASE_URL='postgresql://user:password@host/db?sslmode=require'
export MIN_JWT_SECRET='change-me-to-a-long-secret'
export MIN_MATRIX_SERVER_NAME='min.local'
export MIN_FIREBASE_CREDENTIALS_PATH='/absolute/path/firebase-service-account.json'
./gradlew run
```

`MIN_FIREBASE_CREDENTIALS_PATH` must point to a Firebase service account JSON from Firebase Console. Android `google-services.json` is only for the mobile client.

The API is available at `http://localhost:8080`.

## Main API

- `POST /api/auth/firebase`
- `GET /api/profile`
- `GET /api/users/search?query=...`
- `GET /api/chats`
- `POST /api/chats/direct`
- `GET /api/chats/{chatId}/messages`
- `POST /api/chats/{chatId}/messages`
- `WS /api/chats/{chatId}/events?token=...`
