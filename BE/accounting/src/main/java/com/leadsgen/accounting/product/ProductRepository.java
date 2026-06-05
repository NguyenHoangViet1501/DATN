package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.Product;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, String> {

  /** shortcode UNIQUE theo base → trả 0 hoặc 1 dòng. */
  List<Product> findByShortcode(String shortcode);

  /** Tìm theo tên/shortcode (q null = không lọc). Phân trang catalog. */
  @Query(
      "select p from Product p where :q is null"
          + " or lower(p.name) like lower(concat('%', :q, '%'))"
          + " or lower(p.shortcode) like lower(concat('%', :q, '%'))")
  Page<Product> search(@Param("q") String q, Pageable pageable);

  /** Như search nhưng chỉ trong tập shortcode (lọc theo tag → shortcode có variant ở tag đó). */
  @Query(
      "select p from Product p where p.shortcode in :shortcodes"
          + " and (:q is null"
          + " or lower(p.name) like lower(concat('%', :q, '%'))"
          + " or lower(p.shortcode) like lower(concat('%', :q, '%')))")
  Page<Product> searchInShortcodes(
      @Param("q") String q, @Param("shortcodes") Collection<String> shortcodes, Pageable pageable);
}
