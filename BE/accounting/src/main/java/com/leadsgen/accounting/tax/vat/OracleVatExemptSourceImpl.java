package com.leadsgen.accounting.tax.vat;

import com.leadsgen.accounting.config.OracleConnectionManager;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerRow;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Query seller miễn VAT trực tiếp từ Oracle read-only. Câu SQL = đúng query người dùng vẫn chạy tay
 * (lấy toàn bộ VAT number ở trạng thái approved). Cột trả về map thẳng {@link VatExemptSellerRow}.
 */
@Service
public class OracleVatExemptSourceImpl implements OracleVatExemptSource {

  private static final Logger log = LoggerFactory.getLogger(OracleVatExemptSourceImpl.class);

  private static final String QUERY =
      """
      select s_id, s_user_id, s_vat_number, s_country_code, s_company, n_valid, s_state,
             d_create, d_update
        from psp.tb_user_vat_numbers
       where s_state = 'approved'
      """;

  private final ObjectProvider<OracleConnectionManager> connectionProvider;

  public OracleVatExemptSourceImpl(ObjectProvider<OracleConnectionManager> connectionProvider) {
    this.connectionProvider = connectionProvider;
  }

  @Override
  public List<VatExemptSellerRow> query() {
    JdbcTemplate jdbcTemplate = requireJdbcTemplate();
    log.info("Query Oracle seller miễn VAT (s_state = 'approved')");
    List<VatExemptSellerRow> mapped;
    try {
      mapped = jdbcTemplate.query(QUERY, (rs, rowNum) -> mapRow(rs));
    } catch (DataAccessException e) {
      log.error("Lỗi query seller miễn VAT từ Oracle", e);
      throw new BusinessException(ErrorCode.ORACLE_QUERY_FAILED);
    }
    return filterValid(mapped);
  }

  private JdbcTemplate requireJdbcTemplate() {
    OracleConnectionManager manager = connectionProvider.getIfAvailable();
    if (manager == null) {
      throw new BusinessException(ErrorCode.ORACLE_NOT_CONFIGURED);
    }
    return manager.jdbcTemplate();
  }

  /** Bỏ dòng thiếu S_ID (khóa chính) — không thể upsert. */
  private List<VatExemptSellerRow> filterValid(List<VatExemptSellerRow> mapped) {
    List<VatExemptSellerRow> rows = new ArrayList<>();
    int skipped = 0;
    for (VatExemptSellerRow row : mapped) {
      if (row.id() == null || row.id().isBlank()) {
        skipped++;
      } else {
        rows.add(row);
      }
    }
    log.info("Oracle trả {} dòng VAT hợp lệ, {} dòng bỏ qua", rows.size(), skipped);
    return rows;
  }

  private static VatExemptSellerRow mapRow(ResultSet rs) throws SQLException {
    return new VatExemptSellerRow(
        nullIfBlank(rs.getString("s_id")),
        nullIfBlank(rs.getString("s_user_id")),
        nullIfBlank(rs.getString("s_vat_number")),
        nullIfBlank(rs.getString("s_country_code")),
        nullIfBlank(rs.getString("s_company")),
        rs.getInt("n_valid") != 0,
        nullIfBlank(rs.getString("s_state")),
        toLocalDate(rs.getDate("d_create")),
        toLocalDate(rs.getDate("d_update")));
  }

  private static LocalDate toLocalDate(Date date) {
    return date == null ? null : date.toLocalDate();
  }

  private static String nullIfBlank(String s) {
    if (s == null) {
      return null;
    }
    String trimmed = s.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
