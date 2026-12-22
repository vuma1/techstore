# TechStore SOA

Website bán đồ công nghệ xây dựng theo kiến trúc hướng dịch vụ (SOA): Java 21, Spring Boot, REST, JWT, Swagger/OpenAPI và Docker Compose. Giao diện tiếng Việt hỗ trợ xem chi tiết/tìm kiếm sản phẩm, lọc danh mục & tồn kho, sắp xếp, giỏ hàng có thanh tiến trình miễn phí giao hàng, đăng ký/đăng nhập, quản lý tài khoản, đặt hàng/hủy đơn và bảng điều khiển quản trị.

## Kiến trúc

```text
Trình duyệt
    │
    ▼
Nginx gateway :8080 ── giao diện tĩnh + định tuyến /api/*
    ├── identity-service :8081  ── tài khoản, BCrypt, phát hành JWT, quản trị user
    ├── catalog-service  :8082  ── danh mục, tìm kiếm, lọc/sắp xếp, 16 sản phẩm mẫu
    ├── inventory-service:8085  ── tồn kho, giữ và hoàn số lượng sản phẩm (nội bộ)
    ├── order-service    :8083  ── đơn hàng, phí ship, điều phối & hoàn kho (Saga)
    └── payment-service  :8084  ── thanh toán mô phỏng, chống xử lý lặp (idempotent)
```

Hệ thống có **5 service nghiệp vụ Spring Boot**, mỗi service có cơ sở dữ liệu H2 và Docker volume riêng; Nginx là API Gateway, không tính là service nghiệp vụ.

- **Catalog** quản lý thông tin sản phẩm (16 sản phẩm mẫu thuộc 6 danh mục) và danh mục; **Inventory** là nguồn dữ liệu tồn kho duy nhất.
- Khi đặt hàng, khách nhập người nhận, số điện thoại, địa chỉ và chọn thanh toán khi nhận hàng (`COD`) hoặc trực tuyến mô phỏng (`ONLINE_SIMULATED`).
- **Phí giao hàng:** Miễn phí cho đơn từ `2.000.000₫`, phí tiêu chuẩn `30.000₫` cho đơn dưới `2.000.000₫` (đồng bộ giữa backend và giao diện).
- **Order** gọi **Inventory** để giữ tồn kho, lấy giá từ **Catalog**, tính tổng tiền và gọi **Payment**. Nếu thanh toán lỗi hoặc lưu đơn thất bại, **Order** gọi **Inventory** hoàn kho tự động.
- Giao tiếp **Inventory** nội bộ dùng header `X-Internal-Token` và không được proxy qua gateway công khai. JWT được kiểm tra độc lập tại từng service.

## Chạy bằng Docker

Cần cài Docker Desktop đang hoạt động. Mở PowerShell tại thư mục `TechStoreSOA`:

```powershell
docker compose up --build
```

Sau khi các container ở trạng thái `(healthy)`:
- **Website:** [http://localhost:8080](http://localhost:8080)
- **Tài khoản Admin mặc định (môi trường demo):**
  - Email: `admin@techstore.vn`
  - Mật khẩu: `Admin@TechStore123`

Bạn có thể ghi đè các biến bảo mật & tài khoản admin trước khi chạy bằng PowerShell:

```powershell
$env:JWT_SECRET = "replace-this-with-a-random-secret-at-least-32-characters"
$env:INTERNAL_SERVICE_TOKEN = "set-a-separate-random-internal-token-at-least-32-chars"
$env:APP_ADMIN_EMAIL = "admin@example.com"
$env:APP_ADMIN_PASSWORD = "Use-A-Unique-Password-123!"
docker compose up -d --build
```

Dữ liệu H2 được giữ trong 5 Docker volumes riêng; `docker compose down` không xóa dữ liệu. Tránh dùng `docker compose down -v` nếu muốn giữ dữ liệu.

### Swagger / OpenAPI

- Identity: [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html)
- Catalog: [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html)
- Inventory: [http://localhost:8085/swagger-ui.html](http://localhost:8085/swagger-ui.html)
- Orders: [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html)
- Payments: [http://localhost:8084/swagger-ui.html](http://localhost:8084/swagger-ui.html)

Tài liệu OpenAPI JSON nằm tại `/v3/api-docs` và kiểm tra sức khỏe tại `/actuator/health` trên từng cổng service.

## Chạy service riêng & Kiểm thử bằng Maven

Cần cài Maven 3.9+ và JDK 21. Tại thư mục dự án:

```powershell
mvn test
```

(Hoặc chạy bằng Docker nếu máy chưa cài Maven: `docker run --rm -v "${PWD}:/workspace" -w /workspace maven:3.9.9-eclipse-temurin-21 mvn -B test`)

Cả 5 service đều có unit test (`AuthServiceTest`, `CatalogServiceTest`, `InventoryServiceTest`, `OrderServiceTest`, `PaymentServiceTest`).

Cổng mặc định khi chạy riêng bằng `mvn -pl <service> spring-boot:run`:
- `identity-service`: `8081`
- `catalog-service`: `8082`
- `order-service`: `8083`
- `payment-service`: `8084`
- `inventory-service`: `8085`

Cần chạy `inventory-service` trước `catalog-service` và `order-service`. Các URL liên-service cấu hình qua `CATALOG_SERVICE_URL`, `INVENTORY_SERVICE_URL` và `PAYMENT_SERVICE_URL`.

## REST endpoints chính

| Service | Endpoint | Quyền |
|---|---|---|
| Identity | `POST /auth/register`, `POST /auth/login` | Công khai |
| Identity | `GET /auth/me`, `PUT /auth/me`, `PUT /auth/password` | JWT |
| Identity | `GET /admin/users`, `PATCH /admin/users/{id}/role` | ADMIN |
| Catalog | `GET /products` (`category`, `q`, `sort`, `minPrice`, `maxPrice`, `inStockOnly`), `GET /products/{id}`, `GET /categories` | Công khai |
| Catalog | `POST/PUT/DELETE /products`, `POST/DELETE /categories` | ADMIN |
| Inventory | `GET/POST/PUT/DELETE /internal/inventory/**` | Service token nội bộ; không proxy ra gateway |
| Orders | `POST /orders`, `GET /orders/mine`, `GET /orders/{id}`, `POST /orders/{id}/cancel` | JWT |
| Orders | `GET /orders`, `PATCH /orders/{id}/status` | ADMIN |
| Payments | `POST /payments/charge`, `GET /payments/mine` | JWT; không proxy ra public gateway |

Qua gateway (`:8080`), các đường dẫn được định tuyến dưới `/api`, ví dụ `GET /api/products?sort=price_desc&inStockOnly=true`, `POST /api/auth/login`, `GET /api/admin/users` và `POST /api/orders`.

## Giới hạn của bản demo

- Thanh toán khi nhận hàng được ghi nhận ở trạng thái chờ thu tiền; thanh toán trực tuyến chỉ được mô phỏng (`SIMULATED`), không kết nối cổng thanh toán và không thu thập thông tin thẻ.
- JWT được lưu ở trình duyệt (`localStorage`) để đơn giản hóa demo. Triển khai thực tế nên dùng cookie `HttpOnly`/`Secure`, HTTPS, secret manager, cơ sở dữ liệu production và Flyway/Liquibase.
- Các giá trị secret và tài khoản admin mặc định trong `docker-compose.yml` chỉ dành cho chạy thử/chấm đồ án cục bộ; cần đổi trước khi triển khai thực tế.
- Ảnh sản phẩm mẫu lấy từ Unsplash; toàn bộ dữ liệu nghiệp vụ được quản lý qua API riêng của ứng dụng.
