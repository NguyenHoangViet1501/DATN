package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.config.OracleConnectionManager;
import com.leadsgen.accounting.seller.dto.SellerTierRow;
import com.leadsgen.accounting.seller.parse.SellerTierParser.ParsedSellerSheet;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Query tier seller trực tiếp từ Oracle read-only. Câu SQL = đúng query người dùng vẫn chạy tay để
 * export user_tier.csv; không có tham số nhập (lấy toàn bộ tier user approved, tier &gt; 0). Cột trả
 * về map thẳng {@link SellerTierRow} (dùng lại nguyên luồng update của CSV).
 */
@Service
public class OracleSellerTierSourceImpl implements OracleSellerTierSource {

  private static final Logger log = LoggerFactory.getLogger(OracleSellerTierSourceImpl.class);

  private static final String QUERY =
      """
      select t1.s_user_id, t2.s_name, t2.s_email, t1.n_tier, t1.d_create, t1.d_expire
        from psp.tb_tier_timeline t1
        join psp.tb_user t2 on t1.s_user_id = t2.s_id
       where t2.n_tier > 0 and t1.n_tier = t2.n_tier
         and t2.s_state = 'approved' and t1.s_state = 'approved'
       order by t1.n_tier
      """;

  private final ObjectProvider<OracleConnectionManager> connectionProvider;

  public OracleSellerTierSourceImpl(ObjectProvider<OracleConnectionManager> connectionProvider) {
    this.connectionProvider = connectionProvider;
  }

  @Override
  public ParsedSellerSheet query() {
    JdbcTemplate jdbcTemplate = requireJdbcTemplate();
    log.info("Query Oracle tier seller (approved, tier > 0)");
    List<SellerTierRow> mapped;
    try {
      mapped = jdbcTemplate.query(QUERY, (rs, rowNum) -> mapRow(rs));
    } catch (DataAccessException e) {
      log.error("Lỗi query tier seller từ Oracle", e);
      throw new BusinessException(ErrorCode.ORACLE_QUERY_FAILED);
    }
    return toSheet(mapped);
  }

  private JdbcTemplate requireJdbcTemplate() {
    OracleConnectionManager manager = connectionProvider.getIfAvailable();
    if (manager == null) {
      throw new BusinessException(ErrorCode.ORACLE_NOT_CONFIGURED);
    }
    return manager.jdbcTemplate();
  }

  /** Bỏ dòng thiếu S_USER_ID hoặc N_TIER (giống SellerTierParser). */
  private ParsedSellerSheet toSheet(List<SellerTierRow> mapped) {
    List<SellerTierRow> rows = new ArrayList<>();
    int skipped = 0;
    for (SellerTierRow row : mapped) {
      if (row.sellerId() == null || row.sellerId().isBlank() || row.tier() == null) {
        skipped++;
      } else {
        rows.add(row);
      }
    }
    log.info("Oracle trả {} dòng tier hợp lệ, {} dòng bỏ qua", rows.size(), skipped);
    return new ParsedSellerSheet(rows, skipped);
  }

  private static SellerTierRow mapRow(ResultSet rs) throws SQLException {
    int tier = rs.getInt("n_tier");
    Integer tierOrNull = rs.wasNull() ? null : tier;
    return new SellerTierRow(
        nullIfBlank(rs.getString("s_user_id")),
        nullIfBlank(rs.getString("s_name")),
        nullIfBlank(rs.getString("s_email")),
        tierOrNull,
        toLocalDateTime(rs.getTimestamp("d_create")),
        toLocalDateTime(rs.getTimestamp("d_expire")));
  }

  private static LocalDateTime toLocalDateTime(Timestamp ts) {
    return ts == null ? null : ts.toLocalDateTime();
  }

  private static String nullIfBlank(String s) {
    if (s == null) {
      return null;
    }
    String trimmed = s.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
