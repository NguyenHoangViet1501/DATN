package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.CostRecordRepository.PackageTotalProjection;
import com.leadsgen.accounting.costreport.CostRecordRepository.RefundFlagProjection;
import com.leadsgen.accounting.costreport.domain.CostAutoNote;
import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import com.leadsgen.accounting.costreport.dto.CostRecordResponse;
import com.leadsgen.accounting.costreport.dto.CostRecordTotals;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đọc dữ liệu giá vốn đã lưu (phân trang phẳng theo line-item). */
@Service
@RequiredArgsConstructor
public class CostRecordServiceImpl implements CostRecordService {

  /** Ngày trong file xuất — cùng định dạng FE hiển thị. */
  private static final DateTimeFormatter CSV_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private final CostRecordRepository recordRepository;
  private final CostRecordNoteRepository noteRepository;

  /** Khoá map note theo package: order_id + "|" + package_id. */
  private static String noteKey(String orderId, String packageId) {
    return orderId + "|" + (packageId == null ? "" : packageId);
  }

  @Override
  @Transactional(readOnly = true)
  public CostRecordPageResponse recordsForJob(
      UUID jobId,
      int page,
      int size,
      String orderId,
      String packageId,
      String status,
      String invoiceNo,
      LocalDate from,
      LocalDate to,
      List<String> noteFilters) {
    Pageable pageable = PageRequest.of(page, size);
    // payment_date là LocalDateTime → from = đầu ngày, to = đầu ngày kế tiếp (mốc loại trừ, bao
    // trọn
    // ngày to).
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    List<String> noteFilter = noteFilter(noteFilters);
    Page<CostRecord> result =
        recordRepository.findByImportJobId(
            jobId,
            blankToNull(orderId),
            blankToNull(packageId),
            parseStatus(status),
            blankToNull(invoiceNo),
            fromDt,
            toDt,
            noteFilter,
            noteFilterSize(noteFilters),
            pageable);
    Map<String, String> notes = notesByPackage(jobId);
    List<CostRecordResponse> items =
        result.getContent().stream()
            .map(
                r ->
                    CostRecordResponse.from(
                        r, notes.get(noteKey(r.getOrderId(), r.getPackageId()))))
            .toList();
    // Hàng TỔNG tính trên TOÀN BỘ dòng khớp bộ lọc (query riêng, cùng bộ lọc) — không suy từ items
    // vì
    // items chỉ là 1 trang.
    CostRecordTotals totals =
        sumTotals(
            recordRepository.findPackageTotals(
                jobId,
                blankToNull(orderId),
                blankToNull(packageId),
                parseStatus(status),
                blankToNull(invoiceNo),
                fromDt,
                toDt,
                noteFilter,
                noteFilterSize(noteFilters)));
    return new CostRecordPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages(),
        totals,
        recordRepository.findDistinctNotes(jobId));
  }

  /**
   * Cộng dồn số liệu đã gom theo package thành hàng TỔNG. Mỗi phần tử đầu vào = 1 package nên cộng
   * thẳng, không lo nhân trùng theo số dòng.
   */
  private static CostRecordTotals sumTotals(List<PackageTotalProjection> packages) {
    return new CostRecordTotals(
        sum(packages, PackageTotalProjection::getSupCost),
        sum(packages, PackageTotalProjection::getPkgBaseCms),
        sum(packages, PackageTotalProjection::getBaseCost),
        sum(packages, PackageTotalProjection::getBaseDiff),
        sum(packages, PackageTotalProjection::getSupShippingFee),
        sum(packages, PackageTotalProjection::getPkgShipCms),
        sum(packages, PackageTotalProjection::getShippingFee),
        sum(packages, PackageTotalProjection::getShipDiff),
        sum(packages, PackageTotalProjection::getSupLabelCost),
        sum(packages, PackageTotalProjection::getPkgLabelCms),
        sum(packages, PackageTotalProjection::getLabelFee),
        sum(packages, PackageTotalProjection::getLabelDiff),
        sum(packages, PackageTotalProjection::getSupTaxCost),
        sum(packages, PackageTotalProjection::getPkgTaxCms),
        sum(packages, PackageTotalProjection::getTaxCost),
        sum(packages, PackageTotalProjection::getTaxDiff),
        sum(packages, PackageTotalProjection::getTotalCms),
        sum(packages, PackageTotalProjection::getTotalAmount),
        sum(packages, PackageTotalProjection::getTotalDiff));
  }

  /** Σ 1 cột của các package (bỏ null); rỗng → 0 để FE luôn có số hiển thị ở hàng tổng. */
  private static BigDecimal sum(
      List<PackageTotalProjection> packages, Function<PackageTotalProjection, BigDecimal> field) {
    return packages.stream()
        .map(field)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  @Override
  @Transactional(readOnly = true)
  public byte[] exportCsv(
      UUID jobId,
      String orderId,
      String packageId,
      String status,
      String invoiceNo,
      LocalDate from,
      LocalDate to,
      List<String> noteFilters) {
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    List<CostRecord> records =
        recordRepository
            .findByImportJobId(
                jobId,
                blankToNull(orderId),
                blankToNull(packageId),
                parseStatus(status),
                blankToNull(invoiceNo),
                fromDt,
                toDt,
                noteFilter(noteFilters),
                noteFilterSize(noteFilters),
                Pageable.unpaged())
            .getContent();
    return writeCsv(records, notesByPackage(jobId));
  }

  @Override
  @Transactional(readOnly = true)
  public List<String> invoiceNos(UUID jobId) {
    return recordRepository.findDistinctInvoiceNos(jobId);
  }

  @Override
  @Transactional
  public void saveNote(UUID jobId, String orderId, String packageId, String note) {
    String ord = orderId == null ? "" : orderId.trim();
    String pkg = packageId == null ? "" : packageId.trim();
    String raw = note == null ? "" : note.replaceAll("\\s+", " ").trim();

    CostRecordNote entity =
        noteRepository
            .findByJobIdAndOrderIdAndPackageId(jobId, ord, pkg)
            .orElseGet(
                () -> CostRecordNote.builder().jobId(jobId).orderId(ord).packageId(pkg).build());

    entity.setNote(withAutoLabel(jobId, ord, pkg, raw));
    noteRepository.save(entity);
  }

  /**
   * Ghép nhãn hệ thống ("refund" / "đã trả và refund") vào trước ghi chú kế toán vừa nhập, nếu file
   * xưởng đã định nghĩa package đó là đơn có tiền hoàn.
   *
   * <p>Nhãn suy từ DỮ LIỆU ({@code refund_total_amount} + {@code paid_and_refunded}) chứ không từ
   * chữ trong ghi chú cũ. Nhờ vậy đơn file xưởng đã định nghĩa thì xoá trắng ghi chú vẫn quay lại
   * đúng nhãn (kế toán không gỡ được nhãn của xưởng), còn đơn phải trả bình thường bị gõ nhầm
   * "refund" thì xoá là sạch — trước đây dính vĩnh viễn vì nhãn suy từ chính chuỗi note.
   *
   * <p>Tiền của tab "Tổng hợp invoice" KHÔNG đọc chuỗi này (nó đọc thẳng 2 cột, xem {@link
   * CostInvoiceSummaryServiceImpl}), nên ghi chú chỉ còn là nhãn để đọc và lọc.
   */
  private String withAutoLabel(UUID jobId, String orderId, String packageId, String note) {
    RefundFlagProjection flags = recordRepository.findRefundFlags(jobId, orderId, packageId);
    boolean paidAndRefunded =
        flags != null && flags.getPaidAndRefunded() != null && flags.getPaidAndRefunded() != 0;
    boolean hasRefundAmount = flags != null && flags.getRefundTotalAmount() != null;
    String label = CostAutoNote.labelFor(paidAndRefunded, hasRefundAmount);
    if (label == null) {
      return note.isEmpty() ? null : note;
    }
    if (note.isEmpty()) {
      return label;
    }
    // Kế toán tự gõ lại nhãn thì không nhân đôi.
    return note.toLowerCase(Locale.ROOT).contains(label.toLowerCase(Locale.ROOT))
        ? note
        : label + " " + note;
  }

  /** Map (order|package) → note của cả job (1 query) để ghép vào response/CSV, tránh N+1. */
  private Map<String, String> notesByPackage(UUID jobId) {
    return noteRepository.findByJobId(jobId).stream()
        .filter(n -> n.getNote() != null && !n.getNote().isBlank())
        .collect(
            Collectors.toMap(
                n -> noteKey(n.getOrderId(), n.getPackageId()),
                CostRecordNote::getNote,
                (a, b) -> a));
  }

  /**
   * CSV khớp ĐÚNG bảng trên FE: 1 dòng / LINE-ITEM, cùng thứ tự cột, và các cột theo PACKAGE chỉ
   * ghi ở DÒNG ĐẦU của package (dòng sau để trống — nhìn như gộp ô, giống giao diện). Item cùng
   * package nằm liền nhau vì repository sort theo order/package. UTF-8 + BOM cho Excel tiếng Việt.
   *
   * <p>Ô trống xuất ra RỖNG (không phải "—" như FE) để Excel còn nhận ra cột số.
   */
  private static byte[] writeCsv(List<CostRecord> records, Map<String, String> notes) {
    StringWriter sw = new StringWriter();
    sw.write('﻿'); // BOM UTF-8
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setRecordSeparator("\r\n").build();
    try (CSVPrinter csv = new CSVPrinter(sw, fmt)) {
      csv.printRecord(
          "Payment date",
          // Ngày duyệt đơn (D_ACCEPTED) — kỳ invoice theo tháng lọc theo cột này.
          "Accepted date",
          "S_ORDER_ID",
          "PACKAGE_ID",
          "BURGER_SKU",
          "SUP_SKU",
          // Trạng thái đơn của report (cột STATE) — khác cột "Trạng thái" ở cuối là trạng thái ĐỐI
          // SOÁT.
          "Status",
          "Quantity",
          "Side",
          "Front",
          "Back",
          "Other sides",
          "Country",
          "Shipping method",
          // Bên trả phí ship — giải thích vì sao package có/không lấy phí ship bên CMS.
          "Ship trả bởi",
          "Partner",
          "SUP_COST (CMS)",
          "Tổng base/pkg (CMS)",
          "Base xưởng",
          "Chênh lệch base",
          "SUP_SHIPPING_FEE (CMS)",
          "Tổng ship/pkg (CMS)",
          "Shipping fee xưởng",
          "Chênh lệch ship",
          "SUP_LABEL_COST (CMS)",
          "Tổng label/pkg (CMS)",
          "Label xưởng",
          "Chênh lệch label",
          "SUP_TAX_COST (CMS)",
          "Tổng tax/pkg (CMS)",
          "Tax xưởng",
          "Chênh lệch tax",
          "Tổng package (CMS)",
          "Tổng theo xưởng",
          "Chênh lệch tổng",
          "Invoice no.",
          "Trạng thái",
          "Ghi chú");
      String prevKey = null;
      for (CostRecord r : records) {
        String key = noteKey(r.getOrderId(), r.getPackageId());
        boolean first = !key.equals(prevKey);
        prevKey = key;
        csv.printRecord(
            date(r.getPaymentDate()),
            date(r.getAcceptedDate()),
            r.getOrderId(),
            r.getPackageId(),
            r.getBurgerSku(),
            r.getSupSku(),
            // Trạng thái của TỪNG LINE-ITEM (như trên FE) → ghi ở mọi dòng, không chỉ dòng đầu.
            r.getState() == null ? "" : r.getState(),
            count(r.getQuantity()),
            count(r.getSide()),
            count(r.getFront()),
            count(r.getBack()),
            count(r.getOtherSides()),
            firstOnly(first, r.getCountry()),
            firstOnly(first, r.getShippingMethod()),
            r.getShippingPaidBy(),
            firstOnly(first, r.getPartner()),
            money(r.getSupCost()),
            firstOnly(first, money(r.getPkgBaseCms())),
            firstOnly(first, money(r.getBaseCost())),
            firstOnly(first, money(r.getBaseDiff())),
            money(r.getSupShippingFee()),
            firstOnly(first, money(r.getPkgShipCms())),
            firstOnly(first, money(r.getShippingFee())),
            firstOnly(first, money(r.getShipDiff())),
            money(r.getSupLabelCost()),
            firstOnly(first, money(r.getPkgLabelCms())),
            firstOnly(first, money(r.getLabelFee())),
            firstOnly(first, money(r.getLabelDiff())),
            money(r.getSupTaxCost()),
            firstOnly(first, money(r.getPkgTaxCms())),
            firstOnly(first, money(r.getTaxCost())),
            firstOnly(first, money(r.getTaxDiff())),
            firstOnly(first, money(r.getTotalCms())),
            firstOnly(first, money(r.getTotalAmount())),
            firstOnly(first, money(r.getTotalDiff())),
            firstOnly(first, r.getInvoiceNo()),
            firstOnly(first, statusLabel(r.getReconStatus())),
            firstOnly(first, notes.getOrDefault(key, "")));
      }
    } catch (IOException e) {
      throw new CostReportImportException("Không tạo được file CSV đối soát giá vốn.", e);
    }
    return sw.toString().getBytes(StandardCharsets.UTF_8);
  }

  /** Ô của cột theo PACKAGE: chỉ ghi ở dòng đầu package, dòng sau để trống — khớp cách FE gộp ô. */
  private static String firstOnly(boolean first, String value) {
    return first && value != null ? value : "";
  }

  /** Số đếm (quantity/side/…) → chuỗi; null → rỗng (phân biệt với số 0 thật). */
  private static String count(Integer v) {
    return v == null ? "" : v.toString();
  }

  /** LocalDateTime → "dd/MM/yyyy" như FE; null → rỗng. */
  private static String date(LocalDateTime v) {
    return v == null ? "" : v.format(CSV_DATE);
  }

  /** BigDecimal → chuỗi 2 số thập phân; null → rỗng (Excel hiện ô trống). */
  private static String money(BigDecimal v) {
    return v == null ? "" : v.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  /** Nhãn tiếng Việt cho trạng thái (khớp FE). */
  private static String statusLabel(ReconStatus status) {
    if (status == null) {
      return "";
    }
    return switch (status) {
      case MATCHED -> "Khớp";
      case MISMATCH -> "Lệch";
      case NO_INFO -> "Không có thông tin";
    };
  }

  /**
   * Danh sách ghi chú đưa vào {@code in (...)} của query. JPQL không nhận danh sách rỗng nên khi
   * KHÔNG lọc vẫn phải truyền 1 phần tử giả — điều kiện đã bị {@code noteFilterSize = 0} vô hiệu.
   */
  private static List<String> noteFilter(List<String> noteFilters) {
    return noteFilters == null || noteFilters.isEmpty() ? List.of("") : noteFilters;
  }

  /** 0 = không lọc theo ghi chú. */
  private static int noteFilterSize(List<String> noteFilters) {
    return noteFilters == null ? 0 : noteFilters.size();
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  /** Chuỗi trạng thái (MATCHED/MISMATCH/NO_INFO) → enum; rỗng/không hợp lệ → null (bỏ lọc). */
  private static ReconStatus parseStatus(String status) {
    if (status == null || status.isBlank()) {
      return null;
    }
    try {
      return ReconStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
