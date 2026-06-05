package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.Product;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, String> {

  /** shortcode UNIQUE theo base → trả 0 hoặc 1 dòng. */
  List<Product> findByShortcode(String shortcode);
}
