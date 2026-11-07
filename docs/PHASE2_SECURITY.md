# Phase 2: Security, Discovery and Resilience

## Deployment

```mermaid
flowchart LR
    client["Client<br/>Postman, browser, Gatling"]
    subgraph docker["Docker network: ecommerce-backend"]
        gw["gateway-server :8072<br/>routes, retry, token logging"]
        kc["Keycloak :8080<br/>realm ecommerce"]
        mail["Mailpit :8025<br/>SMTP 1025"]
        eu["eureka-server :8070"]
        cfg["config-server :8071"]
        subgraph catalog["Catalog context"]
            ps1["product-service"]
            ps2["product-service (replica)"]
            pdb[("product-db")]
        end
        subgraph ordering["Ordering context"]
            os1["order-service"]
            odb[("order-db")]
        end
    end
    client -- "1. password grant" --> kc
    client -- "2. Bearer token" --> gw
    gw -- "lb://product-service" --> ps1
    gw -- "lb://product-service" --> ps2
    gw -- "lb://order-service" --> os1
    os1 -- "3. same Bearer token<br/>(KeycloakRestTemplate)" --> gw
    ps1 --> pdb
    ps2 --> pdb
    os1 --> odb
    kc -- "reset email" --> mail
    gw -. register / lookup .-> eu
    ps1 -. register .-> eu
    ps2 -. register .-> eu
    os1 -. register .-> eu
    cfg -. config .-> gw
    cfg -. config .-> ps1
    cfg -. config .-> os1
```

Only the gateway, Keycloak and Mailpit face the client. The services and their databases have no host ports.

## Authentication

Keycloak 11.0.2 is the identity provider. The realm `ecommerce` is imported at startup from `docker/keycloak/ecommerce-realm.json`.

1. The client sends the user's credentials plus the client ID and secret of `ecommerce-app` to Keycloak's token endpoint (OAuth2 password grant).
2. Keycloak returns a signed JWT access token valid for 30 minutes.
3. The client sends `Authorization: Bearer <token>` with every API call to the gateway.
4. Each service is a bearer-only Keycloak resource server. It checks the token's signature against the realm's public key, its expiry and its issuer. A missing, expired or forged token gets 401.

The issuer is the URL the token was requested from, so clients and services must both use `http://keycloak:8080`. That is why the hosts file maps `keycloak` to 127.0.0.1.

## Authorization

| Keycloak object | Name | Contains |
|---|---|---|
| Client role | `ADMIN`, `USER` on `ecommerce-app` | What `@RolesAllowed` checks |
| Realm role | `ecommerce-admin` | Composite: client roles ADMIN and USER |
| Realm role | `ecommerce-user` | Composite: client role USER; default role for new users |

Authorization is role-based only. Keycloak's authorization services (resource server policies) are switched off on `ecommerce-app`; Keycloak 11 cannot import their default JavaScript policy with script upload disabled, and the services never consult them.

The services set `keycloak.use-resource-role-mappings=true`, so they read roles from `resource_access.ecommerce-app.roles` in the token. `SimpleAuthorityMapper` adds the `ROLE_` prefix, and `@EnableGlobalMethodSecurity(jsr250Enabled = true)` turns on `@RolesAllowed`. A valid token without the required role gets 403.

## Registration and password reminder

Both are Keycloak realm settings, so no service code is involved:

- `registrationAllowed: true` adds a **Register** link to the realm's login page. New users receive the realm default role `ecommerce-user`.
- `resetPasswordAllowed: true` adds **Forgot Password?**. Keycloak emails a single-use link through the realm's SMTP server, which is Mailpit (`mailpit:1025`). Mailpit's web inbox at http://localhost:8025 shows the email.

## Bearer token passed across services

`POST /api/orders` accepts only `productId` and `quantity` per line. The order service then calls `GET /api/products/{id}` to fill in the SKU, name and current price, so a client cannot set its own prices. `GET /api/orders/{id}/details` does the same for every product in an order.

- The call goes to `http://gateway-server:8072/api/products/{id}`, not straight to the product service, so it gets the same routing and load balancing as any client call.
- `KeycloakRestTemplate` adds `Authorization: Bearer <token>` using the token of the user who called the order service.
- The gateway forwards the header unchanged. Its `TokenLoggingFilter` logs the user name from the token for each route, which shows the same user on both hops.
- The product service validates the token and applies its own `@RolesAllowed` rules. The details response includes `requestedBy`, the user the token belongs to.

## Service discovery

- Every service and the gateway register with Eureka on startup (`preferIpAddress: true`, so each replica registers its own container IP) and send heartbeats.
- The gateway routes `/api/products/**` to `lb://product-service` and `/api/orders/**` to `lb://order-service`. `lb://` means: look the service ID up in Eureka and load-balance across the healthy instances.
- The gateway refreshes its registry copy every 5 seconds, and Eureka evicts silent instances every 5 seconds with self-preservation off, so scaling up or stopping a replica takes effect quickly.
- No component has another service's host or port in its configuration.

## Scalability and resilience

| Mechanism | Where | Effect |
|---|---|---|
| Horizontal scaling | `docker compose up --scale` | Replicas register with Eureka and receive traffic with no config change |
| Client-side load balancing | Gateway (`lb://`) | Spreads requests across all registered replicas |
| Retry on GET | Gateway default filter | A request that hits a stopped replica is retried on another one |
| Retry | Order service, `@Retry` on `ProductClient.getProduct` | Retries connection errors and 5xx from the catalog up to 3 times |
| Circuit breaker | Order service, `@CircuitBreaker` on the same call | Opens at 50% failures over the last 10 calls and fails fast for 10 seconds |
| Fallback | Order service | If the catalog is down, an order that carries its own product snapshot is still accepted; otherwise 503 with a clear message |

The order service imports the Resilience4j 1.5.0 BOM ahead of the Spring Cloud Hoxton.SR1 BOM, because Hoxton pins a few Resilience4j modules to 1.1.0, which does not start with the 1.5.0 Spring Boot starter.

The Gatling simulation (`stress-test/`) applies authenticated load through the gateway while replicas are added or stopped, and asserts at least 95% success with a 95th percentile under 2 seconds.
