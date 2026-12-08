# inventory-service

[![CI](https://github.com/pati97084-lgtm/inventory-service/actions/workflows/ci.yml/badge.svg)](https://github.com/pati97084-lgtm/inventory-service/actions/workflows/ci.yml)

A lightweight REST API for tracking products and stock levels. Stock changes
are recorded as adjustments with a reason, so every movement has an audit
trail, and products that fall to their reorder level are flagged.

It runs on the HTTP server built into the JDK and has **no runtime
dependencies**. The jar is small, starts fast and handles each request on a
virtual thread (Java 21).

## Features

- CRUD for products with SKU uniqueness and input validation
- Stock adjustments (`+` received, `-` sold/damaged) that can never take stock below zero
- Adjustment history per product
- Low-stock filter and inventory summary (units, stock value, items to reorder)
- Consistent JSON error responses, with every validation problem listed
- Request logging, health check endpoint, Docker image, CI

## Tech

- Java 21 (records, sealed interfaces, pattern matching `switch`, virtual threads)
- `com.sun.net.httpserver` with a small router and a hand-written JSON parser/serializer
- JUnit 5 unit tests plus integration tests against a real server on a random port
- Maven, Docker, GitHub Actions

## Getting started

Requirements: Java 21+ and Maven 3.9+.

```bash
mvn package
java -jar target/inventory-service.jar
```

The service listens on port `8080`; set the `PORT` environment variable to change it.

### With Docker

```bash
docker build -t inventory-service .
docker run --rm -p 8080:8080 inventory-service
```

## API

| Method   | Path                                 | Description                                   |
|----------|--------------------------------------|-----------------------------------------------|
| `GET`    | `/health`                            | Liveness check                                |
| `GET`    | `/api/products`                      | List products (`?lowStock=true` to filter)    |
| `POST`   | `/api/products`                      | Create a product                              |
| `GET`    | `/api/products/{id}`                 | Get one product                               |
| `PATCH`  | `/api/products/{id}`                 | Update name, reorder level or price           |
| `DELETE` | `/api/products/{id}`                 | Delete a product and its history              |
| `GET`    | `/api/products/{id}/adjustments`     | Stock adjustment history                      |
| `POST`   | `/api/products/{id}/adjustments`     | Add or remove stock                           |
| `GET`    | `/api/inventory/summary`             | Totals across all products                    |

### Examples

Create a product:

```bash
curl -s -X POST localhost:8080/api/products \
  -H 'Content-Type: application/json' \
  -d '{"sku": "cbl-usb-c", "name": "USB-C Cable 1m", "quantity": 40, "reorderLevel": 10, "unitPrice": 7.99}'
```

```json
{"id":1,"sku":"CBL-USB-C","name":"USB-C Cable 1m","quantity":40,"reorderLevel":10,"needsReorder":false,
 "unitPrice":7.99,"stockValue":319.60,"createdAt":"2026-12-07T20:40:12.780Z","updatedAt":"2026-12-07T20:40:12.780Z"}
```

Record a sale of 35 units:

```bash
curl -s -X POST localhost:8080/api/products/1/adjustments \
  -H 'Content-Type: application/json' \
  -d '{"delta": -35, "reason": "Order #2041"}'
```

```json
{"productId":1,"delta":-35,"reason":"Order #2041","resultingQuantity":5,"timestamp":"2026-12-07T20:40:12.812Z"}
```

List what needs reordering:

```bash
curl -s 'localhost:8080/api/products?lowStock=true'
```

### Validation rules

| Field          | Rule                                                        |
|----------------|-------------------------------------------------------------|
| `sku`          | Required, 2–32 letters, digits or dashes; stored upper-case; unique |
| `name`         | Required, at most 120 characters                            |
| `quantity`     | Whole number ≥ 0 (default 0); change it later via adjustments |
| `reorderLevel` | Whole number ≥ 0 (default 0)                                |
| `unitPrice`    | Required, ≥ 0, at most 2 decimal places                     |

### Errors

Errors always have the same shape:

```json
{"status":400,"error":"Validation failed","details":["name is required","unitPrice is required"]}
```

| Status | When                                                        |
|--------|-------------------------------------------------------------|
| `400`  | Malformed JSON, wrong field types, validation failures       |
| `404`  | Unknown product or path                                     |
| `405`  | Path exists but not for this method (`Allow` header is set) |
| `409`  | Duplicate SKU, or removing more stock than is on hand        |
| `413`  | Request body larger than 1 MB                               |

## Project layout

```
src/main/java/io/github/pati97084/inventory/
├── Application.java   Wiring and server startup
├── domain/            Product and StockAdjustment records
├── repository/        Storage interface and in-memory implementation
├── service/           Business rules, validation and service exceptions
├── http/              Router, request/response types, JSON body access, server handler
├── web/               REST controller and exception-to-status mapping
└── json/              JSON parser and serializer
```

Storage sits behind the `ProductRepository` interface, so the in-memory
implementation can be swapped for a database-backed one without touching the
service or HTTP layers.

## Running the tests

```bash
mvn test
```

## License

[MIT](LICENSE)
