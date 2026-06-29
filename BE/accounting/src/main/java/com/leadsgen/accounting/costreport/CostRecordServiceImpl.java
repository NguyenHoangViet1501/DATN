package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import com.leadsgen.accounting.costreport.dto.CostRecordResponse;
import java.util.List;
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
  public CostRecordPageResponse recordsForJob(UUID jobId, int page, int size, String orderId) {
    Pageable pageable = PageRequest.of(page, size);
    Page<CostRecord> result =
        recordRepository.findByImportJobId(jobId, blankToNull(orderId), pageable);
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
}
