package com.leadsgen.accounting.costreport.suppliercost;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.suppliercost.SupplierCostPackageRecalculator.Summary;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostReconService.ImportResult;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * FE poll trạng thái job và DỪNG ngay khi thấy SUCCEEDED để hiện popup kết quả. Nên file xưởng nạp
 * kèm phải được áp XONG rồi mới báo SUCCEEDED — báo trước thì popup chộp đúng lúc chưa dòng nào có
 * số xưởng (0 package khớp / 0 lệch, nhãn "chưa nạp file xưởng"), phải F5 mới thấy số thật.
 */
@ExtendWith(MockitoExtension.class)
class SupplierCostReconWorkerTest {

  private static final UUID JOB = UUID.randomUUID();

  @Mock private SupplierCostReconService reconService;
  @Mock private SupplierCostJobService jobService;

  private SupplierCostReconWorker worker() {
    return new SupplierCostReconWorker(reconService, jobService);
  }

  @Test
  void ápFileXưởngXongMớiBáoSucceeded() {
    when(reconService.importSaleReport(any(), any(), eq(JOB)))
        .thenReturn(new ImportResult(new Summary(2, 0, 0, 0, 0), 5, 0));

    worker().onSubmitted(event(new byte[] {1, 2}));

    InOrder order = inOrder(jobService);
    order.verify(jobService).markRunning(JOB);
    order.verify(jobService).applyWorkshopFile(eq(JOB), any(), eq("ws.xlsx"), eq(false));
    order.verify(jobService).markSucceeded(eq(JOB), any(), anyInt(), anyInt());
  }

  @Test
  void khôngNạpFileXưởngKèm_vẫnBáoSucceededBìnhThường() {
    when(reconService.importSaleReport(any(), any(), eq(JOB)))
        .thenReturn(new ImportResult(new Summary(2, 0, 0, 0, 0), 5, 0));

    worker().onSubmitted(event(null));

    verify(jobService).markSucceeded(eq(JOB), any(), anyInt(), anyInt());
    verify(jobService, never()).applyWorkshopFile(any(), any(), any(), anyBoolean());
  }

  @Test
  void fileXưởngLỗi_jobBáoFailedChứKhôngKẹtỞSucceeded() {
    when(reconService.importSaleReport(any(), any(), eq(JOB)))
        .thenReturn(new ImportResult(new Summary(2, 0, 0, 0, 0), 5, 0));
    org.mockito.Mockito.doThrow(new CostReportImportException("File xưởng sai định dạng."))
        .when(jobService)
        .applyWorkshopFile(eq(JOB), any(), any(), anyBoolean());

    worker().onSubmitted(event(new byte[] {1, 2}));

    verify(jobService, never()).markSucceeded(any(), any(), anyInt(), anyInt());
    verify(jobService).markFailed(JOB, "File xưởng sai định dạng.");
  }

  private static SupplierCostReconSubmittedEvent event(byte[] workshopContent) {
    return new SupplierCostReconSubmittedEvent(
        JOB, new byte[] {9}, "report.csv", workshopContent, "ws.xlsx");
  }
}
