package com.leadsgen.accounting.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Kết nối Oracle read-only (datasource THỨ HAI) để query data master sản phẩm trực tiếp.
 *
 * <p>Cố ý KHÔNG expose {@link javax.sql.DataSource} như một bean: Spring Boot {@code
 * DataSourceAutoConfiguration} dùng {@code @ConditionalOnMissingBean(DataSource.class)} nên thêm 1
 * bean DataSource sẽ làm tắt auto-config datasource MySQL chính. Vì vậy {@link HikariDataSource}
 * được giữ private trong component này, chỉ {@link JdbcTemplate} được expose ra ngoài.
 *
 * <p>Conditional trên {@code oracle.enabled=true} → khi chưa cấu hình (local/test) thì component
 * không tồn tại và app vẫn boot bình thường (xem {@code application.yml}).
 */
@Component
@ConditionalOnProperty(name = "oracle.enabled", havingValue = "true")
public class OracleConnectionManager implements DisposableBean {

  /** Pool nhỏ: tác vụ đọc master thưa (preview + job nền), §1.11.4 HikariCP. */
  private static final int MAX_POOL_SIZE = 4;

  private final HikariDataSource dataSource;
  private final JdbcTemplate jdbcTemplate;

  public OracleConnectionManager(
      @Value("${oracle.datasource.url}") String url,
      @Value("${oracle.datasource.username}") String username,
      @Value("${oracle.datasource.password}") String password,
      @Value("${oracle.connection-timeout-ms:10000}") int connectionTimeoutMs,
      @Value("${oracle.query-timeout-seconds:8}") int queryTimeoutSeconds) {
    HikariConfig config = new HikariConfig();
    config.setJdbcUrl(url);
    config.setUsername(username);
    config.setPassword(password);
    config.setReadOnly(true);
    config.setMaximumPoolSize(MAX_POOL_SIZE);
    config.setMinimumIdle(0);
    config.setConnectionTimeout(connectionTimeoutMs);
    config.setPoolName("oracle-ro");
    // Không thử kết nối lúc khởi tạo pool: mặc định Hikari (initializationFailTimeout=1) mở 1
    // connection ngay trong constructor → Oracle không reachable (server ngoài mạng công ty) là
    // cả BE không boot. Oracle chỉ phục vụ vài tính năng phụ → lỗi kết nối để lộ ra lúc gọi.
    config.setInitializationFailTimeout(-1);
    // App chạy trên virtual threads (spring.threads.virtual.enabled=true). ojdbc mặc định dùng
    // socket NIO có thể ngắt (TimeoutSocketChannel): khi virtual thread bị interrupt giữa lúc đọc
    // (vd query nặng bị hủy/timeout), JDK ĐÓNG channel → ORA-17002 (AsynchronousCloseException) làm
    // hỏng connection. Tắt NIO (dùng java.net.Socket thường) để interrupt không đóng socket → query
    // vẫn chạy đến khi có query-timeout của statement.
    config.addDataSourceProperty("oracle.jdbc.javaNetNio", "false");
    this.dataSource = new HikariDataSource(config);
    this.jdbcTemplate = new JdbcTemplate(this.dataSource);
    // §1.11: query timeout bắt buộc — Oracle treo không giữ thread/connection vô hạn.
    this.jdbcTemplate.setQueryTimeout(queryTimeoutSeconds);
  }

  /** JdbcTemplate read-only trỏ tới Oracle (đã set query timeout). */
  public JdbcTemplate jdbcTemplate() {
    return jdbcTemplate;
  }

  @Override
  public void destroy() {
    dataSource.close();
  }
}
