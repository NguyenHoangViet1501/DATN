package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.config.OracleConnectionManager;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Query Sale report trực tiếp từ Oracle read-only (datasource thứ hai, xem {@link
 * OracleConnectionManager}). SQL = đúng query người dùng vẫn chạy tay để export CSV, nhưng lọc theo
 * KHOẢNG NGÀY d_order (bind {@code ?} → chống SQL injection, §2.15) thay cho danh sách package_id
 * cứng. current_schema=psp được set trên CÙNG connection trước khi chạy (query dùng tên bảng trần).
 *
 * <p>Query nặng nên đặt timeout riêng dài hơn (mặc định 8s của template chung không đủ) + fetchSize
 * để giảm round-trip; giới hạn maxRows để không OOM khi khoảng ngày rộng.
 *
 * <p>Khi khoảng ngày > 1 ngày, tự chia thành từng ngày riêng và chạy song song trên pool 4
 * connections để giảm tổng thời gian (7 ngày ~50-75s thay vì ~175s tuần tự).
 */
@Service
public class OracleSaleReportSourceImpl implements OracleSaleReportSource {

  private static final Logger log = LoggerFactory.getLogger(OracleSaleReportSourceImpl.class);

  /** Timeout riêng cho query Sale report (nặng, có thể 2-3 phút với khoảng ngày rộng). */
  private static final int QUERY_TIMEOUT_SECONDS = 300;

  private static final int FETCH_SIZE = 1000;

  /** Kích thước mỗi batch Package ID query vào Oracle (chống vượt quá giới hạn IN 1000 phần tử của Oracle). */
  private static final int PACKAGE_BATCH_SIZE = 500;

  /** Bind khoảng ngày: 'DD-MM-YYYY' khớp TO_DATE trong SQL. */
  private static final DateTimeFormatter DATE_BIND = DateTimeFormatter.ofPattern("dd-MM-yyyy");

  /** Format ngày ra chuỗi giống file report (khớp parser import: dd-MM-yyyy HH:mm:ss). */
  private static final DateTimeFormatter OUT_DATETIME =
      DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

  private static final String SET_SCHEMA = "ALTER SESSION SET current_schema = psp";

  private final ObjectProvider<OracleConnectionManager> connectionProvider;

  /** Pool nền chạy song song từng ngày (platform thread, dùng chung — không tạo pool mỗi request). */
  private final Executor dayExecutor;

  /**
   * Statement đang chạy theo jobId → cho {@link #cancel(UUID)} hủy từ thread khác. Là DANH SÁCH vì 1
   * job có thể chạy nhiều ngày song song (nhiều statement cùng jobId) — cancel phải hủy hết.
   */
  private final Map<UUID, Collection<Statement>> running = new ConcurrentHashMap<>();

  /** Job đã bị yêu cầu hủy → các ngày CHƯA chạy (còn trong hàng đợi) sẽ bỏ qua, không query nữa. */
  private final java.util.Set<UUID> cancelled = ConcurrentHashMap.newKeySet();

  public OracleSaleReportSourceImpl(
      ObjectProvider<OracleConnectionManager> connectionProvider,
      @Qualifier("saleReportDayExecutor") Executor dayExecutor) {
    this.connectionProvider = connectionProvider;
    this.dayExecutor = dayExecutor;
  }

  @Override
  public SaleReportRawData query(LocalDate from, LocalDate to, int maxRows, UUID jobId) {
    try {
      long totalDays = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1;
      if (totalDays <= 1) {
        return querySingleRange(from, to, maxRows, jobId);
      }
      return queryParallelByDay(from, to, maxRows, jobId, totalDays);
    } finally {
      cancelled.remove(jobId); // dọn cờ cho lần sau (jobId là duy nhất, nhưng giữ map gọn)
      running.remove(jobId);
    }
  }

  /**
   * Chia khoảng ngày thành từng ngày riêng, chạy song song trên pool Oracle.
   * Gộp kết quả theo thứ tự ngày.
   */
  private SaleReportRawData queryParallelByDay(
      LocalDate from, LocalDate to, int maxRows, UUID jobId, long totalDays) {
    log.info(
        "Query Oracle Sale report song song: from={}, to={}, {} ngày, maxRows={}",
        from, to, totalDays, maxRows);
    long startMs = System.currentTimeMillis();

    // Tạo danh sách các ngày cần query
    List<LocalDate> days = new ArrayList<>();
    for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
      days.add(d);
    }

    // Gửi mỗi ngày đi query song song trên pool dùng chung (số luồng đồng thời do pool giới hạn).
    @SuppressWarnings("unchecked")
    CompletableFuture<SaleReportRawData>[] futures =
        days.stream()
            .map(
                day ->
                    CompletableFuture.supplyAsync(
                        () -> querySingleRange(day, day, maxRows, jobId), dayExecutor))
            .toArray(CompletableFuture[]::new);

    try {
      CompletableFuture.allOf(futures).join(); // chờ tất cả hoàn thành

      // Gộp kết quả: lấy headers từ batch đầu có dữ liệu, gộp tất cả rows (đã theo thứ tự ngày).
      List<String> headers = null;
      List<String[]> allRows = new ArrayList<>();
      for (CompletableFuture<SaleReportRawData> f : futures) {
        SaleReportRawData data = f.join();
        if (headers == null && !data.headers().isEmpty()) {
          headers = data.headers();
        }
        allRows.addAll(data.rows());
      }
      if (headers == null) {
        headers = List.of();
      }

      log.info(
          "Sale report Oracle song song xong: {} dòng, {} cột, {} ms (from={}, to={}, {} ngày)",
          allRows.size(),
          headers.size(),
          System.currentTimeMillis() - startMs,
          from,
          to,
          totalDays);

      return new SaleReportRawData(headers, allRows);
    } catch (java.util.concurrent.CompletionException e) {
      log.error(
          "Lỗi query Sale report song song từ Oracle sau {} ms: from={}, to={}",
          System.currentTimeMillis() - startMs,
          from,
          to,
          e);
      if (e.getCause() instanceof BusinessException be) {
        throw be;
      }
      throw new BusinessException(ErrorCode.ORACLE_QUERY_FAILED);
    }
  }

  @Override
  public SaleReportRawData queryByPackageIds(List<String> packageIds, int maxRows, UUID jobId) {
    if (packageIds == null || packageIds.isEmpty()) {
      return new SaleReportRawData(List.of(), List.of());
    }
    try {
      if (packageIds.size() <= PACKAGE_BATCH_SIZE) {
        return querySinglePackageBatch(packageIds, maxRows, jobId);
      }
      return queryParallelPackageBatches(packageIds, maxRows, jobId);
    } finally {
      cancelled.remove(jobId);
      running.remove(jobId);
    }
  }

  private SaleReportRawData queryParallelPackageBatches(
      List<String> packageIds, int maxRows, UUID jobId) {
    log.info(
        "Query Oracle Sale report theo Package IDs song song: {} package IDs, maxRows={}",
        packageIds.size(),
        maxRows);
    long startMs = System.currentTimeMillis();

    List<List<String>> batches = new ArrayList<>();
    for (int i = 0; i < packageIds.size(); i += PACKAGE_BATCH_SIZE) {
      batches.add(packageIds.subList(i, Math.min(i + PACKAGE_BATCH_SIZE, packageIds.size())));
    }

    @SuppressWarnings("unchecked")
    CompletableFuture<SaleReportRawData>[] futures =
        batches.stream()
            .map(
                batch ->
                    CompletableFuture.supplyAsync(
                        () -> querySinglePackageBatch(batch, maxRows, jobId), dayExecutor))
            .toArray(CompletableFuture[]::new);

    try {
      CompletableFuture.allOf(futures).join();

      List<String> headers = null;
      List<String[]> allRows = new ArrayList<>();
      for (CompletableFuture<SaleReportRawData> f : futures) {
        SaleReportRawData data = f.join();
        if (headers == null && !data.headers().isEmpty()) {
          headers = data.headers();
        }
        allRows.addAll(data.rows());
      }
      if (headers == null) {
        headers = List.of();
      }

      log.info(
          "Sale report Oracle Package IDs song song xong: {} dòng, {} cột, {} ms ({} package IDs)",
          allRows.size(),
          headers.size(),
          System.currentTimeMillis() - startMs,
          packageIds.size());

      return new SaleReportRawData(headers, allRows);
    } catch (java.util.concurrent.CompletionException e) {
      log.error(
          "Lỗi query Sale report Package IDs từ Oracle sau {} ms: {} package IDs",
          System.currentTimeMillis() - startMs,
          packageIds.size(),
          e);
      if (e.getCause() instanceof BusinessException be) {
        throw be;
      }
      throw new BusinessException(ErrorCode.ORACLE_QUERY_FAILED);
    }
  }

  private SaleReportRawData querySinglePackageBatch(
      List<String> batch, int maxRows, UUID jobId) {
    if (cancelled.contains(jobId)) {
      return new SaleReportRawData(List.of(), List.of());
    }
    JdbcTemplate jdbcTemplate = requireJdbcTemplate();
    long startMs = System.currentTimeMillis();
    try {
      SaleReportRawData data =
          jdbcTemplate.execute(
              (ConnectionCallback<SaleReportRawData>)
                  con -> runPackageBatchQuery(con, batch, maxRows, jobId));
      log.info(
          "Sale report Oracle Package batch xong: {} dòng, {} ms (batch size={})",
          data.rows().size(),
          System.currentTimeMillis() - startMs,
          batch.size());
      return data;
    } catch (DataAccessException e) {
      log.error(
          "Lỗi query Sale report Package batch từ Oracle sau {} ms: batch size={}",
          System.currentTimeMillis() - startMs,
          batch.size(),
          e);
      throw new BusinessException(ErrorCode.ORACLE_QUERY_FAILED);
    }
  }

  private SaleReportRawData runPackageBatchQuery(
      Connection con, List<String> batch, int maxRows, UUID jobId) throws SQLException {
    try (Statement st = con.createStatement()) {
      st.execute(SET_SCHEMA);
    }
    String placeholders = String.join(",", java.util.Collections.nCopies(batch.size(), "?"));
    // Danh sách package xuất hiện 2 lần trong SQL (bộ lọc chính + điều kiện EXISTS lấy index) nên
    // ghép 2 lần placeholders và bind 2 lượt.
    String sql =
        QUERY_BY_PACKAGE_IDS_PREFIX
            + placeholders
            + QUERY_BY_PACKAGE_IDS_MIDDLE
            + placeholders
            + QUERY_BY_PACKAGE_IDS_SUFFIX;
    try (PreparedStatement ps = con.prepareStatement(sql)) {
      ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
      ps.setFetchSize(FETCH_SIZE);
      if (maxRows > 0) {
        ps.setMaxRows(maxRows);
      }
      for (int i = 0; i < batch.size(); i++) {
        ps.setString(i + 1, batch.get(i));
        ps.setString(batch.size() + i + 1, batch.get(i));
      }
      registerStatement(jobId, ps);
      try (ResultSet rs = ps.executeQuery()) {
        return extract(rs);
      } finally {
        unregisterStatement(jobId, ps);
      }
    }
  }

  /** Query đơn cho 1 khoảng ngày (from → to). Nếu job đã bị hủy → bỏ qua (trả rỗng), không query. */
  private SaleReportRawData querySingleRange(
      LocalDate from, LocalDate to, int maxRows, UUID jobId) {
    if (cancelled.contains(jobId)) {
      log.info("Bỏ qua ngày {} của job {} (đã hủy).", from, jobId);
      return new SaleReportRawData(List.of(), List.of());
    }
    JdbcTemplate jdbcTemplate = requireJdbcTemplate();
    String fromStr = DATE_BIND.format(from);
    String toStr = DATE_BIND.format(to);
    log.info("Query Oracle Sale report: from={}, to={}, maxRows={}", from, to, maxRows);
    long startMs = System.currentTimeMillis();
    try {
      SaleReportRawData data =
          jdbcTemplate.execute(
              (ConnectionCallback<SaleReportRawData>)
                  con -> runQuery(con, fromStr, toStr, maxRows, jobId));
      log.info(
          "Sale report Oracle xong: {} dòng, {} cột, {} ms (from={}, to={})",
          data.rows().size(),
          data.headers().size(),
          System.currentTimeMillis() - startMs,
          from,
          to);
      return data;
    } catch (DataAccessException e) {
      log.error(
          "Lỗi query Sale report từ Oracle sau {} ms: from={}, to={}",
          System.currentTimeMillis() - startMs,
          from,
          to,
          e);
      throw new BusinessException(ErrorCode.ORACLE_QUERY_FAILED);
    }
  }

  private SaleReportRawData runQuery(
      Connection con, String fromStr, String toStr, int maxRows, UUID jobId) throws SQLException {
    try (Statement st = con.createStatement()) {
      st.execute(SET_SCHEMA); // query dùng tên bảng trần → cần current_schema
    }
    try (PreparedStatement ps = con.prepareStatement(QUERY)) {
      ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
      ps.setFetchSize(FETCH_SIZE);
      if (maxRows > 0) {
        ps.setMaxRows(maxRows);
      }
      ps.setString(1, fromStr);
      ps.setString(2, toStr);
      registerStatement(jobId, ps); // đăng ký để cancel() có thể hủy giữa chừng (nhiều ngày/job)
      try (ResultSet rs = ps.executeQuery()) {
        return extract(rs);
      } finally {
        unregisterStatement(jobId, ps);
      }
    }
  }

  private void registerStatement(UUID jobId, Statement ps) {
    running.computeIfAbsent(jobId, k -> new CopyOnWriteArrayList<>()).add(ps);
  }

  private void unregisterStatement(UUID jobId, Statement ps) {
    running.computeIfPresent(
        jobId,
        (k, list) -> {
          list.remove(ps);
          return list.isEmpty() ? null : list; // trả null → xoá key khỏi map
        });
  }

  @Override
  public void cancel(UUID jobId) {
    cancelled.add(jobId); // chặn các ngày còn trong hàng đợi chưa chạy
    Collection<Statement> statements = running.get(jobId);
    if (statements == null || statements.isEmpty()) {
      return; // không có statement đang chạy (mới chỉ có ngày trong hàng đợi) → cờ trên đủ để chặn
    }
    // Hủy TẤT CẢ statement của job (mỗi ngày chạy song song là 1 statement).
    for (Statement st : statements) {
      try {
        st.cancel(); // JDBC cho phép gọi từ thread khác → Oracle nhận break, query dừng (ORA-01013)
      } catch (SQLException e) {
        log.warn("Không hủy được 1 statement của Sale report job {}: {}", jobId, e.getMessage());
      }
    }
    log.info("Đã gửi hủy {} statement của Sale report job {}", statements.size(), jobId);
  }

  /** Đọc toàn bộ ResultSet thành headers (metadata) + rows string. */
  private static SaleReportRawData extract(ResultSet rs) throws SQLException {
    ResultSetMetaData md = rs.getMetaData();
    int cols = md.getColumnCount();
    List<String> headers = new ArrayList<>(cols);
    for (int i = 1; i <= cols; i++) {
      headers.add(md.getColumnLabel(i));
    }
    List<String[]> rows = new ArrayList<>();
    while (rs.next()) {
      String[] row = new String[cols];
      for (int i = 1; i <= cols; i++) {
        row[i - 1] = format(rs.getObject(i));
      }
      rows.add(row);
    }
    return new SaleReportRawData(headers, rows);
  }

  /** Value → chuỗi: ngày format dd-MM-yyyy HH:mm:ss; số plain; null → "". */
  private static String format(Object v) {
    if (v == null) {
      return "";
    }
    if (v instanceof Timestamp ts) {
      return OUT_DATETIME.format(ts.toLocalDateTime());
    }
    if (v instanceof java.sql.Date d) {
      return OUT_DATETIME.format(d.toLocalDate().atStartOfDay());
    }
    if (v instanceof BigDecimal bd) {
      return bd.toPlainString();
    }
    return String.valueOf(v);
  }

  private JdbcTemplate requireJdbcTemplate() {
    OracleConnectionManager manager = connectionProvider.getIfAvailable();
    if (manager == null) {
      throw new BusinessException(ErrorCode.ORACLE_NOT_CONFIGURED);
    }
    return manager.jdbcTemplate();
  }

  /**
   * Query Sale report theo KHOẢNG NGÀY {@code d_order} — bản người dùng chạy tay để export CSV, chỉ
   * thay danh sách package_id cứng bằng 2 bind {@code ?}.
   */
  private static final String QUERY =
      """
      SELECT
          TO_CHAR(t2.d_create, 'DD-MM-YYYY HH24:MI:SS')                        AS d_order
        , t3.d_accepted
        , t3.shipped_date
        , decode(t2.s_source, 'platform', 'plf', 'fba', 'fba', 'dropship')     AS order_type
        , nvl(t3.ff_state, 'not proccesed')                                    AS state
        , t3.s_package_id                                                      AS package_id
        , t1.s_order_id
        , t1.s_bg_sku                                                          AS burger_sku
        , nvl(t3.sup_sku, t1.s_expected_sup_sku)                               AS sup_sku
        , t1.s_variant_name                                                    AS product
        , coalesce(rf.n_quantity, t3.n_quantity, t1.n_quantity)                AS quantity
        , nvl2(t1.s_design_front_id, 1, 0)                                     AS front
        , nvl2(t1.s_design_back_id, 1, 0)                                      AS back
        , JSON_VALUE(JSON_QUERY(t1.s_additional_sides, '$.designs'), '$.size()') AS other_sides
        , nvl2(t3.d_accepted, t3.side,
               decode(t1.s_source, 'camp',
                      (SELECT count(s_id)
                         FROM tb_product_design
                        WHERE tb_product_design.s_product_id = t1.s_product_id
                          AND tb_product_design.s_state = 'approved'),
                      nvl2(t1.s_design_front_url, 1, 0) + nvl2(t1.s_design_back_url, 1, 0)))
          + nvl(t1.s_additional_sides.designs.size(), 0)                       AS side
        , coalesce(rf.s_amount, t1.s_amount)                                   AS seller_paid
        , coalesce(rf.s_amount_buyer, t1.s_amount_buyer)                       AS buyer_paid
        , t1.s_price
        , t1.s_base_cost                                                       AS buyer_cost
        , t1.s_shipping_fee                                                    AS buyer_shipping_fee
        , t1.s_clone_price                                                     AS clone_price
        , t1.s_tax_amount                                                      AS tax
        , CASE WHEN t3.s_partner_id = 'UvpbyhyuFEa1nFh5'
                    AND t5.s_country_code = 'US'
                    AND t5.s_add_state = 'CA'
               THEN 0.085 * t1.s_base_cost ELSE 0 END                          AS due_tax
        , t1.s_discount_amount                                                 AS discount
        , CASE WHEN t2.s_source = 'platform'
                    AND (t8.s_payment_name LIKE 'burgerprints%'
                         OR t8.s_payment_name = 'scoutmaster-demi.byburgerprints.com_stripe_806')
               THEN round(t1.s_amount_buyer - nvl(rf.s_amount_buyer, 0)
                          - (t1.s_amount - nvl(rf.s_amount, 0))
                          - (t1.s_amount_buyer * t8.process_rate + 0.3)
                          - t1.s_amount_buyer * nvl(pricingmo.s_transaction_fee, 0), 2)
               ELSE 0 END                                                      AS seller_profit
        , t3.sup_cost
        , t3.sup_shipping_fee
        , CASE WHEN t2.s_source = 'platform'
                    AND (t8.s_payment_name LIKE 'burgerprints%'
                         OR t8.s_payment_name = 'scoutmaster-demi.byburgerprints.com_stripe_806')
               THEN t8.process_rate ELSE '0.00' END                            AS s_process_fee
        , 0                                                                    AS ref_cost
        , ra.refund_amount
        , ra.refund_date
        , t5.s_name                                                            AS customer_name
        , t5.s_add_state                                                       AS add_state
        , t5.s_add_line1 || ', ' || t5.s_postal_code || ', ' || t5.s_add_city || ', '
          || t5.s_add_state || ', ' || coalesce(t5.s_country_name, t5.s_country_code) AS customer_address
        , t6.s_name                                                            AS country
        , t3.s_shipping_tracking_code                                          AS tracking_code
        , nvl(t2.s_shipping_method, 'standard')                                AS s_shipping_method
        , t3.partner_name
        , t4.s_id                                                              AS seller_id
        , t4.s_email                                                           AS seller_email
        , t8.s_method                                                          AS payment_method
        , decode(t8.s_method, 'payoneer', t8.s_token_id,
                              'paypal',   t8.s_paypal_sale_id, t8.s_txn_id)    AS transaction_id
        , t8.s_payment_name                                                    AS account_payment
        , TO_CHAR(t2.d_order, 'DD-MM-YYYY HH24:MI:SS')                         AS payment_date
        , t1.s_amount - t3.sup_cost - t3.shipping_cost
          - (t1.n_quantity * (t1.s_price - t1.s_base_cost))                    AS loss_profit
        , (SELECT sg.s_name FROM tb_shipping_group_v2 sg
            WHERE sg.s_id = t1.s_shipping_group_id)                            AS shipping_group
        , CASE WHEN t1.s_location IS NOT NULL THEN 'v3'
               WHEN t1.s_location IS NULL AND t2.s_source = 'platform' THEN 'v3'
               ELSE 'v2' END                                                   AS plf_version
        , t5.s_postal_code                                                     AS zip_code
        , t2.s_domain
        , CASE WHEN t5.s_country_code = 'US'
               THEN (SELECT svl.s_estimated_zone
                       FROM tb_shipping_vendor_log svl
                      WHERE svl.s_package_id = t3.s_package_id
                      ORDER BY svl.d_create DESC FETCH FIRST 1 ROW ONLY)
               ELSE '' END                                                     AS s_usps_shipping_zone
        , t2.s_reference_order                                                 AS ref_order
        , t2.s_production_method
        , t1.s_expected_sup_sku                                                AS bgp_ff_sku
        , t3.s_partner_tax_snapshot
        , t3.s_shipping_paid_by
        , JSON_VALUE(t2.s_additional_service, '$.name')                        AS scanlabel
        , t2.s_additional_service
        , t2.s_ioss_number                                                     AS ioss
        , t3.sup_label_cost
        , t3.sup_tax_cost
        , ROW_NUMBER() OVER (
              PARTITION BY (t1.s_order_id || '#' || t1.s_shipping_group_id)
              ORDER BY t1.s_order_id,
                       TO_NUMBER(t1.s_shipping_fee DEFAULT 0 ON CONVERSION ERROR) DESC
          )                                                                    AS shipping_seq
      FROM tb_dropship_order_product t1
      JOIN tb_dropship_order t2 ON t1.s_order_id    = t2.s_id
      JOIN tb_user           t4 ON t4.s_id          = t2.s_user_id
      JOIN tb_shipping       t5 ON t2.s_shipping_id = t5.s_id
      LEFT JOIN asp.tb_country t6 ON t5.s_country_code = t6.s_iso_alpha_code
      OUTER APPLY (
          SELECT tbp.s_method, tbp.s_payment_name, tbp.s_token_id, tbp.s_paypal_sale_id,
                 tbp.s_txn_id, '0.00' AS process_rate, '0.00' AS transaction_fee
            FROM tb_payment tbp
           WHERE tbp.s_order_id = t1.s_order_id
             AND tbp.s_type  = 'sale'
             AND tbp.s_state = 'approved'
           ORDER BY d_create FETCH FIRST 1 ROW ONLY
      ) t8
      OUTER APPLY (
          SELECT ff.d_accepted                                                   AS dd_accepted
               , ff.d_create_shipping_code                                       AS dd_shipped
               , TO_CHAR(ff.d_accepted, 'DD-MM-YYYY HH24:MI:SS')                 AS d_accepted
               , TO_CHAR(ff.d_create_shipping_code, 'DD-MM-YYYY HH24:MI:SS')     AS shipped_date
               , ff.s_shipping_method
               , ff.s_shipping_tracking_code
               , ff.s_package_id
               , ff.n_quantity
               , decode(instr(ff.s_sku, 'BGP-'), 1,
                        substr(ff.s_sku, instr(ff.s_sku, '-', 1, 2) + 1), ff.s_sku) AS sup_sku
               , ff.s_state                                                      AS ff_state
               , tb_partner.s_name                                               AS partner_name
               , ff.s_partner_id
               , (nvl(ff.s_product_cost, 0) +
                  CASE WHEN json_exists(ff.s_print_cost, '$.*')
                       THEN nvl((SELECT sum(jt.v)
                                   FROM json_table(ff.s_print_cost, '$.*'
                                                   COLUMNS (v NUMBER PATH '$')) jt), 0)
                       ELSE nvl(to_number(ff.s_print_cost), 0)
                  END)                                                           AS sup_cost
               , CASE WHEN json_exists(ff.s_print_cost, '$.*')
                      THEN nvl(json_value(ff.s_print_cost, '$.LABEL_PACKAGE_FEE' RETURNING NUMBER NULL ON ERROR), 0)
                         + nvl(json_value(ff.s_print_cost, '$.LABEL_ITEM_FEE'    RETURNING NUMBER NULL ON ERROR), 0)
                      ELSE nvl(to_number(ff.s_print_cost DEFAULT NULL ON CONVERSION ERROR), 0)
                 END                                                             AS sup_label_cost
               , TO_NUMBER(ff.s_partner_tax DEFAULT 0 ON CONVERSION ERROR)       AS sup_tax_cost
               , nvl(ff.s_shipping_cost, 0)                                      AS shipping_cost
               , nvl(ff.s_shipping_cost, 'n/a')                                  AS sup_shipping_fee
               , nvl2(ff.s_front_image_url, 1, 0) + nvl2(ff.s_back_image_url, 1, 0) AS side
               , ff.s_sku
               , ff.s_partner_tax_snapshot
               , ff.s_shipping_paid_by
            FROM tb_fulfillment_detail ff
            JOIN asp.tb_partner ON ff.s_partner_id = tb_partner.s_id
           WHERE ff.s_order_product_id = t1.s_id
             AND ff.s_state NOT IN ('cancelled', 'deleted')
      ) t3
      OUTER APPLY (
          SELECT rf.n_quantity, rf.s_amount, rf.s_amount_buyer
            FROM tb_dropship_order_refund rf
           WHERE rf.s_order_product_id = t1.s_id
             AND rf.s_state = 'approved'
             AND rf.n_quantity > 0
      ) rf
      OUTER APPLY (
          SELECT sum(rr.s_amount) AS refund_amount, max(rr.d_create) AS refund_date
            FROM tb_dropship_order_refund rr
           WHERE rr.s_order_product_id = t1.s_id
      ) ra
      OUTER APPLY (
          SELECT tb_pricing.s_transaction_fee
            FROM tb_pricing
           WHERE tb_pricing.s_id = t4.s_pricing_id
      ) pricingmo
      WHERE t2.s_state IN ('placed','processed','in_review','shipped','delivered',
                           'partially_refund','refunded')
        AND ( t1.s_state = 'approved'
              OR ( t1.s_state = 'deleted'
                   AND EXISTS (SELECT 1 FROM tb_dropship_order_refund r
                                WHERE r.s_order_product_id = t1.s_id) ) )
        AND (t2.d_order >= TO_DATE(?, 'DD-MM-YYYY')
             AND t2.d_order < TO_DATE(?, 'DD-MM-YYYY') + 1)
      ORDER BY t3.s_package_id
      """;

  /**
   * Cùng query trên nhưng lọc theo DANH SÁCH PACKAGE ID lấy từ file xưởng. Ghép:
   * {@code PREFIX + placeholders + MIDDLE + placeholders + SUFFIX} — danh sách bind HAI LẦN vì
   * điều kiện {@code EXISTS} ở cuối (giữ theo query gốc để Oracle đi từ index s_package_id) cần
   * chính danh sách đó.
   */
  private static final String QUERY_BY_PACKAGE_IDS_PREFIX =
      """
      SELECT
          TO_CHAR(t2.d_create, 'DD-MM-YYYY HH24:MI:SS')                        AS d_order
        , t3.d_accepted
        , t3.shipped_date
        , decode(t2.s_source, 'platform', 'plf', 'fba', 'fba', 'dropship')     AS order_type
        , nvl(t3.ff_state, 'not proccesed')                                    AS state
        , t3.s_package_id                                                      AS package_id
        , t1.s_order_id
        , t1.s_bg_sku                                                          AS burger_sku
        , nvl(t3.sup_sku, t1.s_expected_sup_sku)                               AS sup_sku
        , t1.s_variant_name                                                    AS product
        , coalesce(rf.n_quantity, t3.n_quantity, t1.n_quantity)                AS quantity
        , nvl2(t1.s_design_front_id, 1, 0)                                     AS front
        , nvl2(t1.s_design_back_id, 1, 0)                                      AS back
        , JSON_VALUE(JSON_QUERY(t1.s_additional_sides, '$.designs'), '$.size()') AS other_sides
        , nvl2(t3.d_accepted, t3.side,
               decode(t1.s_source, 'camp',
                      (SELECT count(s_id)
                         FROM tb_product_design
                        WHERE tb_product_design.s_product_id = t1.s_product_id
                          AND tb_product_design.s_state = 'approved'),
                      nvl2(t1.s_design_front_url, 1, 0) + nvl2(t1.s_design_back_url, 1, 0)))
          + nvl(t1.s_additional_sides.designs.size(), 0)                       AS side
        , coalesce(rf.s_amount, t1.s_amount)                                   AS seller_paid
        , coalesce(rf.s_amount_buyer, t1.s_amount_buyer)                       AS buyer_paid
        , t1.s_price
        , t1.s_base_cost                                                       AS buyer_cost
        , t1.s_shipping_fee                                                    AS buyer_shipping_fee
        , t1.s_clone_price                                                     AS clone_price
        , t1.s_tax_amount                                                      AS tax
        , CASE WHEN t3.s_partner_id = 'UvpbyhyuFEa1nFh5'
                    AND t5.s_country_code = 'US'
                    AND t5.s_add_state = 'CA'
               THEN 0.085 * t1.s_base_cost ELSE 0 END                          AS due_tax
        , t1.s_discount_amount                                                 AS discount
        , CASE WHEN t2.s_source = 'platform'
                    AND (t8.s_payment_name LIKE 'burgerprints%'
                         OR t8.s_payment_name = 'scoutmaster-demi.byburgerprints.com_stripe_806')
               THEN round(t1.s_amount_buyer - nvl(rf.s_amount_buyer, 0)
                          - (t1.s_amount - nvl(rf.s_amount, 0))
                          - (t1.s_amount_buyer * t8.process_rate + 0.3)
                          - t1.s_amount_buyer * nvl(pricingmo.s_transaction_fee, 0), 2)
               ELSE 0 END                                                      AS seller_profit
        , t3.sup_cost
        , t3.sup_shipping_fee
        , CASE WHEN t2.s_source = 'platform'
                    AND (t8.s_payment_name LIKE 'burgerprints%'
                         OR t8.s_payment_name = 'scoutmaster-demi.byburgerprints.com_stripe_806')
               THEN t8.process_rate ELSE '0.00' END                            AS s_process_fee
        , 0                                                                    AS ref_cost
        , ra.refund_amount
        , ra.refund_date
        , t5.s_name                                                            AS customer_name
        , t5.s_add_state                                                       AS add_state
        , t5.s_add_line1 || ', ' || t5.s_postal_code || ', ' || t5.s_add_city || ', '
          || t5.s_add_state || ', ' || coalesce(t5.s_country_name, t5.s_country_code) AS customer_address
        , t6.s_name                                                            AS country
        , t3.s_shipping_tracking_code                                          AS tracking_code
        , nvl(t2.s_shipping_method, 'standard')                                AS s_shipping_method
        , t3.partner_name
        , t4.s_id                                                              AS seller_id
        , t4.s_email                                                           AS seller_email
        , t8.s_method                                                          AS payment_method
        , decode(t8.s_method, 'payoneer', t8.s_token_id,
                              'paypal',   t8.s_paypal_sale_id, t8.s_txn_id)    AS transaction_id
        , t8.s_payment_name                                                    AS account_payment
        , TO_CHAR(t2.d_order, 'DD-MM-YYYY HH24:MI:SS')                         AS payment_date
        , t1.s_amount - t3.sup_cost - t3.shipping_cost
          - (t1.n_quantity * (t1.s_price - t1.s_base_cost))                    AS loss_profit
        , (SELECT sg.s_name FROM tb_shipping_group_v2 sg
            WHERE sg.s_id = t1.s_shipping_group_id)                            AS shipping_group
        , CASE WHEN t1.s_location IS NOT NULL THEN 'v3'
               WHEN t1.s_location IS NULL AND t2.s_source = 'platform' THEN 'v3'
               ELSE 'v2' END                                                   AS plf_version
        , t5.s_postal_code                                                     AS zip_code
        , t2.s_domain
        , CASE WHEN t5.s_country_code = 'US'
               THEN (SELECT svl.s_estimated_zone
                       FROM tb_shipping_vendor_log svl
                      WHERE svl.s_package_id = t3.s_package_id
                      ORDER BY svl.d_create DESC FETCH FIRST 1 ROW ONLY)
               ELSE '' END                                                     AS s_usps_shipping_zone
        , t2.s_reference_order                                                 AS ref_order
        , t2.s_production_method
        , t1.s_expected_sup_sku                                                AS bgp_ff_sku
        , t3.s_partner_tax_snapshot
        , t3.s_shipping_paid_by
        , JSON_VALUE(t2.s_additional_service, '$.name')                        AS scanlabel
        , t2.s_additional_service
        , t2.s_ioss_number                                                     AS ioss
        , t3.sup_label_cost
        , t3.sup_tax_cost
        , ROW_NUMBER() OVER (
              PARTITION BY (t1.s_order_id || '#' || t1.s_shipping_group_id)
              ORDER BY t1.s_order_id,
                       TO_NUMBER(t1.s_shipping_fee DEFAULT 0 ON CONVERSION ERROR) DESC
          )                                                                    AS shipping_seq
      FROM tb_dropship_order_product t1
      JOIN tb_dropship_order t2 ON t1.s_order_id    = t2.s_id
      JOIN tb_user           t4 ON t4.s_id          = t2.s_user_id
      JOIN tb_shipping       t5 ON t2.s_shipping_id = t5.s_id
      LEFT JOIN asp.tb_country t6 ON t5.s_country_code = t6.s_iso_alpha_code
      OUTER APPLY (
          SELECT tbp.s_method, tbp.s_payment_name, tbp.s_token_id, tbp.s_paypal_sale_id,
                 tbp.s_txn_id, '0.00' AS process_rate, '0.00' AS transaction_fee
            FROM tb_payment tbp
           WHERE tbp.s_order_id = t1.s_order_id
             AND tbp.s_type  = 'sale'
             AND tbp.s_state = 'approved'
           ORDER BY d_create FETCH FIRST 1 ROW ONLY
      ) t8
      OUTER APPLY (
          SELECT ff.d_accepted                                                   AS dd_accepted
               , ff.d_create_shipping_code                                       AS dd_shipped
               , TO_CHAR(ff.d_accepted, 'DD-MM-YYYY HH24:MI:SS')                 AS d_accepted
               , TO_CHAR(ff.d_create_shipping_code, 'DD-MM-YYYY HH24:MI:SS')     AS shipped_date
               , ff.s_shipping_method
               , ff.s_shipping_tracking_code
               , ff.s_package_id
               , ff.n_quantity
               , decode(instr(ff.s_sku, 'BGP-'), 1,
                        substr(ff.s_sku, instr(ff.s_sku, '-', 1, 2) + 1), ff.s_sku) AS sup_sku
               , ff.s_state                                                      AS ff_state
               , tb_partner.s_name                                               AS partner_name
               , ff.s_partner_id
               , (nvl(ff.s_product_cost, 0) +
                  CASE WHEN json_exists(ff.s_print_cost, '$.*')
                       THEN nvl((SELECT sum(jt.v)
                                   FROM json_table(ff.s_print_cost, '$.*'
                                                   COLUMNS (v NUMBER PATH '$')) jt), 0)
                       ELSE nvl(to_number(ff.s_print_cost), 0)
                  END)                                                           AS sup_cost
               , CASE WHEN json_exists(ff.s_print_cost, '$.*')
                      THEN nvl(json_value(ff.s_print_cost, '$.LABEL_PACKAGE_FEE' RETURNING NUMBER NULL ON ERROR), 0)
                         + nvl(json_value(ff.s_print_cost, '$.LABEL_ITEM_FEE'    RETURNING NUMBER NULL ON ERROR), 0)
                      ELSE nvl(to_number(ff.s_print_cost DEFAULT NULL ON CONVERSION ERROR), 0)
                 END                                                             AS sup_label_cost
               , TO_NUMBER(ff.s_partner_tax DEFAULT 0 ON CONVERSION ERROR)       AS sup_tax_cost
               , nvl(ff.s_shipping_cost, 0)                                      AS shipping_cost
               , nvl(ff.s_shipping_cost, 'n/a')                                  AS sup_shipping_fee
               , nvl2(ff.s_front_image_url, 1, 0) + nvl2(ff.s_back_image_url, 1, 0) AS side
               , ff.s_sku
               , ff.s_partner_tax_snapshot
               , ff.s_shipping_paid_by
            FROM tb_fulfillment_detail ff
            JOIN asp.tb_partner ON ff.s_partner_id = tb_partner.s_id
           WHERE ff.s_order_product_id = t1.s_id
             AND ff.s_state NOT IN ('cancelled', 'deleted')
      ) t3
      OUTER APPLY (
          SELECT rf.n_quantity, rf.s_amount, rf.s_amount_buyer
            FROM tb_dropship_order_refund rf
           WHERE rf.s_order_product_id = t1.s_id
             AND rf.s_state = 'approved'
             AND rf.n_quantity > 0
      ) rf
      OUTER APPLY (
          SELECT sum(rr.s_amount) AS refund_amount, max(rr.d_create) AS refund_date
            FROM tb_dropship_order_refund rr
           WHERE rr.s_order_product_id = t1.s_id
      ) ra
      OUTER APPLY (
          SELECT tb_pricing.s_transaction_fee
            FROM tb_pricing
           WHERE tb_pricing.s_id = t4.s_pricing_id
      ) pricingmo
      WHERE t2.s_state IN ('placed','processed','in_review','shipped','delivered',
                           'partially_refund','refunded')
        AND ( t1.s_state = 'approved'
              OR ( t1.s_state = 'deleted'
                   AND EXISTS (SELECT 1 FROM tb_dropship_order_refund r
                                WHERE r.s_order_product_id = t1.s_id) ) )
        AND t3.s_package_id IN (
      """;

  private static final String QUERY_BY_PACKAGE_IDS_MIDDLE =
      """
      )
        -- Dieu kien duoi day de Oracle di tu index s_package_id (theo query goc: dung xoa).
        AND EXISTS (SELECT 1
                      FROM tb_fulfillment_detail ffd
                     WHERE ffd.s_order_product_id = t1.s_id
                       AND ffd.s_state NOT IN ('cancelled','deleted')
                       AND ffd.s_package_id IN (
      """;

  private static final String QUERY_BY_PACKAGE_IDS_SUFFIX =
      """
      ))
      ORDER BY t3.s_package_id
      """;
}
