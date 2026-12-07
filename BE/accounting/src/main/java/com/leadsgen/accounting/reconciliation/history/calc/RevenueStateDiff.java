package com.leadsgen.accounting.reconciliation.history.calc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * So sánh trạng thái kỳ đối soát trước / sau 1 đợt thay đổi (thuần — không truy cập DB).
 *
 * <p>Mã băm 1 đơn = SHA-256 trên nội dung dòng đơn + các dòng line-item, BỎ id và created_at: thao
 * tác tính lại xoá rồi ghi lại dòng (id, thời điểm tạo mới) dù số không đổi — không được coi là
 * "thay đổi".
 */
public final class RevenueStateDiff {

  static final String MATCHED = "MATCHED";

  /** Trường cấp đơn hiển thị ở lịch sử, theo thứ tự hiển thị. */
  private static final Map<String, String> ORDER_FIELDS = new LinkedHashMap<>();

  static {
    ORDER_FIELDS.put("status", "STATUS");
    ORDER_FIELDS.put("sellerTier", "TIER");
    ORDER_FIELDS.put("baseSelf", "BASE");
    ORDER_FIELDS.put("shipSelf", "SHIP");
    ORDER_FIELDS.put("taxSelf", "TAX");
    ORDER_FIELDS.put("scanSelf", "SCAN");
    ORDER_FIELDS.put("discount", "DISCOUNT");
    ORDER_FIELDS.put("buyerPaidSelf", "TOTAL");
    ORDER_FIELDS.put("buyerPaidActual", "PAID");
    ORDER_FIELDS.put("diff", "DIFF");
    ORDER_FIELDS.put("note", "NOTE");
  }

  private RevenueStateDiff() {}

  /** Kết quả so sánh: đơn đổi (sắp theo mã), các mục thay đổi, mã băm SAU của từng đơn đổi. */
  public record Result(
      List<String> changedOrderIds,
      List<HistoryChange> changes,
      Map<String, String> afterHashes,
      int ordersMatchedAfter) {}

  public static Result diff(Map<String, OrderState> before, Map<String, OrderState> after) {
    TreeSet<String> ids = new TreeSet<>(before.keySet());
    ids.addAll(after.keySet());
    List<String> changed = new ArrayList<>();
    List<HistoryChange> changes = new ArrayList<>();
    Map<String, String> afterHashes = new HashMap<>();
    int matchedAfter = 0;
    for (String id : ids) {
      OrderState b = before.getOrDefault(id, OrderState.absent(id));
      OrderState a = after.getOrDefault(id, OrderState.absent(id));
      String hashAfter = hash(a);
      if (hash(b).equals(hashAfter)) {
        continue;
      }
      changed.add(id);
      afterHashes.put(id, hashAfter);
      changes.addAll(fieldChanges(b, a));
      if (a.exists() && MATCHED.equals(text(a.order().get("status")))) {
        matchedAfter++;
      }
    }
    return new Result(changed, changes, afterHashes, matchedAfter);
  }

  /** Mã băm trạng thái 1 đơn; đơn không tồn tại có mã băm cố định. */
  public static String hash(OrderState state) {
    if (!state.exists()) {
      return "absent";
    }
    StringBuilder sb = new StringBuilder(canonical(state.order()));
    state.lines().stream().map(RevenueStateDiff::canonical).sorted().forEach(l -> sb.append('\n').append(l));
    return sha256(sb.toString());
  }

  private static List<HistoryChange> fieldChanges(OrderState b, OrderState a) {
    List<HistoryChange> out = new ArrayList<>();
    for (Map.Entry<String, String> f : ORDER_FIELDS.entrySet()) {
      JsonNode vb = b.exists() ? b.order().get(f.getKey()) : null;
      JsonNode va = a.exists() ? a.order().get(f.getKey()) : null;
      if (!sameValue(vb, va)) {
        out.add(new HistoryChange(a.orderId(), f.getValue(), text(vb), text(va)));
      }
    }
    if (out.isEmpty()) {
      // Số tổng của đơn không đổi nhưng chi tiết dòng đổi (vd chỉ sửa ghi chú dòng / cờ sửa tay).
      out.add(new HistoryChange(a.orderId(), "LINES", b.lines().size() + " dòng", a.lines().size() + " dòng"));
    }
    return out;
  }

  static boolean sameValue(JsonNode x, JsonNode y) {
    boolean xNull = x == null || x.isNull();
    boolean yNull = y == null || y.isNull();
    if (xNull || yNull) {
      return xNull && yNull;
    }
    if (x.isNumber() && y.isNumber()) {
      return x.decimalValue().compareTo(y.decimalValue()) == 0;
    }
    return Objects.equals(x.asText(), y.asText());
  }

  static String text(JsonNode node) {
    if (node == null || node.isNull()) {
      return null;
    }
    if (node.isNumber()) {
      BigDecimal v = node.decimalValue();
      return v.scale() < 0 ? v.setScale(0).toPlainString() : v.toPlainString();
    }
    return node.asText();
  }

  private static String canonical(ObjectNode node) {
    ObjectNode copy = node.deepCopy();
    copy.remove("id");
    copy.remove("createdAt");
    return copy.toString();
  }

  private static String sha256(String text) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("JVM thiếu SHA-256", e);
    }
  }
}
