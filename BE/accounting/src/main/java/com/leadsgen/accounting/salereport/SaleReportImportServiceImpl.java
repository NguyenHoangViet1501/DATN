package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import com.leadsgen.accounting.salereport.dto.SaleReportImportSummary;
import com.leadsgen.accounting.salereport.parse.ParsedSaleRow;
import com.leadsgen.accounting.salereport.parse.ParsedSaleSheet;
import com.leadsgen.accounting.salereport.parse.SaleReportParser;
import jakarta.persistence.EntityManager;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Parse file Sale report ngoài transaction, rồi upsert theo LÔ ({@link #CHUNK_SIZE} dòng = 1
 * transaction, §1.11/§1.21) để không giữ connection lâu. Upsert theo khóa (order_id, package_id,
 * shipping_seq, sku) → re-import idempotent. {@code location_id} resolve loose từ {@code
 * partner_name} (map name/tag nạp 1 lần); không khớp → null.
 */
@Service
@RequiredArgsConstructor
public class SaleReportImportServiceImpl implements SaleReportImportService {

  private static final Logger log = LoggerFactory.getLogger(SaleReportImportServiceImpl.class);
  private static final int CHUNK_SIZE = 200;
  private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]");

  private final SaleReportParser parser;
  private final SaleReportRecordRepository recordRepository;
  private final LocationRepository locationRepository;
  private final EntityManager entityManager;
  private final PlatformTransactionManager transactionManager;

  @Override
  public SaleReportImportSummary importSaleReport(byte[] content, String sourceFile, UUID jobId) {
    ParsedSaleSheet sheet = parser.parse(content);
    List<ParsedSaleRow> rows = sheet.rows();
    Map<String, String> locationIndex = buildLocationIndex();
    Map<String, String> partnerNameIndex = buildPartnerNameIndex();
    log.info(
        "Bắt đầu import {} dòng Sale report (file {}, job {})", rows.size(), sourceFile, jobId);

    int[] imported = {0};
    long startedAt = System.currentTimeMillis();
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<ParsedSaleRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      tx.executeWithoutResult(
          status ->
              imported[0] +=
                  processChunk(chunk, locationIndex, partnerNameIndex, sourceFile, jobId));
    }
    log.info(
        "Hoàn tất import Sale report: {} dòng upsert, {} dòng bỏ qua ({} ms)",
        imported[0],
        sheet.skipped(),
        System.currentTimeMillis() - startedAt);
    return new SaleReportImportSummary(
        sourceFile,
        rows.size() + sheet.skipped(),
        imported[0],
        sheet.skipped(),
        sheet.skipReasons());
  }

  /** flush+clear mỗi dòng để giữ persistence context nhỏ (O(n)). */
  private int processChunk(
      List<ParsedSaleRow> chunk,
      Map<String, String> locationIndex,
      Map<String, String> partnerNameIndex,
      String sourceFile,
      UUID jobId) {
    int count = 0;
    for (ParsedSaleRow row : chunk) {
      upsert(row, locationIndex, partnerNameIndex, sourceFile, jobId);
      entityManager.flush();
      entityManager.clear();
      count++;
    }
    return count;
  }

  private void upsert(
      ParsedSaleRow row,
      Map<String, String> locationIndex,
      Map<String, String> partnerNameIndex,
      String sourceFile,
      UUID jobId) {
    SaleReportRecord record =
        recordRepository
            .findByImportJobIdAndOrderIdAndPackageIdAndShippingSeqAndSku(
                jobId, row.orderId(), row.packageId(), row.shippingSeq(), row.sku())
            .orElseGet(SaleReportRecord::new);
    record.setOrderId(row.orderId());
    record.setPackageId(row.packageId());
    record.setShippingSeq(row.shippingSeq());
    record.setSku(row.sku());
    record.setFfSku(row.ffSku());
    record.setProductName(row.productName());
    record.setOrderRef(row.orderRef());
    record.setOrderType(row.orderType());
    record.setStatus(row.status());
    record.setSellerId(row.sellerId());
    record.setSellerEmail(row.sellerEmail());
    // Partner KHÔNG lấy từ cột PARTNER_NAME nữa — suy từ ĐUÔI shipping_group
    // (BGP-SG-<số>-<partner>),
    // normalize rồi khớp tên Location (viết liền). Khớp → tên location; không khớp → đuôi thô;
    // không
    // có đuôi BGP-SG → null.
    String partnerName = partnerFromShippingGroup(row.shippingGroup(), partnerNameIndex);
    record.setPartnerName(partnerName);
    record.setLocationId(resolveLocation(row.partnerName(), partnerName, locationIndex));
    record.setShippingMethod(row.shippingMethod());
    record.setShippingGroup(row.shippingGroup());
    record.setCountry(row.country());
    record.setAddState(row.addState());
    record.setZipCode(row.zipCode());
    record.setQty(row.qty());
    record.setPlfVersion(row.plfVersion());
    record.setSide(row.side());
    record.setAddons(row.addons());
    record.setProductionMethod(row.productionMethod());
    record.setSellerPaid(row.sellerPaid());
    record.setSystemBaseCost(row.systemBaseCost());
    record.setSystemShippingFee(row.systemShippingFee());
    record.setSystemTax(row.systemTax());
    record.setBuyerPaid(row.buyerPaid());
    record.setDiscount(row.discount());
    record.setPaymentDate(row.paymentDate());
    record.setOrderDate(row.orderDate());
    record.setAcceptedDate(row.acceptedDate());
    record.setShippedDate(row.shippedDate());
    record.setRefundAmount(row.refundAmount());
    record.setRefundDate(row.refundDate());
    record.setPaymentMethod(row.paymentMethod());
    record.setTransactionId(row.transactionId());
    record.setTrackingCode(row.trackingCode());
    record.setIoss(row.ioss());
    record.setImportJobId(jobId);
    record.setSourceFile(sourceFile);
    recordRepository.save(record);
  }

  /**
   * Resolve loose: chuẩn hoá partner → khớp name rồi tag của locations. Ưu tiên cột PARTNER_NAME
   * gốc của file; file KHÔNG điền cột đó (hoặc điền tên lạ) thì dùng partner SUY TỪ shipping_group.
   *
   * <p>Trước đây chỉ tra theo cột gốc: đơn thiếu cột đó → location_id null → lúc đối soát phải đoán
   * variant theo SKU trần, SKU nào tồn tại ở nhiều xưởng là bốc nhầm variant và MẤT GIÁ SHIP.
   */
  static String resolveLocation(
      String rawPartnerName, String partnerFromGroup, Map<String, String> index) {
    String id = lookupLocation(rawPartnerName, index);
    return id != null ? id : lookupLocation(partnerFromGroup, index);
  }

  private static String lookupLocation(String partnerName, Map<String, String> index) {
    String key = normalize(partnerName);
    return key.isEmpty() ? null : index.get(key);
  }

  /**
   * Nạp 1 lần: map normalize(name)→id và normalize(tag)→id (master data nhỏ). Name ưu tiên hơn tag.
   */
  private Map<String, String> buildLocationIndex() {
    Map<String, String> index = new HashMap<>();
    for (Location loc : locationRepository.findAll()) {
      putIfKey(index, loc.getTag(), loc.getId()); // tag trước
      putIfKey(index, loc.getName(), loc.getId()); // name đè (ưu tiên)
    }
    return index;
  }

  private static void putIfKey(Map<String, String> index, String raw, String id) {
    String key = normalize(raw);
    if (!key.isEmpty()) {
      index.put(key, id);
    }
  }

  /**
   * Map normalize(location.name) → name (tên gốc trong DB) — để suy partner từ đuôi shipping_group.
   */
  private Map<String, String> buildPartnerNameIndex() {
    Map<String, String> index = new HashMap<>();
    for (Location loc : locationRepository.findAll()) {
      String key = normalize(loc.getName());
      if (!key.isEmpty()) {
        index.put(key, loc.getName());
      }
    }
    return index;
  }

  /**
   * Suy partner từ shipping_group "BGP-SG-&lt;số&gt;-&lt;partner&gt;": lấy phần sau dấu GẠCH NGANG
   * CUỐI, normalize (viết liền) rồi khớp tên Location → trả tên location (gốc); không khớp → trả
   * đuôi thô; không có gạch ngang → null. VD "BGP-SG-77-TSCTTS" + có location "TSC TTS" → "TSC
   * TTS".
   */
  static String partnerFromShippingGroup(
      String shippingGroup, Map<String, String> partnerNameIndex) {
    String s = shippingGroup == null ? "" : shippingGroup.trim();
    int idx = s.lastIndexOf('-');
    if (idx < 0 || idx == s.length() - 1) {
      return null; // không có gạch ngang / không có phần sau → không suy được partner
    }
    String suffix = s.substring(idx + 1).trim();
    if (suffix.isEmpty()) {
      return null;
    }
    String matched = partnerNameIndex.get(normalize(suffix));
    return matched != null ? matched : suffix;
  }

  private static String normalize(String s) {
    return s == null ? "" : NON_ALNUM.matcher(s.toLowerCase(Locale.ROOT)).replaceAll("");
  }
}
