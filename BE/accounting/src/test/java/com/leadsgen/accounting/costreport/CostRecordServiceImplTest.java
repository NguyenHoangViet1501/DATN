package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CostRecordServiceImplTest {

  @Mock private CostRecordRepository recordRepository;
  @Mock private CostRecordNoteRepository noteRepository;

  @InjectMocks private CostRecordServiceImpl service;

  private final UUID jobId = UUID.randomUUID();

  @Test
  void saveNote_allowsEmptyOrderIdForNoInfoRows() {
    when(noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "", "PKG_NO_INFO"))
        .thenReturn(Optional.empty());

    service.saveNote(jobId, "", "PKG_NO_INFO", "Ghi chú cho đơn chưa có TT");

    ArgumentCaptor<CostRecordNote> captor = ArgumentCaptor.forClass(CostRecordNote.class);
    verify(noteRepository).save(captor.capture());
    assertThat(captor.getValue().getOrderId()).isEmpty();
    assertThat(captor.getValue().getPackageId()).isEqualTo("PKG_NO_INFO");
    assertThat(captor.getValue().getNote()).isEqualTo("Ghi chú cho đơn chưa có TT");
  }

  @Test
  void saveNote_refundNoteAlwaysPreservesRefundPrefixAndCollapsesSpaces() {
    CostRecordNote existing =
        CostRecordNote.builder().jobId(jobId).orderId("O1").packageId("PKG1").note("refund").build();
    when(noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "O1", "PKG1"))
        .thenReturn(Optional.of(existing));

    // User clears note text completely -> must remain "refund"
    service.saveNote(jobId, "O1", "PKG1", "   ");
    assertThat(existing.getNote()).isEqualTo("refund");

    // User types additional note with multiple spaces
    service.saveNote(jobId, "O1", "PKG1", "gởi   trễ    hàng   hỏng");
    assertThat(existing.getNote()).isEqualTo("refund gởi trễ hàng hỏng");

    // User types "refund extra note" with extra spaces
    service.saveNote(jobId, "O1", "PKG1", "refund   hàng   lỗi");
    assertThat(existing.getNote()).isEqualTo("refund hàng lỗi");
  }
}
