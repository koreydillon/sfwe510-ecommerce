# SFWE 510 Phase 1: E-Commerce Microservices

This system manages a product catalog and customer orders as two independent Spring Boot microservices, each with its own PostgreSQL database. A Spring Cloud Config Server supplies their configuration, and the active profile (dev or prod) is chosen at launch without editing any file.

## Prerequisites

- Java 11
- Maven 3.6 or newer
- Docker with Docker Compose v2 (`docker compose`)

Check them:

```bash
java -version
mvn -version
docker version
docker compose version
```

## Project Layout

| Folder              | Contents                                                              |
|---------------------|-----------------------------------------------------------------------|
| `config-server/`    | Spring Cloud Config Server. Config files live in `src/main/resources/config/` |
| `product-service/`  | Catalog context: products                                             |
| `order-service/`    | Ordering context: orders and order items                              |
| `docker/`           | `docker-compose.yml` and the database init scripts                    |
| `postman/`          | Postman collection                                                    |
| `docs/`             | `CANONICAL_MODEL.md`: bounded contexts, entities, and conventions     |

## Ports

| Component       | Host port | Notes                                         |
|-----------------|-----------|-----------------------------------------------|
| config-server   | 8071      | Health at `/actuator/health`                  |
| product-service | 8081      | `/api/products`, `/api/info`                  |
| order-service   | 8082      | `/api/orders`, `/api/info`                    |
| product-db      | 5433      | PostgreSQL, databases `productdb_dev` and `productdb_prod` |
| order-db        | 5434      | PostgreSQL, databases `orderdb_dev` and `orderdb_prod`     |

Database user and password are both `postgres`.

## Build

Each service is its own Maven project:

```bash
(cd config-server && mvn clean package)
(cd product-service && mvn clean package)
(cd order-service && mvn clean package)
```

The Docker images build from source, so this step is optional before running Compose.

## Run in Dev

```bash
cd docker
docker compose up --build
```

Dev uses the `_dev` databases, loads seed data (8 products, 3 orders), logs SQL, and logs `edu.arizona` at DEBUG.

## Run in Prod

```bash
cd docker
docker compose down
PROFILE=prod docker compose up --build
```

Prod uses the `_prod` databases, loads no seed data, does not log SQL, and logs `edu.arizona` at INFO.

Add `-d` to either command to run in the background, then follow logs with `docker compose logs -f product-service order-service`.

## Verify the Active Profile

Each service reports the profile it is running:

```bash
curl http://localhost:8081/api/info
curl http://localhost:8082/api/info
```

Dev returns:

```json
{"service":"product-service","profile":"dev","environment":"development","seedData":true}
```

Prod returns:

```json
{"service":"product-service","profile":"prod","environment":"production","seedData":false}
```

To compare what the config server hands out for each profile:

```bash
curl http://localhost:8071/product-service/dev
curl http://localhost:8071/product-service/prod
curl http://localhost:8071/order-service/dev
curl http://localhost:8071/order-service/prod
```

## API Quick Reference

Products (`http://localhost:8081`):

```bash
curl http://localhost:8081/api/products
curl "http://localhost:8081/api/products?category=BOOKS"
curl http://localhost:8081/api/products/1
curl -X POST http://localhost:8081/api/products -H "Content-Type: application/json" \
  -d '{"sku":"HOME-3002","name":"Linen Duvet Cover","price":159.00,"category":"HOME","stockQuantity":15}'
curl -X PUT http://localhost:8081/api/products/9 -H "Content-Type: application/json" \
  -d '{"sku":"HOME-3002","name":"Linen Duvet Cover","price":149.00,"category":"HOME","stockQuantity":12}'
curl -X DELETE http://localhost:8081/api/products/9
```

Orders (`http://localhost:8082`):

```bash
curl http://localhost:8082/api/orders
curl "http://localhost:8082/api/orders?customerEmail=alice.nguyen@example.com"
curl "http://localhost:8082/api/orders?status=SHIPPED"
curl http://localhost:8082/api/orders/1
curl -X POST http://localhost:8082/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"dana.lopez@example.com","items":[{"productId":2,"productSku":"ELEC-1002","productName":"27-inch 4K Monitor","unitPrice":329.00,"quantity":2}]}'
curl -X PUT http://localhost:8082/api/orders/4 -H "Content-Type: application/json" \
  -d '{"customerEmail":"dana.lopez@example.com","status":"CONFIRMED","items":[{"productId":2,"productSku":"ELEC-1002","productName":"27-inch 4K Monitor","unitPrice":329.00,"quantity":1}]}'
curl -X PATCH http://localhost:8082/api/orders/4/status -H "Content-Type: application/json" -d '{"status":"SHIPPED"}'
curl -X DELETE http://localhost:8082/api/orders/4
```

Replace `9` and `4` with the ids returned by your POST requests. `totalAmount` is always computed by the server. Errors in both services use the same body:

```json
{"timestamp":"2026-10-02T04:10:17.895407Z","status":404,"error":"Not Found","message":"Product 42 not found","path":"/api/products/42"}
```

## Postman

1. Open Postman and choose **Import**.
2. Select `postman/DillonKorey_Phase1_Postman.json`.
3. The collection defines `productBaseUrl`, `orderBaseUrl`, and `configBaseUrl`. Change them under the collection's **Variables** tab if your hosts differ.
4. Start the stack, then right-click the collection and choose **Run collection**. Keep the default order and click **Run**.

The folders run in order: Config Server, Products, Orders, Error Cases. Each request checks its expected status code. Create requests store the new id in a collection variable that the following GET, PUT, PATCH, and DELETE requests use, so the collection can be run repeatedly. The collection runs cleanly in either profile.

To run it from the command line instead:

```bash
docker run --rm --network host -v "$PWD/postman:/etc/newman" postman/newman run DillonKorey_Phase1_Postman.json
```

If your Docker setup does not support host networking, point the collection at the host instead:

```bash
docker run --rm -v "$PWD/postman:/etc/newman" postman/newman run DillonKorey_Phase1_Postman.json \
  --env-var productBaseUrl=http://host.docker.internal:8081 \
  --env-var orderBaseUrl=http://host.docker.internal:8082 \
  --env-var configBaseUrl=http://host.docker.internal:8071
```

## Stop and Reset

Stop the stack and keep the data:

```bash
cd docker
docker compose down
```

Stop the stack and delete both database volumes, so the next start creates fresh databases and reloads dev seed data:

```bash
cd docker
docker compose down -v
```
