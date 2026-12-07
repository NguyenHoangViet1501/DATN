package com.leadsgen.accounting.reconciliation.history.calc;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Chuyển entity ↔ JSON và nén / giải nén dữ liệu lịch sử (thuần — không truy cập DB).
 *
 * <p>Dùng ObjectMapper RIÊNG (không phải bean Spring): đọc/ghi thẳng theo field của entity, giữ
 * nguyên tên camelCase và độ chính xác BigDecimal — bean chung đặt snake_case cho API, đổi tên field
 * thì bản chụp cũ sẽ không đọc lại được.
 */
public final class RevenueSnapshotCodec {

  private static final ObjectMapper MAPPER =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .visibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.NONE)
          .visibility(PropertyAccessor.FIELD, JsonAutoDetect.Visibility.ANY)
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
          .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
          .nodeFactory(JsonNodeFactory.withExactBigDecimals(true))
          .build();

  private RevenueSnapshotCodec() {}

  /**
   * Dữ liệu để thu hồi 1 đợt.
   *
   * @param before trạng thái TRƯỚC đợt của các đơn thay đổi ({@link OrderState#absent} = đơn do đợt tạo
   *     ra → thu hồi là xoá)
   * @param addedRemakeIds id dòng remade_packages do đợt thêm (thu hồi là xoá)
   * @param afterHashes mã băm SAU đợt của từng đơn — đơn đã bị sửa tiếp thì không cho thu hồi
   */
  public record Snapshot(
      List<OrderState> before, List<Long> addedRemakeIds, Map<String, String> afterHashes) {}

  public static ObjectNode toNode(Object entity) {
    return MAPPER.valueToTree(entity);
  }

  public static <T> T fromNode(ObjectNode node, Class<T> type) {
    try {
      return MAPPER.treeToValue(node, type);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Bản chụp lịch sử không đọc được thành " + type.getSimpleName(), e);
    }
  }

  public static byte[] encodeSnapshot(Snapshot snapshot) {
    return gzip(snapshot);
  }

  public static Snapshot decodeSnapshot(byte[] data) {
    return gunzip(data, new TypeReference<>() {});
  }

  public static byte[] encodeChanges(List<HistoryChange> changes) {
    return gzip(changes);
  }

  public static List<HistoryChange> decodeChanges(byte[] data) {
    return gunzip(data, new TypeReference<>() {});
  }

  private static byte[] gzip(Object value) {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (GZIPOutputStream out = new GZIPOutputStream(bytes)) {
      MAPPER.writeValue(out, value);
    } catch (IOException e) {
      throw new UncheckedIOException("Không nén được dữ liệu lịch sử", e);
    }
    return bytes.toByteArray();
  }

  private static <T> T gunzip(byte[] data, TypeReference<T> type) {
    try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(data))) {
      return MAPPER.readValue(in, type);
    } catch (IOException e) {
      throw new UncheckedIOException("Không giải nén được dữ liệu lịch sử", e);
    }
  }
}
