package com.leadsgen.accounting.product;

import com.leadsgen.accounting.config.OracleConnectionManager;
import com.leadsgen.accounting.product.exception.OracleNotConfiguredException;
import com.leadsgen.accounting.product.exception.OracleQueryException;
import com.leadsgen.accounting.product.parse.ParsedProductRow;
import com.leadsgen.accounting.product.parse.ParsedProductSheet;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Query data master sản phẩm trực tiếp từ Oracle read-only. Câu SQL = đúng query người dùng vẫn
 * chạy tay để export CSV, nhưng {@code s_short_code} và {@code s_tag} bind qua tham số ({@code ?})
 * → chống SQL injection (§2.15 / findsecbugs). Cột alias trùng tên cột file CSV nên map thẳng sang
 * {@link ParsedProductRow} (dùng lại luồng đối chiếu của CSV).
 */
@Service
public class OracleProductSourceImpl implements OracleProductSource {

  private static final Logger log = LoggerFactory.getLogger(OracleProductSourceImpl.class);
  private static final int MAX_SKIP_REASONS = 50;

  /**
   * Phần khung query (chưa có điều kiện shortcode/tag). Giữ nguyên JOIN + điều kiện state như query
   * gốc người dùng để kết quả khớp 100% file CSV họ vẫn export. Điều kiện shortcode/tag nối động ở
   * {@link #query} vì shortcode giờ TÙY CHỌN.
   */
  private static final String BASE_QUERY =
      """
      select p.s_id as location_id, p.s_name as location_name, p.s_info as location_info,
             p.s_tag as location_tag, s.s_id as product_variant_id,
             s.s_color_name as product_variant_color, s.s_size_name as product_variant_size,
             s.s_sku, s.s_short_code, b.s_id as product_id, b.s_name as product_name,
             c.s_id as category_id, c.s_name as category_name
        from psp.tb_partner p
        join psp.tb_sku_price_v2 s on p.s_id = s.s_partner_id
        left join psp.tb_dropship_base b on b.s_short_code = s.s_short_code
        left join psp.tb_base_catalog c on b.s_catalog_id = c.s_id
       where p.s_state = 'approved' and b.s_state = 'approved' and s.s_state = 'approved'
      """;

  /** Tag distinct — nguồn cho dropdown chọn xưởng. Dữ liệu ít nên query nhanh. */
  private static final String TAGS_QUERY =
      "select distinct p.s_tag as location_tag from psp.tb_partner p"
          + " where p.s_tag is not null order by p.s_tag";

  private final ObjectProvider<OracleConnectionManager> connectionProvider;

  public OracleProductSourceImpl(ObjectProvider<OracleConnectionManager> connectionProvider) {
    this.connectionProvider = connectionProvider;
  }

  @Override
  public ParsedProductSheet query(String shortcode, String tag) {
    JdbcTemplate jdbcTemplate = requireJdbcTemplate();
    boolean hasShortcode = shortcode != null && !shortcode.isBlank();
    // shortcode tùy chọn: có thì lọc thêm; không thì lấy toàn bộ sản phẩm của tag. Bind qua ? (§2.15).
    String sql = BASE_QUERY + (hasShortcode ? " and s.s_short_code = ?" : "") + " and p.s_tag = ?";
    Object[] args = hasShortcode ? new Object[] {shortcode, tag} : new Object[] {tag};
    log.info("Query Oracle master sản phẩm: shortcode={}, tag={}", shortcode, tag);
    List<ParsedProductRow> mapped;
    try {
      mapped = jdbcTemplate.query(sql, (rs, rowNum) -> mapRow(rs, rowNum + 1), args); // rowNum 0-based
    } catch (DataAccessException e) {
      log.error("Lỗi query data master từ Oracle: shortcode={}, tag={}", shortcode, tag, e);
      throw new OracleQueryException("Không query được data master từ Oracle.", e);
    }
    return toSheet(mapped);
  }

  @Override
  public List<String> queryTags() {
    JdbcTemplate jdbcTemplate = requireJdbcTemplate();
    try {
      return jdbcTemplate.queryForList(TAGS_QUERY, String.class);
    } catch (DataAccessException e) {
      log.error("Lỗi query danh sách tag từ Oracle", e);
      throw new OracleQueryException("Không query được danh sách tag từ Oracle.", e);
    }
  }

  private JdbcTemplate requireJdbcTemplate() {
    OracleConnectionManager manager = connectionProvider.getIfAvailable();
    if (manager == null) {
      throw new OracleNotConfiguredException();
    }
    return manager.jdbcTemplate();
  }

  /** Chia dòng hợp lệ (đủ variant_id + sku) khỏi dòng bỏ qua, mirror ProductUpdateParser. */
  private ParsedProductSheet toSheet(List<ParsedProductRow> mapped) {
    List<ParsedProductRow> rows = new ArrayList<>();
    List<String> skipReasons = new ArrayList<>();
    int skipped = 0;
    for (ParsedProductRow row : mapped) {
      if (row.variantId() == null || row.sku() == null) {
        skipped++;
        if (skipReasons.size() < MAX_SKIP_REASONS) {
          skipReasons.add("dòng %d: thiếu PRODUCT_VARIANT_ID/S_SKU".formatted(row.rowNumber()));
        }
      } else {
        rows.add(row);
      }
    }
    log.info("Oracle trả {} dòng hợp lệ, {} dòng bỏ qua", rows.size(), skipped);
    return new ParsedProductSheet(rows, skipped, skipReasons);
  }

  private static ParsedProductRow mapRow(ResultSet rs, int rowNumber) throws SQLException {
    return new ParsedProductRow(
        rowNumber,
        nullIfBlank(rs.getString("location_id")),
        nullIfBlank(rs.getString("location_name")),
        nullIfBlank(rs.getString("location_info")),
        nullIfBlank(rs.getString("location_tag")),
        nullIfBlank(rs.getString("product_variant_id")),
        nullIfBlank(rs.getString("product_variant_color")),
        nullIfBlank(rs.getString("product_variant_size")),
        nullIfBlank(rs.getString("s_sku")),
        nullIfBlank(rs.getString("s_short_code")),
        nullIfBlank(rs.getString("product_id")),
        nullIfBlank(rs.getString("product_name")),
        nullIfBlank(rs.getString("category_id")),
        nullIfBlank(rs.getString("category_name")));
  }

  private static String nullIfBlank(String s) {
    if (s == null) {
      return null;
    }
    String trimmed = s.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
