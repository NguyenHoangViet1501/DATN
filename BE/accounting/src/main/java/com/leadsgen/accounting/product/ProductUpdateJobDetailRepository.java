package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.ProductUpdateJobDetail;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Truy vấn lịch sử chi tiết 1 job update sản phẩm (append-only). */
public interface ProductUpdateJobDetailRepository
    extends JpaRepository<ProductUpdateJobDetail, Long> {

  List<ProductUpdateJobDetail> findByJobIdOrderById(UUID jobId);
}
