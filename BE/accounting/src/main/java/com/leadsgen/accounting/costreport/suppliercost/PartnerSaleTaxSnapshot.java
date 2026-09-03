package com.leadsgen.accounting.costreport.suppliercost;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Đọc cột {@code S_PARTNER_TAX_SNAPSHOT} của Sale report → THUẾ SUẤT sale tax của dòng.
 *
 * <p>Dạng dữ liệu (vd đơn RVPrint ship vào bang NY):
 *
 * <pre>{@code
 * {"taxType":"SALE_TAX","backfill":true,"amount":3.14,"selfLabel":0,
 *  "rules":[{"id":"ptx_rvprint_ny","compute":"PERCENT","value":0.0854,
 *            "base":"PRODUCT_PLUS_SHIP","config":{"shipping_state":"NY"}}]}
 * }</pre>
 *
 * <p>Chỉ nhận đúng khuôn mà nghiệp vụ đã chốt cách tính: {@code taxType = SALE_TAX} và rule {@code
 * compute = PERCENT} + {@code base = PRODUCT_PLUS_SHIP} → thuế = {@code value × (base + ship)}. Mọi
 * dạng khác trả {@code null} kèm log WARN — thà không thu còn hơn thu bằng công thức đoán.
 *
 * <p>Cố ý KHÔNG dùng {@code amount} có sẵn trong snapshot: đó là số của PARTNER tính trên base/ship
 * của họ, còn giá vốn TỰ TÍNH phải nhân trên base/ship của mình. Chênh lệch giữa hai số là thứ đối
 * soát cần thấy.
 */
public final class PartnerSaleTaxSnapshot {

  private static final Logger log = LoggerFactory.getLogger(PartnerSaleTaxSnapshot.class);
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String SALE_TAX = "SALE_TAX";
  private static final String PERCENT = "PERCENT";
  private static final String BASE_PRODUCT_PLUS_SHIP = "PRODUCT_PLUS_SHIP";

  private PartnerSaleTaxSnapshot() {}

  /**
   * Thuế suất sale tax (dạng phân số, vd {@code 0.0854}); {@code null} = dòng không có sale tax
   * hoặc snapshot không đúng khuôn đã chốt.
   *
   * <p>Nhiều rule PERCENT thì CỘNG lại — bang có thể xếp nhiều tầng thuế (state + county + city).
   */
  public static BigDecimal rateOf(String json) {
    if (json == null || json.isBlank()) {
      return null;
    }
    JsonNode root;
    try {
      root = MAPPER.readTree(json);
    } catch (Exception e) {
      log.warn("S_PARTNER_TAX_SNAPSHOT không phải JSON hợp lệ, bỏ qua: {}", abbreviate(json));
      return null;
    }
    if (!SALE_TAX.equalsIgnoreCase(root.path("taxType").asText())) {
      return null; // loại thuế khác (vd VAT/IOSS) — không thuộc luật này
    }
    BigDecimal total = null;
    for (JsonNode rule : root.path("rules")) {
      BigDecimal rate = rateOfRule(rule, json);
      if (rate != null) {
        total = total == null ? rate : total.add(rate);
      }
    }
    if (total == null) {
      log.warn(
          "S_PARTNER_TAX_SNAPSHOT là SALE_TAX nhưng không có rule dùng được: {}", abbreviate(json));
    }
    return total;
  }

  /** Thuế suất của 1 rule; null = rule không đúng khuôn (đã log). */
  private static BigDecimal rateOfRule(JsonNode rule, String json) {
    String compute = rule.path("compute").asText();
    String base = rule.path("base").asText();
    if (!PERCENT.equalsIgnoreCase(compute) || !BASE_PRODUCT_PLUS_SHIP.equalsIgnoreCase(base)) {
      log.warn(
          "Rule sale tax lạ (compute={}, base={}) — chưa có luật tính, bỏ qua: {}",
          compute,
          base,
          abbreviate(json));
      return null;
    }
    JsonNode value = rule.path("value");
    if (!value.isNumber() || value.decimalValue().signum() <= 0) {
      log.warn("Rule sale tax thiếu/sai value, bỏ qua: {}", abbreviate(json));
      return null;
    }
    return value.decimalValue();
  }

  private static String abbreviate(String json) {
    return json.length() <= 200 ? json : json.substring(0, 200) + "…";
  }
}
