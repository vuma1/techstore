# TechStore SOA

Website bán đồ công nghệ xây dựng theo kiến trúc hướng dịch vụ (SOA): Java 21, Spring Boot, REST, Google OAuth 2.0 (OIDC), JWT, Swagger/OpenAPI và Docker Compose. Giao diện tiếng Việt hỗ trợ xem chi tiết/tìm kiếm sản phẩm, lọc danh mục & tồn kho, sắp xếp, giỏ hàng có thanh tiến trình miễn phí giao hàng, đăng nhập nhanh bằng tài khoản Google (Gmail), đặt hàng và hủy đơn.

## Kiến trúc

```text
Trình duyệt
    │
    ▼
Nginx gateway :8080 ── giao diện tĩnh + định tuyến /api/*
    ├── identity-service :8081  ── Stateless Google OAuth (JWKS) → phát hành JWT nội bộ (không dùng DB)
    ├── catalog-service  :8082  ── danh mục, tìm kiếm, lọc/sắp xếp, 24 sản phẩm mẫu
    ├── inventory-service:8085  ── tồn kho, giữ và hoàn số lượng sản phẩm (nội bộ)
    ├── order-service    :8083  ── đơn hàng, phí ship, điều phối & hoàn kho (Saga)
    └── payment-service  :8084  ── thanh toán mô phỏng, chống xử lý lặp (idempotent)
```

Hệ thống gồm **5 service nghiệp vụ Spring Boot** và 1 Nginx API Gateway:

- **`identity-service` hoàn toàn không dùng cơ sở dữ liệu (Stateless Token Broker):** Nhận Google ID Token từ Google Identity Services trên trình duyệt, xác thực chữ ký RS256 trực tiếp với JWKS của Google (`https://www.googleapis.com/oauth2/v3/certs`), kiểm tra `iss`, `aud` (`GOOGLE_CLIENT_ID`), `exp` và `email_verified`, sau đó cấp JWT HS256 nội bộ cho các service khác xác thực độc lập.
- **`catalog-service`, `inventory-service`, `order-service`, `payment-service`:** Mỗi service có cơ sở dữ liệu H2 và Docker volume riêng (Database-per-service).
- **Phí giao hàng:** Miễn phí cho đơn từ `2.000.000₫`, phí tiêu chuẩn `30.000₫` cho đơn dưới `2.000.000₫`.
- **Điều phối & bù trừ (Saga):** `order-service` gọi `inventory-service` giữ kho → lấy giá từ `catalog-service` → gọi `payment-service`. Nếu thanh toán thất bại hoặc người dùng hủy đơn, `order-service` tự động gọi `inventory-service` hoàn tồn kho.

## Cấu hình Google OAuth & Chạy bằng Docker

### Bước 1: Tạo Google OAuth Client ID (chỉ mất ~1 phút)
1. Truy cập [Google Cloud Console → Credentials](https://console.cloud.google.com/apis/credentials).
2. Chọn **Create Credentials** → **OAuth client ID** (nếu lần đầu, chọn *Configure Consent Screen* → loại *External*, điền tên app `TechStore` và email của bạn).
3. Chọn **Application type:** `Web application`.
4. Ở mục **Authorized JavaScript origins**, nhấn **Add URI** và thêm:
   - `http://localhost:8080`
   - `http://localhost`
5. Nhấn **Create** và sao chép mã **Client ID** (có dạng `xxx.apps.googleusercontent.com`).

### Bước 2: Điền `GOOGLE_CLIENT_ID` và khởi chạy
Tạo (hoặc mở) file `.env` tại thư mục gốc `TechStoreSOA` (theo mẫu `.env.example`):

```env
GOOGLE_CLIENT_ID=xxx.apps.googleusercontent.com
```

Sau đó mở PowerShell tại thư mục `TechStoreSOA`:

```powershell
docker compose up -d --build
```

Mở [http://localhost:8080](http://localhost:8080), bấm biểu tượng Tài khoản ở góc phải để **Đăng nhập bằng Google** và đặt hàng.

### Swagger / OpenAPI

- Identity: [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html)
- Catalog: [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html)
- Inventory: [http://localhost:8085/swagger-ui.html](http://localhost:8085/swagger-ui.html)
- Orders: [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html)
- Payments: [http://localhost:8084/swagger-ui.html](http://localhost:8084/swagger-ui.html)

## Kiểm thử tự động (Unit Tests)

Chạy toàn bộ unit test trên cả 5 service:

```powershell
mvn test
```

(Hoặc chạy qua Docker nếu máy chưa cài Maven: `docker run --rm -v "${PWD}:/workspace" -w /workspace maven:3.9.9-eclipse-temurin-21 mvn -B test`)

## REST endpoints chính

| Service | Endpoint | Quyền |
|---|---|---|
| Identity | `GET /auth/config`, `POST /auth/google` | Công khai |
| Identity | `GET /auth/me` | JWT |
| Catalog | `GET /products` (`category`, `q`, `sort`, `minPrice`, `maxPrice`, `inStockOnly`), `GET /products/{id}`, `GET /categories` | Công khai |
| Inventory | `GET/POST/PUT/DELETE /internal/inventory/**` | Service token nội bộ; không proxy ra gateway |
| Orders | `POST /orders`, `GET /orders/mine`, `GET /orders/{id}`, `POST /orders/{id}/cancel` | JWT |
| Payments | `POST /payments/charge`, `GET /payments/mine` | JWT; không proxy ra public gateway |
