# NEXUS PREDICT AI — Integrated Edition

A full-stack starter with the premium React dashboard plus a Node/Express API layer.

## Included
- React + Vite + TypeScript sports dashboard
- Server-side API-Sports connectors for football and basketball fixtures
- OpenAI-compatible AI analysis endpoint (keys stay on the server)
- Persistent prediction records and result settlement (JSON-file storage)
- Admin summary endpoint protected by `ADMIN_TOKEN`
- GitHub Actions build check

## Run locally
1. Install Node.js 20 or newer.
2. Extract this project and run `npm install`.
3. Copy `.env.example` to `.env`.
4. Add provider credentials to `.env` (see below).
5. Run `npm run dev`.
6. Open the Vite URL shown in the terminal (normally http://localhost:5173).

## Provider setup
- `API_SPORTS_KEY`: create an API-Sports account and use its key. Football uses `v3.football.api-sports.io`; basketball uses `v1.basketball.api-sports.io`. Your plan must cover the leagues/seasons you request. NCAA coverage and availability must be confirmed with the provider before relying on it.
- `AI_BASE_URL`: base URL for your OpenAI-compatible API, for example a provider's `/v1` base.
- `AI_API_KEY`: secret API key for that provider.
- `AI_MODEL`: model name supported by your provider.
- `ADMIN_TOKEN`: long random secret for the admin summary endpoint.

## API routes
- `GET /api/health`
- `GET /api/fixtures/football?date=YYYY-MM-DD`
- `GET /api/fixtures/basketball?date=YYYY-MM-DD`
- `GET /api/picks`
- `POST /api/picks` with `{ "event": "...", "market": "...", "selection": "...", "notes": "..." }`
- `PATCH /api/picks/:id` with `{ "status": "won|lost|void|pending" }`
- `POST /api/ai/analyze` with `{ "event": "...", "market": "...", "stats": {} }`
- `GET /api/admin/summary` with `Authorization: Bearer <ADMIN_TOKEN>`

## Important deployment notes
- Deploy the Node server on a host that supports persistent storage, or replace JSON storage with PostgreSQL before scaling.
- Configure the same environment variables in your hosting provider's secret/environment settings. Do not upload `.env`.
- For a single-service deployment, serve the built frontend from a static host and route `/api` to the Node service, or configure a reverse proxy.
- This bundle provides the backend integrations and endpoints. The existing dashboard still displays clearly labeled sample fixtures until its UI is wired to the live endpoints. No real scores, odds, predictions, AI analysis, payments, or user accounts are fabricated or implied.
- Payment processing, authentication, role management, and a production database are not included; add these before accepting customer payments or storing sensitive user information.
- Sports predictions are uncertain and should not be treated as guaranteed financial outcomes.
