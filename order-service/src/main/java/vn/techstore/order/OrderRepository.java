package vn.techstore.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {
    List<CustomerOrder> findByCustomerEmailOrderByCreatedAtDesc(String customerEmail);

    List<CustomerOrder> findAllByOrderByCreatedAtDesc();
}
