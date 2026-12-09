# SFWE 510 E-Commerce Microservices (Phase 3: Deployment)

A product catalog and customer orders, built as two Spring Boot microservices behind a Spring Cloud Gateway. Keycloak handles authentication, authorization, user registration and password reset. Eureka handles service discovery. A Gatling stress test drives authenticated traffic through the gateway to show scalability and resilience.

Phase 1 (canonical model, Docker, dev and prod profiles) is unchanged underneath. See `docs/CANONICAL_MODEL.md`. The design for Phase 2 is in `docs/PHASE2_SECURITY.md`.

## Phase 3: deployed to the cloud, with messaging and tracing

| Requirement | How it is done |
|---|---|
| Deployed to the cloud | The whole stack runs on a cloud VM with Docker Compose. The demo deployment is a GitHub Codespaces VM (4 cores, 16 GB) created from the `phase-3` branch, with the gateway, Keycloak, Eureka and Zipkin ports published on public HTTPS addresses. `deploy/cloud-init.sh` does the same on a plain Ubuntu VM (AWS EC2, DigitalOcean, Azure and similar): installs Docker, clones this repo, builds every image from source and starts the system. |
| Messaging | Kafka (Spring Cloud Stream). When a customer places an order, order-service publishes `ORDER_PLACED` to the `orderEvents` topic. product-service consumes it (consumer group `productGroup`) and reserves the stock, so the two contexts stay decoupled: the order is saved even if the catalog is busy, and the catalog catches up from Kafka. |
| Trace collection and visualization | Spring Cloud Sleuth in the gateway and both services, sampling every request, reporting to Zipkin. One order is one trace: gateway, order-service, the order-to-product call (token propagated), the Kafka publish and the product-service consumer. The gateway returns the trace ID in the `X-Trace-Id` response header. |
| Under a stress test | The Gatling simulation in `stress-test/` drives authenticated load (token, browse, place orders, read order details) against the deployed system while Zipkin records the traces and Kafka carries an event per order. |

### Deploy to GitHub Codespaces (the host used for the demo)

Needs the GitHub CLI with the `codespace` scope (`gh auth refresh -h github.com -s codespace`).

```bash
# 1. Create a 4-core, 16 GB codespace from the phase-3 branch. The command prints its name.
gh codespace create -R koreydillon/sfwe510-ecommerce -b phase-3 -m standardLinux32gb --idle-timeout 240m

# 2. Build and start the system inside it. The first build takes about 10 minutes.
gh codespace ssh -c <name> -- 'echo "127.0.0.1 keycloak" | sudo tee -a /etc/hosts
  cd /workspaces/sfwe510-ecommerce/docker && docker compose up --build -d'

# 3. Publish the four client-facing ports. If the ports are not listed yet (gh codespace ports -c <name>),
#    run this once and stop it with Ctrl+C: gh codespace ports forward 8072:18072 8080:18080 8070:18070 9411:19411 -c <name>
gh codespace ports visibility 8072:public 8080:public 8070:public 9411:public -c <name>
```

Each port gets its own public HTTPS address, `https://<name>-<port>.app.github.dev`:

- API through the gateway: `https://<name>-8072.app.github.dev/api/products`
- Tokens: `https://<name>-8080.app.github.dev/auth/realms/ecommerce/protocol/openid-connect/token`
- Zipkin: `https://<name>-9411.app.github.dev/zipkin/`
- Eureka: `https://<name>-8070.app.github.dev`

Import `postman/DillonKorey_Phase3_Postman.json` and set the gateway, keycloak, eureka and zipkin variables to those four addresses (replace the whole `http://CLOUD_HOST:<port>` value). GitHub terminates TLS in front of the ports; the services themselves are unchanged. In the commands further down, the repo is at `/workspaces/sfwe510-ecommerce` in a codespace.

### Deploy to a plain cloud VM

1. Create an Ubuntu 22.04 or 24.04 VM with 4 vCPUs and 16 GB of memory (for example AWS EC2 `t3.xlarge`) and a 30 GB disk.
2. Allow inbound TCP 22, 8072 (gateway), 8080 (Keycloak tokens), 9411 (Zipkin) and 8070 (Eureka dashboard).
3. Pass `deploy/cloud-init.sh` as the VM's user data, or SSH in and run `sudo bash deploy/cloud-init.sh`. The first build takes about 10 minutes.
4. Point clients at `http://<public-ip>`:
   - API through the gateway: `http://<public-ip>:8072/api/products`
   - Tokens: `http://<public-ip>:8080/auth/realms/ecommerce/protocol/openid-connect/token`
   - Zipkin: `http://<public-ip>:9411/zipkin/`
   - Eureka: `http://<public-ip>:8070`
5. Import `postman/DillonKorey_Phase3_Postman.json` and replace `CLOUD_HOST` in the gateway, keycloak, eureka and zipkin variables with the public address.

The realm's frontend URL is `http://keycloak:8080/auth`, so every token carries that issuer whether it was requested from the public address or from inside the Docker network, and the services accept it. The realm allows plain HTTP for this course deployment; a production deployment would put TLS in front of the gateway and Keycloak.

### Stress test on the deployed system

On the VM (in a codespace the repo is at `/workspaces/sfwe510-ecommerce` instead of `/opt/sfwe510-ecommerce`):

```bash
cd /opt/sfwe510-ecommerce/stress-test
./run.sh -Dusers=50 -DdurationSeconds=60
```

Then open Zipkin, pick `order-service`, and look at any `post /api/orders` trace, or follow the Kafka message on the VM:

```bash
docker compose -f /opt/sfwe510-ecommerce/docker/docker-compose.yml exec kafka \
  /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic orderEvents --from-beginning
```

### Phase 3 ports

| Component | Port | Notes |
|---|---|---|
| zipkin | 9411 | Trace UI and API |
| kafka | none | Reachable only inside the Docker network as `kafka:9092` |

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
