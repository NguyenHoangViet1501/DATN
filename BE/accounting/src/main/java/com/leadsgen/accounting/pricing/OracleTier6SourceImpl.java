package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.config.OracleConnectionManager;
import com.leadsgen.accounting.pricing.dto.OracleTier6Row;
import com.leadsgen.accounting.product.exception.OracleNotConfiguredException;
import com.leadsgen.accounting.product.exception.OracleQueryException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Query bảng giá tier 6 từ Oracle read-only. Câu SQL giữ nguyên logic query người dùng vẫn chạy tay
 * để export CSV (join theo state 'approved', chiết khấu bậc 6 lấy qua PIVOT của tb_tier_discount),
 * chỉ khác: tên bảng prefix {@code psp.} thay cho ALTER SESSION, và điều kiện shortcode/tag bind qua
 * tham số ({@code ?}) → chống SQL injection (§2.15 / findsecbugs).
 *
 * <p>Query nặng (chục nghìn dòng, có PIVOT + OUTER APPLY) nên KHÔNG dùng query timeout mặc định 8s
 * của {@link OracleConnectionManager}: mở PreparedStatement riêng qua {@link ConnectionCallback} để
 * đặt timeout dài hơn + fetch size lớn (mirror OracleSaleReportSourceImpl).
 */
@Service
@RequiredArgsConstructor
public class OracleTier6SourceImpl implements OracleTier6Source {

  private static final Logger log = LoggerFactory.getLogger(OracleTier6SourceImpl.class);

  /** Query bảng giá đầy đủ chạy lâu hơn nhiều query master → nới timeout riêng (§1.11 vẫn có hạn). */
  private static final int QUERY_TIMEOUT_SECONDS = 300;

  private static final int FETCH_SIZE = 1000;

  /** Chặn kết quả khổng lồ nuốt hết heap khi ai đó query không lọc gì. */
  private static final int MAX_ROWS = 200_000;

  /**
   * Khung query (chưa có điều kiện shortcode/tag). {@code cte} = danh mục variant hợp lệ có bậc 6,
   * {@code cte1} = giá tier 6 = dropship price trừ chiết khấu bậc 6 (PIVOT). Điều kiện lọc nối động
   * ở {@link #buildSql} vì shortcode lẫn tag đều TÙY CHỌN.
   */
  private static final String QUERY_PREFIX =
      """
      with cte as (
      select tbc.s_name as category, t3.s_tag as s_location, t1.s_display_name,
             t4.s_size_name, t4.s_color_name, t1.s_short_code, t4.s_sku,
             t4.s_partner_id, t5.n_position
        from psp.tb_dropship_base t1
        join psp.tb_base_catalog tbc on t1.s_catalog_id = tbc.s_id
        join psp.tb_sku_price_v2 t4 on t1.s_short_code = t4.s_short_code
        join psp.tb_partner t3 on t3.s_id = t4.s_partner_id
        join psp.tb_base_size t5 on t5.s_id = t4.s_size_id
        join psp.tb_tier_discount t6 on t6.s_sku_short_code = t4.s_sku_short_code
       where t1.s_state = 'approved'
         and t6.n_tier = 6
         and t1.s_product_type != 'DROPSHIP'
         and t3.s_state = 'approved'
         and t4.s_state = 'approved'
         and tbc.s_state = 'approved'
      """;

  private static final String QUERY_SUFFIX =
      """
      )
      , cte1 as (
      select t1.s_sku, t1.s_short_code,
             t1.s_dropship_price - nvl(a.tier6, '0') as tier_6_price
        from psp.tb_sku_price_v2 t1
        join cte on cte.s_sku = t1.s_sku and cte.s_short_code = t1.s_short_code
        outer apply (
          select * from (
            select n_tier, s_value
              from psp.tb_tier_discount
             where s_sku_short_code = t1.s_sku_short_code
          )
          pivot (avg(s_value) for n_tier in (6 as tier6))
        ) a
       where t1.s_partner_id = cte.s_partner_id
         and t1.s_short_code = cte.s_short_code
         and t1.s_state = 'approved'
      )
      select cte.category, cte.s_location, cte.s_display_name, cte.s_short_code, cte.s_sku,
             cte.s_size_name, cte.s_color_name, cte1.tier_6_price
        from cte
        left join cte1 on cte1.s_short_code = cte.s_short_code and cte.s_sku = cte1.s_sku
       order by cte.s_short_code, cte.s_location, cte.s_color_name, cte.n_position
      """;

  private final ObjectProvider<OracleConnectionManager> connectionProvider;

  @Override
  public List<OracleTier6Row> query(String shortcode, String tag) {
    JdbcTemplate jdbcTemplate = requireJdbcTemplate();
    List<String> binds = new ArrayList<>(2);
    String sql = buildSql(shortcode, tag, binds);
    log.info("Query Oracle bảng giá tier 6: shortcode={}, tag={}", shortcode, tag);
    long startMs = System.currentTimeMillis();
    try {
      List<OracleTier6Row> rows =
          jdbcTemplate.execute((ConnectionCallback<List<OracleTier6Row>>) con -> run(con, sql, binds));
      log.info(
          "Oracle bảng giá tier 6 xong: {} dòng, {} ms",
          rows == null ? 0 : rows.size(),
          System.currentTimeMillis() - startMs);
      return rows == null ? List.of() : rows;
    } catch (DataAccessException e) {
      log.error(
          "Lỗi query bảng giá tier 6 từ Oracle sau {} ms: shortcode={}, tag={}",
          System.currentTimeMillis() - startMs,
          shortcode,
          tag,
          e);
      throw new OracleQueryException("Không query được bảng giá tier 6 từ Oracle.", e);
    }
  }

  /** Nối điều kiện lọc tùy chọn và gom giá trị bind theo đúng thứ tự dấu {@code ?}. */
  private static String buildSql(String shortcode, String tag, List<String> binds) {
    StringBuilder sql = new StringBuilder(QUERY_PREFIX);
    if (isPresent(shortcode)) {
      sql.append("   and t1.s_short_code = ?\n");
      binds.add(shortcode.trim());
    }
    if (isPresent(tag)) {
      sql.append("   and t3.s_tag = ?\n");
      binds.add(tag.trim());
    }
    return sql.append(QUERY_SUFFIX).toString();
  }

  private static boolean isPresent(String value) {
    return value != null && !value.isBlank();
  }

  private static List<OracleTier6Row> run(Connection con, String sql, List<String> binds)
      throws SQLException {
    try (PreparedStatement ps = con.prepareStatement(sql)) {
      ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
      ps.setFetchSize(FETCH_SIZE);
      ps.setMaxRows(MAX_ROWS);
      for (int i = 0; i < binds.size(); i++) {
        ps.setString(i + 1, binds.get(i));
      }
      try (ResultSet rs = ps.executeQuery()) {
        List<OracleTier6Row> rows = new ArrayList<>();
        while (rs.next()) {
          rows.add(mapRow(rs));
        }
        return rows;
      }
    }
  }

  private static OracleTier6Row mapRow(ResultSet rs) throws SQLException {
    // getBigDecimal trả null sẵn khi cột SQL NULL → không cần wasNull().
    BigDecimal price = rs.getBigDecimal("tier_6_price");
    return new OracleTier6Row(
        nullIfBlank(rs.getString("s_sku")),
        nullIfBlank(rs.getString("s_short_code")),
        nullIfBlank(rs.getString("s_display_name")),
        nullIfBlank(rs.getString("category")),
        nullIfBlank(rs.getString("s_size_name")),
        nullIfBlank(rs.getString("s_color_name")),
        nullIfBlank(rs.getString("s_location")),
        price);
  }

  private JdbcTemplate requireJdbcTemplate() {
    OracleConnectionManager manager = connectionProvider.getIfAvailable();
    if (manager == null) {
      throw new OracleNotConfiguredException();
    }
    return manager.jdbcTemplate();
  }

  private static String nullIfBlank(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
