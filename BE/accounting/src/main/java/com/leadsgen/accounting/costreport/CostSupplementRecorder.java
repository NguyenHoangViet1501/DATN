package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostSupplementBatch;
import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementDetail;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * GHI lịch sử 1 lần import bổ sung (batch + các dòng đổi giá). Tách riêng khỏi {@link
 * CostSupplementHistoryService} (đọc + thu hồi) để không tạo vòng phụ thuộc: importer → recorder,
 * còn history service → importer (cần tính lại đối soát sau khi thu hồi).
 */
@Component
@RequiredArgsConstructor
public class CostSupplementRecorder {

  private static final Logger log = LoggerFactory.getLogger(CostSupplementRecorder.class);

  /** Số chữ số thập phân các cột tiền của cost_records lưu được ({@code DECIMAL(18,4)}). */
  private static final int MONEY_SCALE = 4;

  private final CostSupplementBatchRepository batchRepository;
  private final CostSupplementDetailRepository detailRepository;

  /**
   * Lưu 1 lần bổ sung. KHÔNG có dòng nào đổi giá → không ghi gì (file trùng y hệt lần trước thì
   * lịch sử không nên phình thêm bản ghi rỗng).
   *
   * @param details chỉ gồm dòng ĐỔI GIÁ hoặc dòng mới; đã điền sẵn trạng thái sau update
   */
  public void record(
      UUID jobId, CostSupplementKind kind, String sourceFile, List<CostSupplementDetail> details) {
    if (details.isEmpty()) {
      log.info("Bổ sung {} cho job {} không đổi giá dòng nào — không ghi lịch sử.", kind, jobId);
      return;
    }
    long added =
        details.stream().filter(d -> d.getChangeType() == CostSupplementChangeType.ADDED).count();
    CostSupplementBatch batch =
        CostSupplementBatch.builder()
            .importJobId(jobId)
            .kind(kind)
            .sourceFile(sourceFile)
            .rowsAdded((int) added)
            .rowsUpdated(details.size() - (int) added)
            .build();
    batchRepository.save(batch);
    details.forEach(d -> d.setBatchId(batch.getId()));
    detailRepository.saveAll(details);
    log.info(
        "Ghi lịch sử bổ sung {} cho job {} (file {}): {} dòng mới, {} dòng đổi giá.",
        kind,
        jobId,
        sourceFile,
        added,
        details.size() - added);
  }

  /**
   * Hai số tiền có KHÁC nhau không — null-safe, so theo GIÁ TRỊ nên 1.50 == 1.5.
   *
   * <p>So ở ĐÚNG độ chính xác mà DB lưu được ({@code DECIMAL(18,4)}). File report xuất ra có thể có
   * số lẻ quá 4 chữ số (vd {@code 5.98795}); DB làm tròn thành {@code 5.9880} khi ghi. Nếu so ở độ
   * chính xác nguyên bản thì import LẠI ĐÚNG FILE CŨ vẫn ra "đổi giá" (DB 5.9880 vs file 5.98795),
   * mà lịch sử lại hiện giá cũ = giá mới vì cả hai cùng bị làm tròn lúc lưu — người xem không hiểu
   * gì. Làm tròn trước khi so thì chỉ báo đổi khi số THỰC SỰ lưu vào DB có khác.
   */
  public static boolean changed(BigDecimal a, BigDecimal b) {
    if (a == null || b == null) {
      return a != b;
    }
    return a.setScale(MONEY_SCALE, RoundingMode.HALF_UP)
            .compareTo(b.setScale(MONEY_SCALE, RoundingMode.HALF_UP))
        != 0;
  }

  /** Hai chuỗi có khác nhau không; null và rỗng coi như một (report để trống ↔ không có cột). */
  public static boolean changed(String a, String b) {
    return !nz(a).equals(nz(b));
  }

  private static String nz(String s) {
    return s == null ? "" : s;
  }
}
