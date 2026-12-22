# TechStore SOA

Website bán đồ công nghệ xây dựng theo kiến trúc hướng dịch vụ (SOA): Java 21, Spring Boot, REST, JWT, Swagger/OpenAPI và Docker Compose. Giao diện tiếng Việt hỗ trợ xem/tìm kiếm sản phẩm, lọc danh mục, giỏ hàng, đăng ký/đăng nhập, đặt hàng và trang quản trị.

## Kiến trúc

```text
Trình duyệt
    │
    ▼
Nginx gateway :8080 ── giao diện tĩnh + định tuyến /api/*
    ├── identity-service :8081  ── tài khoản, BCrypt, phát hành JWT
    ├── catalog-service  :8082  ── danh mục, tìm kiếm, thông tin sản phẩm
    ├── inventory-service:8085  ── tồn kho, giữ và hoàn số lượng sản phẩm
    ├── order-service    :8083  ── đơn hàng, điều phối Catalog/Inventory/Payment
    └── payment-service  :8084  ── thanh toán mô phỏng, chống xử lý lặp
```

Hệ thống có 5 service nghiệp vụ Spring Boot, mỗi service có cơ sở dữ liệu H2 riêng; Nginx là gateway, không tính là service nghiệp vụ. Catalog quản lý thông tin sản phẩm và danh mục; Inventory là nguồn dữ liệu tồn kho. Khi đặt hàng, khách nhập người nhận, số điện thoại, địa chỉ và chọn thanh toán khi nhận hàng (COD) hoặc trực tuyến mô phỏng. Order lấy giá từ Catalog, gọi Inventory để giữ tồn kho rồi gọi Payment; nếu thanh toán mô phỏng hoặc lưu đơn thất bại, Order yêu cầu Inventory hoàn kho. COD được xác nhận với trạng thái chờ thu tiền; thanh toán trực tuyến được đánh dấu mô phỏng thành công. Giao tiếp Inventory nội bộ dùng token riêng và không được proxy qua gateway công khai. JWT được kiểm tra độc lập tại từng service. API documentation của từng service được mở trực tiếp ở các cổng riêng.

## Chạy bằng Docker

Cần cài Docker Desktop đang hoạt động. Mở PowerShell tại thư mục `TechStoreSOA`:

```powershell
$env:JWT_SECRET = "replace-this-with-a-random-secret-at-least-32-characters"
$env:INTERNAL_SERVICE_TOKEN = "set-a-separate-random-internal-token-at-least-32-chars"
$env:APP_ADMIN_EMAIL = "admin@example.com"
$env:APP_ADMIN_PASSWORD = "Use-A-Unique-Password-123!"
docker compose up --build
```

Mở [http://localhost:8080](http://localhost:8080). Đăng nhập bằng email/mật khẩu quản trị đã đặt ở trên để thêm, sửa, xóa sản phẩm và xem mọi đơn hàng. Khách hàng có thể tự tạo tài khoản trên trang web. Nếu không đặt hai biến quản trị, ứng dụng không tự tạo tài khoản admin.

Lần chạy đầu tiên Maven tải các dependency và Docker tạo image. Dữ liệu H2 được giữ trong các Docker volumes riêng; `docker compose down` không xóa dữ liệu. Tránh dùng `docker compose down -v` nếu muốn giữ dữ liệu.

### Swagger / OpenAPI

- Identity: [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html)
- Catalog: [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html)
- Inventory: [http://localhost:8085/swagger-ui.html](http://localhost:8085/swagger-ui.html)
- Orders: [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html)
- Payments: [http://localhost:8084/swagger-ui.html](http://localhost:8084/swagger-ui.html)

Tài liệu OpenAPI JSON nằm tại `/v3/api-docs` trên từng cổng service.

## Chạy service riêng bằng Maven

Cần cài Maven 3.9+ và JDK 21. Tại thư mục dự án:

```powershell
$env:JWT_SECRET = "replace-this-with-a-random-secret-at-least-32-characters"
mvn test
```

Các module service gồm `identity-service`, `catalog-service`, `inventory-service`, `order-service` và `payment-service`. Mỗi service có thể chạy bằng `mvn -pl <service> spring-boot:run`; cần chạy Inventory trước Catalog và Order. Cổng mặc định lần lượt là identity `8080`, catalog `8082`, inventory `8085`, orders `8083`, payments `8084`. Các URL liên-service có thể cấu hình bằng `CATALOG_SERVICE_URL`, `INVENTORY_SERVICE_URL` và `PAYMENT_SERVICE_URL`.

## REST endpoints chính

| Service | Endpoint | Quyền |
|---|---|---|
| Identity | `POST /auth/register`, `POST /auth/login` | Công khai |
| Catalog | `GET /products`, `GET /products/{id}`, `GET /categories` | Công khai |
| Catalog | `POST/PUT/DELETE /products` | ADMIN |
| Inventory | `GET/POST/PUT/DELETE /internal/inventory/**` | Service token nội bộ; không proxy ra gateway |
| Orders | `POST /orders` (địa chỉ nhận hàng + phương thức thanh toán), `GET /orders/mine`, `GET /orders/{id}` | JWT |
| Orders | `GET /orders` | ADMIN |
| Payments | `POST /payments/charge`, `GET /payments/mine` | JWT; payment không được proxy ra public gateway |

Qua gateway, các đường dẫn được đặt dưới `/api`, ví dụ `GET /api/products?q=phone`, `POST /api/auth/login` và `POST /api/orders`.

## Giới hạn của bản demo

- Thanh toán khi nhận hàng được ghi nhận ở trạng thái chờ thu tiền; thanh toán trực tuyến chỉ được mô phỏng (`SIMULATED`), không kết nối cổng thanh toán và không thu thập thông tin thẻ.
- JWT được lưu ở trình duyệt để đơn giản hóa demo. Triển khai thực tế nên dùng cookie `HttpOnly`/`Secure`, HTTPS, secret từ secret manager, chính sách CORS phù hợp, cơ sở dữ liệu production và kiểm soát tồn kho giao dịch.
- Secret mặc định trong cấu hình chỉ dành cho phát triển cục bộ; phải đặt `JWT_SECRET` và `INTERNAL_SERVICE_TOKEN` riêng trước khi triển khai.
- Dữ liệu demo sản phẩm có ảnh lấy từ Unsplash; các chức năng chính vẫn dùng API riêng của ứng dụng.
