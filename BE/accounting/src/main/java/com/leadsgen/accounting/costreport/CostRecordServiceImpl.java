package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import com.leadsgen.accounting.costreport.dto.CostRecordResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đọc dữ liệu giá vốn đã lưu (phân trang phẳng theo line-item). */
@Service
@RequiredArgsConstructor
public class CostRecordServiceImpl implements CostRecordService {

  private final CostRecordRepository recordRepository;

  @Override
  @Transactional(readOnly = true)
  public CostRecordPageResponse recordsForJob(
      UUID jobId, int page, int size, String orderId, String status, LocalDate from, LocalDate to) {
    Pageable pageable = PageRequest.of(page, size);
    // payment_date là LocalDateTime → from = đầu ngày, to = đầu ngày kế tiếp (mốc loại trừ, bao trọn
    // ngày to).
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    Page<CostRecord> result =
        recordRepository.findByImportJobId(
            jobId, blankToNull(orderId), parseStatus(status), fromDt, toDt, pageable);
    List<CostRecordResponse> items =
        result.getContent().stream().map(CostRecordResponse::from).toList();
    return new CostRecordPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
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
