# KOCHINI — backend

Spring Boot 4.2 microservices for the fitness coaching platform, Java 21, PostgreSQL 17, Spring Cloud Gateway.
The web client lives in `../kochini-frontend`.

```
browser ──► frontend (nginx :8080)
        └─► api-gateway (:8081)  JWT check, CORS, routing /api/**
               ├── identity-service    /api/auth/**, /api/users/**        accounts, login, JWT (RS256) + JWKS, refresh tokens
               ├── training-service    /api/exercises/**, /api/workouts/** exercise catalogue, workouts, personal records
               ├── nutrition-service   /api/foods/**, /api/diary/**,       food database (Open Food Facts), diary, goals
               │                       /api/nutrition/**
               └── coaching-service    /api/coaches/**,                    coach profiles, coaching requests, messages
                                       /api/coaching-requests/**, /api/messages/**
               PostgreSQL: one database and one login role per service (identity, training, nutrition, coaching)
```

| Module | What it holds |
|---|---|
| `common` | Shared by the four servlet services: JWT resource-server config (`role` claim → `ROLE_*`), JWKS decoder, RFC 9457 error format with field errors, `CurrentUser`, `Clock` |
| `api-gateway` | Spring Cloud Gateway (WebFlux). Rejects calls without a valid token before they reach a service; only `/api/auth/**` is public |
| `identity-service` | Registration, login, refresh-token rotation with reuse detection, logout, profile, admin user management, `/.well-known/jwks.json` |
| `training-service` | Exercises (slug ids such as `back-squat`), workouts per athlete (sets stored as JSONB), personal records |
| `nutrition-service` | Foods (generic basics, Open Food Facts products with photos, private custom foods), diary by meal, copy a meal, daily goals, barcode lookup |
| `coaching-service` | Coach profiles, requests (pending → accepted / declined / cancelled, accepted → ended), at most one coach per athlete, athlete–coach messages |

## Run everything with Docker

```bash
cp .env.example .env           # change the passwords
docker compose up --build      # first build takes a few minutes
# web client  http://localhost:8080
# API         http://localhost:8081/api
DEMO_PASSWORD=<from .env> ./scripts/smoke-test.sh   # end-to-end check, ~40 requests
```

With `SPRING_PROFILES_ACTIVE=demo` (the default in `.env.example`) these accounts exist, all with `DEMO_PASSWORD`:
`sara@kochini.app` (athlete), `youssef@kochini.app`, `hind@kochini.app`, `adam@kochini.app` (coaches), `admin@kochini.app` (admin).
Remove the `demo` profile for any shared or real deployment.

Container hardening matches the frontend: non-root (UID 10001), read-only root filesystem with a `/tmp` tmpfs,
all capabilities dropped, `no-new-privileges`. Services and the database sit on an internal network with no internet
route; only the gateway (and the web client) publish ports, and only nutrition-service can reach the internet (Open Food Facts).

One Dockerfile builds any service:

```bash
docker build --build-arg SERVICE=nutrition-service -t kochini-nutrition-service .
```

## Build and test without Docker

```bash
./mvnw verify        # compiles every module, runs the unit tests, writes coverage to */target/site/jacoco
```

Running a service from the IDE needs PostgreSQL with the databases from `docker/postgres/10-create-service-databases.sh`.
Default local ports: identity 9001, training 9002, nutrition 9003, coaching 9004, gateway 8081 (all `8080` inside containers).

## Authentication

- `POST /api/auth/register` `{name, email, password}` → 201, `POST /api/auth/login` `{email, password}` → 200, both return
  `{accessToken, refreshToken, expiresIn, user}`. Wrong email and wrong password give the same 401 (and take the same time).
- Access token: JWT signed RS256 by identity-service, 15 minutes, claims `sub` (user id), `role` (`user`/`coach`/`admin`),
  `name`, `email`, `plan`, `iss=kochini-identity`, `aud=kochini-api`.
- Every other service and the gateway verify it with the public key from `http://identity-service:8080/.well-known/jwks.json`
  (cached; a new `kid` triggers a re-fetch, so rotating the key needs no redeploy). Only identity-service holds the private key.
- Refresh token: random 256-bit value, stored as SHA-256, 30 days, rotated on every `POST /api/auth/refresh`.
  Presenting an already-rotated token closes all sessions of that user. Suspending a user or changing their role also revokes them.
- Set `JWT_PRIVATE_KEY` in any environment that matters (command in `.env.example`). Without it a key is generated at
  startup and every token dies with the container.

Errors are RFC 9457 problem details: `{"status":400,"title":"Validation failed","detail":"...","errors":{"password":"Add at least one number."}}`.

## Food data (Open Food Facts)

Packaged products, nutrition per 100 g/ml and product photos come from [Open Food Facts](https://world.openfoodfacts.org)
(data ODbL, photos CC BY-SA, credited in the UI). USDA FoodData Central was the alternative, but it has no photos and needs an API key.

- **Background import** (`OFF_IMPORT_ON_STARTUP=true`): when the database has fewer than 200 OFF products, nutrition-service
  searches ~25 common terms (yogurt, oats, chicken breast, couscous, dates, sardines…) and keeps about 12 complete products per term,
  one product request every 0.7 s to respect OFF's rate limits. Admins can start more: `POST /api/foods/import {"terms":["skyr"]}`.
- **Live lookup**: a search that finds fewer than 5 local foods fetches up to 6 products for that term from OFF, stores them, and
  searches again. Each term is looked up at most once per 12 hours. If OFF is slow or down the local results are returned.
- **Barcode**: `GET /api/foods/barcode/{ean}` returns the stored product or fetches it from OFF.
- Only complete products are kept (name, energy, protein, carbs and fat per 100 g, values in plausible ranges), and photo URLs
  are accepted only from `https://images.openfoodfacts.org/`, which is also the only image origin the web client's CSP allows.
- `OFF_ENABLED=false` turns every outside call off (CI does this). The 12 generic foods seeded by Flyway always work.

## Tests

| Module | Covers |
|---|---|
| common | role claim → authority, current user from token |
| identity-service | token claims, expiry, foreign signature rejected; register/login/suspended/refresh rotation/reuse detection; PEM parsing |
| training-service | workout ownership, validation, completion rules, personal records; exercise filters, slugs, drafts hidden from athletes; JSONB converter |
| nutrition-service | Open Food Facts mapping (kJ→kcal, decimal commas, missing values, image host check), HTTP client against a mock server, live-search rules, private custom foods, diary ownership and copy |
| coaching-service | request lifecycle, duplicates, another coach cannot answer, one coach per athlete; messages only between an athlete and their coach, read-only after coaching ends |
| api-gateway | boots the real gateway: no/forged token → 401, valid token forwarded, login public, non-API paths denied, CORS only for the web client origin |

`scripts/smoke-test.sh` then checks the composed stack end to end through the gateway (security, every service, refresh-token reuse).

## CI/CD (`.github/workflows/backend.yml`)

| Job | Runs on | Blocks on |
|---|---|---|
| Unit tests (`./mvnw verify`), test summary, coverage and surefire reports as artifacts | PR + push | any failure |
| End-to-end: `docker compose up --wait` (backend only, OFF disabled) + `scripts/smoke-test.sh` | PR + push | any failure |
| Per service (matrix of 5): hadolint, image build, non-root check, Trivy (SARIF to the Security tab), SBOM | PR + push | fixable critical CVEs |
| Push `kochini-<service>` images to ACR via OIDC | `main` and `v*` tags | — |

Same repository settings as the frontend: variable `ACR_NAME`, secrets `AZURE_CLIENT_ID`, `AZURE_TENANT_ID`, `AZURE_SUBSCRIPTION_ID`.
Image tags: short commit SHA (deploy this one), branch name, and `1.2.3` for `v1.2.3` tags.

## Not built yet

Notifications, admin audit log and reports, coach-assigned programs, progress (weight, measurements), password reset,
Google sign-in and payments. The web client still shows mock data on those screens. Login rate limiting would need Redis at the gateway.
