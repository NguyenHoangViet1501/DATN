package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.Product;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository truy cap thong tin san pham.
 */
public interface ProductRepository extends JpaRepository<Product, String> {

  /** shortcode UNIQUE theo base -> tra 0 hoac 1 dong. */
  List<Product> findByShortcode(String shortcode);

  List<Product> findByShortcodeIn(Collection<String> shortcodes);

  /**
   * Tim theo ten / shortcode / SKU (q null = khong loc).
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

  /** Nhu search nhung chi trong tap shortcode. */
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

  /**
   * Tim kiem san pham chi lay nhung san pham da co thue nhap khau duoc cau hinh.
   */
  @Query(value = "SELECT DISTINCT p.* FROM products p "
      + "JOIN product_variants v ON v.product_shortcode = p.shortcode "
      + "JOIN variant_import_taxes t ON t.variant_id = v.id AND t.deleted = 0 AND t.calc_type = :calcType "
      + "LEFT JOIN locations l ON v.location_id = l.id "
      + "WHERE (:q IS NULL OR :q = '' "
      + "OR lower(p.name) LIKE lower(concat('%', :q, '%')) "
      + "OR lower(v.sku) LIKE lower(concat('%', :q, '%')) "
      + "OR lower(v.product_shortcode) LIKE lower(concat('%', :q, '%'))) "
      + "AND (:tag IS NULL OR :tag = '' OR l.tag = :tag) "
      + "ORDER BY p.category, p.name, p.shortcode",
      countQuery = "SELECT count(DISTINCT p.shortcode) FROM products p "
      + "JOIN product_variants v ON v.product_shortcode = p.shortcode "
      + "JOIN variant_import_taxes t ON t.variant_id = v.id AND t.deleted = 0 AND t.calc_type = :calcType "
      + "LEFT JOIN locations l ON v.location_id = l.id "
      + "WHERE (:q IS NULL OR :q = '' "
      + "OR lower(p.name) LIKE lower(concat('%', :q, '%')) "
      + "OR lower(v.sku) LIKE lower(concat('%', :q, '%')) "
      + "OR lower(v.product_shortcode) LIKE lower(concat('%', :q, '%'))) "
      + "AND (:tag IS NULL OR :tag = '' OR l.tag = :tag)",
      nativeQuery = true)
  Page<Product> findProductsWithTax(
      @Param("q") String q,
      @Param("tag") String tag,
      @Param("calcType") String calcType,
      Pageable pageable);
}
