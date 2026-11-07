# SFWE 510 E-Commerce Microservices (Phase 2: Security)

A product catalog and customer orders, built as two Spring Boot microservices behind a Spring Cloud Gateway. Keycloak handles authentication, authorization, user registration and password reset. Eureka handles service discovery. A Gatling stress test drives authenticated traffic through the gateway to show scalability and resilience.

Phase 1 (canonical model, Docker, dev and prod profiles) is unchanged underneath. See `docs/CANONICAL_MODEL.md`. The design for Phase 2 is in `docs/PHASE2_SECURITY.md`.

## What Phase 2 adds

| Requirement | How it is done |
|---|---|
| Authentication | Keycloak 11 realm `ecommerce`. Clients get a JWT with the OAuth2 password grant. Both services are bearer-only Keycloak resource servers and reject missing or forged tokens with 401. |
| Authorization | Client roles `ADMIN` and `USER` on client `ecommerce-app`, granted through realm roles `ecommerce-admin` and `ecommerce-user`. `@RolesAllowed` on every endpoint: catalog changes, order status changes and order deletes are admin-only (403 for customers). |
| User registration | Self-service sign-up on Keycloak's login page. New users get `ecommerce-user` by default. |
| Password reminder | "Forgot Password?" on Keycloak's login page. Keycloak emails a reset link through SMTP to Mailpit, a local inbox at http://localhost:8025. |
| Bearer token across services | Creating an order or reading its details makes the order service call the product service through the gateway with `KeycloakRestTemplate`, which forwards the caller's token. |
| Service discovery | Eureka (8070). The gateway routes to `lb://product-service` and `lb://order-service`, resolved through Eureka and load-balanced across every registered instance. |
| Scalability and resilience | `docker compose up --scale` adds replicas that register and take traffic with no config change. Gateway retries on GET, plus Resilience4j retry and circuit breaker on the order-to-product call. Gatling runs authenticated load the whole time. |
| Through a gateway | Every API call goes through port 8072. The services and databases publish no host ports. |

## Prerequisites

- Docker with Docker Compose v2. The images build from source inside Docker, so Java and Maven on the host are optional.
- This line in your hosts file, so the browser, Postman and the services all reach Keycloak by the same name (a token's issuer must match what the services expect):

  ```bash
  echo "127.0.0.1 keycloak" | sudo tee -a /etc/hosts      # macOS / Linux
  ```

  On Windows, add `127.0.0.1 keycloak` to `C:\Windows\System32\drivers\etc\hosts` as Administrator.

## Ports

| Component | Host port | Notes |
|---|---|---|
| gateway-server | 8072 | The only way to call the APIs: `/api/products/**`, `/api/orders/**` |
| keycloak | 8080 | Admin console http://keycloak:8080/auth/admin (admin / admin) |
| mailpit | 8025 | Web inbox for password-reset emails |
| eureka-server | 8070 | Dashboard http://localhost:8070 |
| config-server | 8071 | Health at `/actuator/health` |
| product-service, order-service, databases | none | Reachable only inside the Docker network |

## Run

```bash
cd docker
docker compose up --build -d
```

The first build takes a few minutes. Keycloak runs under emulation on Apple Silicon and needs about a minute after it starts. The system is ready when:

- http://keycloak:8080/auth/realms/ecommerce returns the realm's JSON
- http://localhost:8070 lists GATEWAY-SERVER, PRODUCT-SERVICE and ORDER-SERVICE

The Compose project is named `sfwe510`, so the containers are `sfwe510-gateway-server-1`, `sfwe510-keycloak-1` and so on. Prod profile: `PROFILE=prod docker compose up --build -d`. Stop: `docker compose down`. Reset all data, including Keycloak users created at runtime: `docker compose down -v`.

## Users

| Username | Password | Realm role | Can do |
|---|---|---|---|
| `shop.admin` | `Password1!` | ecommerce-admin (ADMIN, USER) | Everything |
| `shop.customer` | `Password1!` | ecommerce-user (USER) | Browse products, place and view orders |
| anyone who registers | their choice | ecommerce-user (USER) | Same as shop.customer |

Client: `ecommerce-app`, secret `3f6c2b8e-9d41-4a7e-b5c0-7e2a91d4f863`. Access tokens last 30 minutes.

## Access rules

| Endpoint | USER | ADMIN |
|---|---|---|
| `GET /api/products`, `GET /api/products/{id}` | yes | yes |
| `POST`, `PUT`, `DELETE /api/products...` | 403 | yes |
| `GET /api/orders`, `GET /api/orders/{id}`, `GET /api/orders/{id}/details` | yes | yes |
| `POST /api/orders`, `PUT /api/orders/{id}` | yes | yes |
| `PATCH /api/orders/{id}/status`, `DELETE /api/orders/{id}` | 403 | yes |
| any endpoint without a valid token | 401 | 401 |

## Try it with curl

```bash
# 1. Get a token (password grant, straight to Keycloak)
TOKEN=$(curl -s -u ecommerce-app:3f6c2b8e-9d41-4a7e-b5c0-7e2a91d4f863 \
  -d grant_type=password -d username=shop.customer -d 'password=Password1!' \
  http://keycloak:8080/auth/realms/ecommerce/protocol/openid-connect/token | jq -r .access_token)

# 2. No token: 401
curl -i http://localhost:8072/api/products

# 3. With the token: 200
curl -H "Authorization: Bearer $TOKEN" http://localhost:8072/api/products

# 4. Place an order with only productId and quantity. The order service fetches the
#    name and price from the product service, forwarding the same token.
curl -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"customerEmail":"alice.nguyen@example.com","items":[{"productId":1,"quantity":2}]}' \
  http://localhost:8072/api/orders

# 5. Customers cannot delete orders: 403
curl -i -X DELETE -H "Authorization: Bearer $TOKEN" http://localhost:8072/api/orders/1
```

## Registration and password reset

1. Open http://keycloak:8080/auth/realms/ecommerce/account and click **Sign In**.
2. **Register:** click **Register**, fill in the form and submit. You land in the account console as the new user, who already has the customer role.
3. **Password reset:** sign out, click **Sign In**, then **Forgot Password?**, and enter the username or email.
4. Open http://localhost:8025. Mailpit shows the reset email from SFWE 510 Shop. Click the link and set a new password.
5. Use the new credentials with the password grant (Postman folder 5).

## Postman

Import `postman/DillonKorey_Phase2_Postman.json` and run the folders in order:

1. Service discovery and gateway
2. Authentication (tokens, 401 without or with a forged token)
3. Authorization (403 for customers, 201 and 204 for the admin)
4. Bearer token across services (order calls product with the caller's token)
5. Registered user (set `new_user` and `new_password` to the account you registered first)

From the command line: `npx newman run postman/DillonKorey_Phase2_Postman.json --folder "2. Authentication"`. Each folder also runs on its own: a collection-level pre-request script fetches the admin and customer tokens when folder 2 has not stored them yet.

`postman/DillonKorey_Phase1_Postman.json` is the Phase 1 collection. It called the services directly without tokens, so it no longer works against Phase 2.

## Stress test (scalability and resilience)

The Gatling simulation in `stress-test/` logs in each virtual user through Keycloak, then loops for 90 seconds: list products, view a product, place an order (order calls product), and view the order details (order calls product again). Every call goes through the gateway with a bearer token. It passes if at least 95% of requests succeed and the 95th percentile stays under 2 seconds.

```bash
./stress-test/run.sh                                   # 50 users
./stress-test/run.sh -Dusers=150 -DdurationSeconds=120 # heavier run
```

It runs in a Maven container on the Docker network, so only Docker is needed. The HTML report opens from `stress-test/target/gatling/`.

**Scalability:** run once with one instance of each service, then scale and run again:

```bash
cd docker
docker compose up -d --scale product-service=3 --scale order-service=2
```

The new instances register with Eureka (check http://localhost:8070) and the gateway starts sending them traffic within a few seconds, with no configuration change. Compare the two reports' throughput and response times.

**Resilience:** start a run, and while it is going stop one product instance:

```bash
docker stop $(docker ps -q -f name=product-service | head -n 1)
```

Eureka drops it, the gateway retries GETs on another instance, and the order service retries its catalog calls before the circuit breaker would open. The report should still show at least 95% success. The breaker's state is visible in the order service's health output: `docker compose exec order-service curl -s localhost:8082/actuator/health`.

## Project layout

| Folder | Contents |
|---|---|
| `config-server/` | Spring Cloud Config Server; all service config in `src/main/resources/config/` |
| `eureka-server/` | Service discovery registry |
| `gateway-server/` | Spring Cloud Gateway: routes, retry filter, token logging filter |
| `product-service/` | Catalog context, Keycloak resource server |
| `order-service/` | Ordering context, Keycloak resource server, calls the catalog with the caller's token |
| `stress-test/` | Gatling simulation and `run.sh` |
| `docker/` | `docker-compose.yml`, database init scripts, `keycloak/ecommerce-realm.json` |
| `postman/` | Postman collections for Phase 1 and Phase 2 |
| `docs/` | Canonical model and the Phase 2 security design |

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| 401 with a fresh token | The token was requested from `localhost:8080`, so its issuer does not match. Use `http://keycloak:8080` and check the hosts entry. |
| Token request returns 401 `unauthorized_client` | Wrong client secret. |
| 503 from the gateway right after startup | Services take 30 to 60 seconds to register with Eureka. Wait, or check http://localhost:8070. |
| Keycloak page not loading for the first minute | Normal on Apple Silicon (amd64 image under emulation). |
| No reset email in Mailpit | Use the realm's login page (`/realms/ecommerce/...`), not the master admin console, and check the user has an email address. |
| Registered users or changes vanish | `docker compose down -v` deletes Keycloak's data and re-imports the realm file. Use `docker compose stop` / `start` to keep them. |
