package com.leadsgen.accounting.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.config.OracleConnectionManager;
import com.leadsgen.accounting.product.exception.OracleNotConfiguredException;
import com.leadsgen.accounting.product.exception.OracleQueryException;
import com.leadsgen.accounting.product.parse.ParsedProductRow;
import com.leadsgen.accounting.product.parse.ParsedProductSheet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class OracleProductSourceImplTest {

  @Mock private ObjectProvider<OracleConnectionManager> connectionProvider;
  @Mock private OracleConnectionManager connectionManager;
  @Mock private JdbcTemplate jdbcTemplate;

  private ParsedProductRow row(String variantId, String sku) {
    return new ParsedProductRow(
        1, "loc1", "Loc 1", null, "Denali", variantId, "Red", "M", sku, "USADCS", "p1", "Prod 1",
        "c1", "Cat 1");
  }

  @Test
  void query_throwsWhenOracleNotConfigured() {
    when(connectionProvider.getIfAvailable()).thenReturn(null);
    OracleProductSourceImpl source = new OracleProductSourceImpl(connectionProvider);

    assertThatThrownBy(() -> source.query("USADCS", "Denali"))
        .isInstanceOf(OracleNotConfiguredException.class);
  }

  @Test
  void query_mapsRowsAndSeparatesIncompleteOnes() {
    when(connectionProvider.getIfAvailable()).thenReturn(connectionManager);
    when(connectionManager.jdbcTemplate()).thenReturn(jdbcTemplate);
    // 2 dòng đủ khóa + 1 dòng thiếu sku → bị bỏ qua.
    when(jdbcTemplate.query(any(String.class), any(RowMapper.class), eq("USADCS"), eq("Denali")))
        .thenReturn(List.of(row("v1", "SKU-1"), row("v2", "SKU-2"), row("v3", null)));
    OracleProductSourceImpl source = new OracleProductSourceImpl(connectionProvider);

    ParsedProductSheet sheet = source.query("USADCS", "Denali");

    assertThat(sheet.rows()).hasSize(2);
    assertThat(sheet.rows()).extracting(ParsedProductRow::sku).containsExactly("SKU-1", "SKU-2");
    assertThat(sheet.skipped()).isEqualTo(1);
    assertThat(sheet.skipReasons()).hasSize(1);
  }

  @Test
  void query_wrapsDataAccessExceptionAsOracleQueryException() {
    when(connectionProvider.getIfAvailable()).thenReturn(connectionManager);
    when(connectionManager.jdbcTemplate()).thenReturn(jdbcTemplate);
    when(jdbcTemplate.query(any(String.class), any(RowMapper.class), eq("USADCS"), eq("Denali")))
        .thenThrow(new QueryTimeoutException("timeout"));
    OracleProductSourceImpl source = new OracleProductSourceImpl(connectionProvider);

    assertThatThrownBy(() -> source.query("USADCS", "Denali"))
        .isInstanceOf(OracleQueryException.class);
  }
}
