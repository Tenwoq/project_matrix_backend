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

## Dokploy

Backend image is built by GitHub Actions and pushed to:

```text
ghcr.io/tenwoq/project_matrix_backend:latest
```

Use `docker-compose.dokploy.yml` in Dokploy Docker Compose. Required Dokploy environment variables:

```text
MIN_BACKEND_HOST=api.example.com
MIN_DATABASE_URL=postgresql://...
MIN_JWT_SECRET=...
MIN_MATRIX_SERVER_NAME=min.local
MIN_FIREBASE_CREDENTIALS_JSON={...firebase service account json...}
```

The container listens on port `18080`; Traefik routes traffic through the compose labels.

For auto redeploy after a successful image build, add GitHub secret `DOKPLOY_WEBHOOK_URL` with the Dokploy compose webhook URL.

## Main API

- `POST /api/auth/firebase`
- `GET /api/profile`
- `GET /api/users/search?query=...`
- `GET /api/chats`
- `POST /api/chats/direct`
- `GET /api/chats/{chatId}/messages`
- `POST /api/chats/{chatId}/messages`
- `WS /api/chats/{chatId}/events?token=...`
