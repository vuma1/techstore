package vn.techstore.catalog;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.List;

@Configuration
public class ProductSeeder {
    @Bean
    CommandLineRunner seedProducts(ProductRepository products, InventoryClient inventory) {
        return args -> {
            List<Product> defaults = List.of(
                    new Product("nova-phone-pro", "Nova Phone Pro", "Điện thoại",
                            "Màn hình AMOLED 6.7 inch, camera 50 MP và pin dùng cả ngày.", new BigDecimal("24990000"), 18,
                            "https://images.unsplash.com/photo-1592750475338-74b7b21085ab?auto=format&fit=crop&w=900&q=85"),
                    new Product("pixel-one", "Pixel One", "Điện thoại",
                            "Điện thoại gọn nhẹ, camera thông minh, Android thuần.", new BigDecimal("15990000"), 24,
                            "https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=900&q=85"),
                    new Product("airbook-14", "AirBook 14", "Laptop",
                            "Laptop mỏng nhẹ 14 inch, hiệu năng mạnh cho học tập và sáng tạo.", new BigDecimal("28990000"), 12,
                            "https://images.unsplash.com/photo-1496181133206-80ce9b88a853?auto=format&fit=crop&w=900&q=85"),
                    new Product("creator-pro-16", "Creator Pro 16", "Laptop",
                            "Màn hình chuẩn màu, đồ họa rời, sẵn sàng cho công việc chuyên nghiệp.", new BigDecimal("42990000"), 8,
                            "https://images.unsplash.com/photo-1517336714731-489689fd1ca8?auto=format&fit=crop&w=900&q=85"),
                    new Product("studio-headphones", "Studio Headphones", "Âm thanh",
                            "Tai nghe không dây chống ồn chủ động, âm thanh cân bằng.", new BigDecimal("5990000"), 31,
                            "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=900&q=85"),
                    new Product("wave-earbuds", "Wave Earbuds", "Âm thanh",
                            "Tai nghe nhỏ gọn, chống nước IPX4, hộp sạc USB-C.", new BigDecimal("2490000"), 42,
                            "https://images.unsplash.com/photo-1606220945770-b5b6c2c55bf1?auto=format&fit=crop&w=900&q=85"),
                    new Product("smart-watch-s", "Smart Watch S", "Phụ kiện",
                            "Theo dõi sức khỏe, GPS tích hợp và thời lượng pin lên đến 7 ngày.", new BigDecimal("4490000"), 20,
                            "https://images.unsplash.com/photo-1523275335684-37898b6baf30?auto=format&fit=crop&w=900&q=85"),
                    new Product("desk-speaker", "Desk Speaker", "Âm thanh",
                            "Loa để bàn stereo, kết nối Bluetooth và USB-C.", new BigDecimal("3290000"), 16,
                            "https://images.unsplash.com/photo-1608043152269-423dbba4e7e1?auto=format&fit=crop&w=900&q=85"),
                    new Product("galaxy-fold-ultra", "Galaxy Fold Ultra", "Điện thoại",
                            "Màn hình gập linh hoạt 7.6 inch, đa nhiệm mượt mà và bút cảm ứng.", new BigDecimal("34990000"), 9,
                            "https://images.unsplash.com/photo-1610945415295-d9bbf067e59c?auto=format&fit=crop&w=900&q=85"),
                    new Product("zenbook-oled-13", "ZenBook OLED 13", "Laptop",
                            "Màn hình OLED rực rỡ, vỏ kim loại siêu nhẹ chỉ 1.1 kg, pin 14 giờ.", new BigDecimal("26490000"), 14,
                            "https://images.unsplash.com/photo-1525547719571-a2d4ac8945e2?auto=format&fit=crop&w=900&q=85"),
                    new Product("tab-pro-11", "Tab Pro 11", "Máy tính bảng",
                            "Màn hình 120Hz sắc nét, hỗ trợ bút stylus cho ghi chú và phác thảo.", new BigDecimal("18990000"), 15,
                            "https://images.unsplash.com/photo-1544244015-0df4b3ffc6b0?auto=format&fit=crop&w=900&q=85"),
                    new Product("slate-pad-air", "Slate Pad Air", "Máy tính bảng",
                            "Thiết kế nguyên khối mỏng nhẹ, loa kép sống động, giải trí cả ngày.", new BigDecimal("13490000"), 22,
                            "https://images.unsplash.com/photo-1561154464-82e9adf32764?auto=format&fit=crop&w=900&q=85"),
                    new Product("ultra-view-27-4k", "UltraView 27\" 4K", "Màn hình",
                            "Màn hình IPS 4K 99% sRGB, cổng USB-C sạc ngược 90W cho laptop.", new BigDecimal("11990000"), 11,
                            "https://images.unsplash.com/photo-1527443224154-c4a3942d3acf?auto=format&fit=crop&w=900&q=85"),
                    new Product("curved-gaming-34", "Curved Gaming 34\"", "Màn hình",
                            "Màn hình cong Ultrawide 165Hz, thời gian phản hồi 1ms siêu mượt.", new BigDecimal("16490000"), 7,
                            "https://images.unsplash.com/photo-1593640408182-31c70c8268f5?auto=format&fit=crop&w=900&q=85"),
                    new Product("mech-key-pro", "Bàn phím cơ MechKey Pro", "Phụ kiện",
                            "Switch cơ học êm ái, keycap PBT, kết nối 3 chế độ Bluetooth/USB-C.", new BigDecimal("2890000"), 28,
                            "https://images.unsplash.com/photo-1587829741301-dc798b83add3?auto=format&fit=crop&w=900&q=85"),
                    new Product("ergo-mouse-wireless", "Chuột không dây Ergo Pro", "Phụ kiện",
                            "Thiết kế công thái học giảm mỏi cổ tay, cảm biến 8000 DPI chính xác.", new BigDecimal("1690000"), 35,
                            "https://images.unsplash.com/photo-1527864550417-7fd91fc51a46?auto=format&fit=crop&w=900&q=85"),
                    new Product("aero-phone-16", "Aero Phone 16", "Điện thoại",
                            "Thiết kế siêu mỏng 6.1 inch, chip xử lý AI thế hệ mới và sạc nhanh 65W.", new BigDecimal("21990000"), 19,
                            "https://images.unsplash.com/photo-1598327105666-5b89351aff97?auto=format&fit=crop&w=900&q=85"),
                    new Product("titan-gaming-15", "Titan Gaming 15", "Laptop",
                            "Màn hình 240Hz, tản nhiệt buồng hơi và card đồ họa rời mạnh mẽ.", new BigDecimal("36990000"), 6,
                            "https://images.unsplash.com/photo-1603302576837-37561b2e2302?auto=format&fit=crop&w=900&q=85"),
                    new Product("note-pad-mini", "NotePad Mini 8.3", "Máy tính bảng",
                            "Nhỏ gọn trong lòng bàn tay, hoàn hảo để đọc sách và ghi chú di động.", new BigDecimal("11490000"), 21,
                            "https://images.unsplash.com/photo-1585790050230-5dd28404ccb9?auto=format&fit=crop&w=900&q=85"),
                    new Product("canvas-tab-pro-13", "Canvas Tab Pro 13", "Máy tính bảng",
                            "Màn hình lớn 13 inch cho nhà thiết kế, hỗ trợ bàn phím nam châm.", new BigDecimal("24490000"), 10,
                            "https://images.unsplash.com/photo-1542751110-97427bbecf20?auto=format&fit=crop&w=900&q=85"),
                    new Product("studio-display-24", "Studio Display 24\"", "Màn hình",
                            "Màn hình FHD viền siêu mỏng, công nghệ chống chói bảo vệ mắt.", new BigDecimal("8990000"), 17,
                            "https://images.unsplash.com/photo-1547119957-637f8679db1e?auto=format&fit=crop&w=900&q=85"),
                    new Product("pro-art-32-oled", "ProArt OLED 32\"", "Màn hình",
                            "Độ phân giải 4K HDR1000, cân chỉnh màu Delta E < 1 tại nhà máy.", new BigDecimal("29990000"), 5,
                            "https://images.unsplash.com/photo-1527443154391-507e9dc6c5cc?auto=format&fit=crop&w=900&q=85"),
                    new Product("soundbar-cine-pro", "Soundbar Cine Pro", "Âm thanh",
                            "Hệ thống loa thanh vòm 3D Dolby Atmos, kết nối HDMI eARC và quang.", new BigDecimal("6490000"), 13,
                            "https://images.unsplash.com/photo-1545454675-3531b543be5d?auto=format&fit=crop&w=900&q=85"),
                    new Product("webcam-4k-stream", "Webcam 4K StreamCam", "Phụ kiện",
                            "Cảm biến 4K 60fps, tự động lấy nét khuôn mặt và micro lọc ồn kép.", new BigDecimal("3190000"), 25,
                            "https://images.unsplash.com/photo-1587826080692-f439cd0b70da?auto=format&fit=crop&w=900&q=85")
            );
            for (Product product : defaults) {
                if (products.findBySlug(product.getSlug()).isEmpty()) {
                    products.save(product);
                }
            }
            for (Product product : products.findAll()) {
                inventory.initialize(product.getId(), product.getStock());
            }
        };
    }
}
