# CartNova Order Service

The Order Service is a Spring Boot REST API responsible for creating, managing, tracking, and cancelling customer orders in the CartNova e-commerce platform.

## Technology Stack

- Java 17
- Spring Boot 3.5
- Maven
- Spring Web
- Spring Validation
- Spring Boot Actuator
- JUnit 5
- Docker

## Project Structure

```text
order-service/
├── src/
│   ├── main/
│   │   ├── java/com/cartnova/order/
│   │   │   ├── controller/
│   │   │   │   └── OrderController.java
│   │   │   ├── model/
│   │   │   │   ├── CreateOrderRequest.java
│   │   │   │   ├── Order.java
│   │   │   │   ├── OrderItem.java
│   │   │   │   └── OrderStatus.java
│   │   │   ├── service/
│   │   │   │   └── OrderService.java
│   │   │   └── OrderServiceApplication.java
│   │   └── resources/
│   │       └── application.yml
│   └── test/
│       └── java/com/cartnova/order/
│           └── OrderServiceApplicationTests.java
├── .dockerignore
├── .gitignore
├── Dockerfile
├── pom.xml
└── README.md
```

## API Endpoints

Base path: `/api/orders`

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/orders` | Create a new order |
| GET | `/api/orders` | Retrieve all orders |
| GET | `/api/orders/{orderId}` | Retrieve an order by ID |
| PATCH | `/api/orders/{orderId}/status` | Update order status |
| PATCH | `/api/orders/{orderId}/cancel` | Cancel an order |

### Create Order Example

**Request:**

```json
{
  "customerId": "CUST-1001",
  "items": [
    {
      "productId": "PROD-101",
      "productName": "Wireless Mouse",
      "quantity": 2,
      "unitPrice": 499.00
    },
    {
      "productId": "PROD-102",
      "productName": "Mechanical Keyboard",
      "quantity": 1,
      "unitPrice": 1499.00
    }
  ]
}
```

### Update Order Status Example

**PATCH** `/api/orders/{orderId}/status`

```json
{
  "status": "CONFIRMED"
}
```

Supported statuses:

- CREATED
- CONFIRMED
- PROCESSING
- SHIPPED
- DELIVERED
- CANCELLED

## Health Endpoint

Spring Boot Actuator exposes the health endpoint at:

```text
GET /api/orders/actuator/health
```

## Run Locally

Requirements:

- Java 17
- Maven 3.9+

Run tests and package the application:

```bash
mvn clean verify
```

Run the application:

```bash
mvn spring-boot:run
```

The service listens on port `8081`.

## Docker

Build the image:

```bash
docker build -t cartnova-order-service:local .
```

Run the container:

```bash
docker run -d \
  --name cartnova-order-service \
  -p 8081:8081 \
  cartnova-order-service:local
```

Check health:

```bash
curl http://localhost:8081/api/orders/actuator/health
```

## Current Storage

The initial implementation uses an in-memory concurrent map for order storage.

**Important:** Orders are not persisted across application restarts. Database integration can be introduced in a later development phase.

## CI/CD Integration

The service is intended to integrate with the CartNova DevOps platform:

- Jenkins for CI/CD orchestration
- Maven for build and unit testing
- SonarQube for code quality analysis
- Trivy for vulnerability scanning
- Docker for containerization
- Amazon ECR for image storage
- Kubernetes and Helm for deployment
- Prometheus and Grafana for monitoring

---

**Project:** CartNova  
**Component:** Order Service  
**Version:** 1.0.0
