# 🛡️ RateGuard — Distributed API Rate Limiter

**RateGuard** is a distributed API rate-limiting microservice system built with **Java 21**, **Spring Boot 3**, **Spring Cloud Gateway**, and **Redis**. It acts as a resilient shield in front of backend APIs to prevent traffic spikes, bot abuse, and DDoS attacks using the **Token Bucket Algorithm**.

---

## 🎯 What Problem Does This Solve?

* **Without Rate Limiter:** A sudden burst of traffic (or a malicious script) sends thousands of requests per second, overwhelming backend servers and crashing databases.
* **With RateGuard:** Every client IP gets a virtual bucket of tokens. Requests within quota pass smoothly; requests exceeding quota receive an instant `HTTP 429 Too Many Requests`, keeping backend infrastructure healthy and responsive.

---

## 🏗️ Architecture & How It Works

```mermaid
graph LR
    Client[📱 Client / User] -->|1. GET /api/products| Gateway[🚪 API Gateway :8080]
    Gateway -->|2. Route Request| Limiter[⚡ Rate Limiter :8082]
    Limiter <-->|3. Atomic Token Check| Redis[(🧠 Redis :6379)]
    Limiter -->|4a. Allowed: 200 OK| Backend[📦 Product Service :8081]
    Limiter -->|4b. Denied: 429 Blocked| Gateway
```

### The 4 Microservices:
1. **API Gateway (Port 8080)**: Single entry point for all incoming client traffic. Routes `/api/**` endpoints to the Rate Limiter Service.
2. **Rate Limiter Service (Port 8082)**: Evaluates the client's IP address against Redis token buckets and proxies authorized requests to the backend.
3. **Product Service (Port 8081)**: Protected backend microservice delivering product catalog data.
4. **Redis (Port 6379)**: In-memory distributed store executing atomic Lua scripts for sub-millisecond, thread-safe token verification.

---

## ⚡ The Algorithm: Token Bucket Explained

1. **Bucket Capacity**: Each client IP receives a bucket holding a maximum of **10 tokens**.
2. **Refill Rate**: Tokens refill continuously at a constant speed (default: **10 tokens per minute**).
3. **Token Consumption**:
   * Each HTTP request requires **1 token**.
   * If $\text{tokens} \ge 1$: 1 token is subtracted $\rightarrow$ **Request Allowed (HTTP 200)**.
   * If $\text{tokens} < 1$: No token is subtracted $\rightarrow$ **Request Denied (HTTP 429)**.
4. **Concurrency Safety**: The check-and-consume calculation runs inside **Redis using a Lua script**, ensuring atomic execution across distributed servers without race conditions.
5. **Fault Tolerance**: Integrated with **Resilience4j Circuit Breakers**. If Redis experiences downtime, the system fails open so legitimate users are not blocked.

---

## 🚀 Quick Start

### Prerequisites
* **Java 21+** installed
* **Docker & Docker Compose** installed

---

### Option A: Running with Docker (Recommended)

1. **Package the microservices:**
   ```bash
   chmod +x ./api-gateway/mvnw ./product-service/mvnw ./rate-limiter-service/mvnw
   ./api-gateway/mvnw -f api-gateway/pom.xml clean package -DskipTests
   ./product-service/mvnw -f product-service/pom.xml clean package -DskipTests
   ./rate-limiter-service/mvnw -f rate-limiter-service/pom.xml clean package -DskipTests
   ```

2. **Start all containers:**
   ```bash
   docker compose up --build -d
   ```

All 4 services will start in the background:
* **API Gateway**: `http://localhost:8080`
* **Product Service**: `http://localhost:8081`
* **Rate Limiter**: `http://localhost:8082`
* **Redis**: `localhost:6379`

3. **Stop the containers:**
   ```bash
   docker compose down
   ```

---

### Option B: Running Locally (Without Docker)

1. **Start Redis:**
   ```bash
   docker run --name my-redis -p 6379:6379 -d redis
   ```

2. **Start each service (in 3 separate terminals):**
   ```bash
   # Terminal 1: Product Service
   cd product-service && ./mvnw spring-boot:run

   # Terminal 2: Rate Limiter Service
   cd rate-limiter-service && ./mvnw spring-boot:run

   # Terminal 3: API Gateway
   cd api-gateway && ./mvnw spring-boot:run
   ```

---

## 🧪 Testing Rate Limiting

### 1. Send a Single Request (Should Succeed)
```bash
curl -i http://localhost:8080/api/products
```
**Response:**
```http
HTTP/1.1 200 OK
Content-Type: text/plain;charset=UTF-8

Success! Here are the products.
```

### 2. Send a Quick Burst of 11 Requests (Testing Throttling)
Simulate a burst from your IP using a simple loop:

```bash
# Linux / macOS (Bash)
for i in {1..11}; do curl -s -o /dev/null -w "Request $i: HTTP %{http_code}\n" http://localhost:8080/api/products; done
```

**Expected Output:**
```text
Request 1: HTTP 200
Request 2: HTTP 200
Request 3: HTTP 200
Request 4: HTTP 200
Request 5: HTTP 200
Request 6: HTTP 200
Request 7: HTTP 200
Request 8: HTTP 200
Request 9: HTTP 200
Request 10: HTTP 200
Request 11: HTTP 429  <-- Rate limit enforced!
```

---

## 📊 Performance Benchmarking (k6)

To test the system under high concurrent load (100 virtual users):

```bash
# Install k6 (if not already installed)
# macOS: brew install k6 | Linux: sudo apt install k6

# Run the load test script
k6 run load-testing/benchmark.js
```

---

## ⚙️ Configuration Options

Customize rate-limiting parameters via environment variables or in `rate-limiter-service/src/main/resources/application.yml`:

| Property / Env Variable | Default | Description |
| :--- | :--- | :--- |
| `RATE_LIMITER_BUCKET_CAPACITY` | `10` | Maximum tokens a client can accumulate in their bucket |
| `RATE_LIMITER_REFILL_RATE_PER_MINUTE` | `10.0` | Number of tokens refilled per minute |
| `SPRING_DATA_REDIS_HOST` | `localhost` | Hostname of the Redis instance |
| `PRODUCT_SERVICE_URL` | `http://localhost:8081` | URL of the protected downstream backend service |
| `RATE_LIMITER_SERVICE_URL` | `http://localhost:8082` | URL of the rate limiter target for the API Gateway |

---

## 📁 Project Structure

```text
├── api-gateway/            # Spring Cloud Gateway (Port 8080)
│   ├── src/main/java/com/dev/apigateway/
│   └── src/main/resources/application.yml
├── rate-limiter-service/   # Core Rate Limiting Microservice (Port 8082)
│   ├── src/main/java/com/dev/ratelimiterservice/
│   │   ├── config/         # Redis & RateLimiter Properties
│   │   ├── controller/     # RateLimiterController (WebClient proxy)
│   │   └── service/        # RedisRateLimiterService (Resilience4j + Lua)
│   └── src/main/resources/scripts/check_and_consume.lua
├── product-service/        # Protected Mock Resource (Port 8081)
│   ├── src/main/java/com/dev/productservice/
│   └── src/main/resources/application.properties
├── load-testing/           # k6 Performance Benchmark Scripts
│   └── benchmark.js
├── docker-compose.yml      # Multi-container orchestration configuration
└── README.md               # Main project documentation
```

---

## 🛠️ Technology Stack

* **Language**: Java 21 (LTS)
* **Framework**: Spring Boot 3.5.5
* **Distributed Cache**: Redis (Spring Data Redis)
* **Atomicity**: Redis Lua Scripting
* **Resilience & Fault Tolerance**: Resilience4j (Circuit Breaker & Retry)
* **Containerization**: Docker & Docker Compose
* **Load Testing**: k6
