package com.leadsgen.accounting.reconciliation.history;

import com.leadsgen.accounting.reconciliation.dto.LineCorrectionSummary;
import com.leadsgen.accounting.reconciliation.dto.RepriceSummary;
import java.util.UUID;

/**
 * 4 thao tác làm thay đổi kết quả của 1 kỳ đối soát doanh thu đã xong — giống hệt
 * RevenueReconciliationService nhưng mỗi lần chạy đều ghi 1 đợt lịch sử (thu hồi được).
 */
public interface RevenueChangeService {

  int supplementPaymentHistory(UUID jobId, String fileName, byte[] content);

  LineCorrectionSummary importLineCorrections(UUID jobId, String fileName, byte[] content);

  int importRemakes(UUID jobId, String fileName, byte[] content);

  RepriceSummary repriceWithCurrentPrices(UUID jobId);
}
