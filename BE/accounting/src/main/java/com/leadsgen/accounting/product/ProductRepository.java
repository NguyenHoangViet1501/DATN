package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.Product;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, UUID> {

  /** shortcode KHÔNG unique → có thể trả nhiều dòng. */
  List<Product> findByShortcode(String shortcode);
}
