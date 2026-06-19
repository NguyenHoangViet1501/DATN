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

  List<Product> findByShortcodeIn(Collection<String> shortcodes);


  /**
   * Tìm theo tên / shortcode / SKU (q null = không lọc). skuShortcodes = shortcode có variant khớp
   * SKU (tính ở service); truyền sentinel khi rỗng để tránh IN (). Phân trang catalog.
   */
  @Query(
      "select p from Product p where :q is null"
          + " or lower(p.name) like lower(concat('%', :q, '%'))"
          + " or lower(p.shortcode) like lower(concat('%', :q, '%'))"
          + " or p.shortcode in :skuShortcodes")
  Page<Product> search(
      @Param("q") String q,
      @Param("skuShortcodes") Collection<String> skuShortcodes,
      Pageable pageable);

  /** Như search nhưng chỉ trong tập shortcode (lọc theo tag → shortcode có variant ở tag đó). */
  @Query(
      "select p from Product p where p.shortcode in :shortcodes"
          + " and (:q is null"
          + " or lower(p.name) like lower(concat('%', :q, '%'))"
          + " or lower(p.shortcode) like lower(concat('%', :q, '%'))"
          + " or p.shortcode in :skuShortcodes)")
  Page<Product> searchInShortcodes(
      @Param("q") String q,
      @Param("shortcodes") Collection<String> shortcodes,
      @Param("skuShortcodes") Collection<String> skuShortcodes,
      Pageable pageable);
}
