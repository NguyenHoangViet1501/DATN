package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.CostRecordRepository.RefundFlagProjection;
import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CostRecordServiceImplTest {

  @Mock private CostRecordRepository recordRepository;
  @Mock private CostRecordNoteRepository noteRepository;

  @InjectMocks private CostRecordServiceImpl service;

  private final UUID jobId = UUID.randomUUID();

  /** Dấu hiệu tiền hoàn của package đang lưu ghi chú; {@code refundTotal} null = đơn phải trả. */
  private void givenRefundFlags(String refundTotal, int paidAndRefunded) {
    RefundFlagProjection flags = mock(RefundFlagProjection.class);
    when(flags.getRefundTotalAmount())
        .thenReturn(refundTotal == null ? null : new BigDecimal(refundTotal));
    when(flags.getPaidAndRefunded()).thenReturn(paidAndRefunded);
    when(recordRepository.findRefundFlags(eq(jobId), any(), any())).thenReturn(flags);
  }

  private CostRecordNote givenExistingNote(String note) {
    CostRecordNote existing =
        CostRecordNote.builder().jobId(jobId).orderId("O1").packageId("PKG1").note(note).build();
    when(noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "O1", "PKG1"))
        .thenReturn(Optional.of(existing));
    return existing;
  }

  @Test
  void saveNote_allowsEmptyOrderIdForNoInfoRows() {
    givenRefundFlags(null, 0);
    when(noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "", "PKG_NO_INFO"))
        .thenReturn(Optional.empty());

    service.saveNote(jobId, "", "PKG_NO_INFO", "Ghi chú cho đơn chưa có TT");

    ArgumentCaptor<CostRecordNote> captor = ArgumentCaptor.forClass(CostRecordNote.class);
    verify(noteRepository).save(captor.capture());
    assertThat(captor.getValue().getOrderId()).isEmpty();
    assertThat(captor.getValue().getPackageId()).isEqualTo("PKG_NO_INFO");
    assertThat(captor.getValue().getNote()).isEqualTo("Ghi chú cho đơn chưa có TT");
  }

  /**
   * Đơn PHẢI TRẢ bình thường: ghi chú là chữ của kế toán, xoá được — kể cả khi họ từng gõ nhầm chữ
   * "refund" (trước đây gõ nhầm là dính vĩnh viễn vì nhãn suy từ chính chuỗi note).
   */
  @Test
  void saveNote_donPhaiTra_xoaDuocKeCaKhiGoNhamChuRefund() {
    givenRefundFlags(null, 0);
    CostRecordNote existing = givenExistingNote("refund");

    service.saveNote(jobId, "O1", "PKG1", "gởi   trễ    hàng   hỏng");
    assertThat(existing.getNote()).isEqualTo("gởi trễ hàng hỏng");

    service.saveNote(jobId, "O1", "PKG1", "   ");
    assertThat(existing.getNote()).isNull();
  }

  /**
   * Đơn file xưởng đã định nghĩa là REFUND: nhãn của xưởng luôn được giữ — kế toán viết thêm thì
   * ghép vào sau nhãn, xoá trắng thì quay lại đúng nhãn.
   */
  @Test
  void saveNote_donRefund_giuNhanCuaFileXuong() {
    givenRefundFlags("-18.24", 0);
    CostRecordNote existing = givenExistingNote("refund");

    service.saveNote(jobId, "O1", "PKG1", "hàng   lỗi");
    assertThat(existing.getNote()).isEqualTo("refund hàng lỗi");

    service.saveNote(jobId, "O1", "PKG1", "   ");
    assertThat(existing.getNote()).isEqualTo("refund");

    // Kế toán tự gõ lại nhãn thì không nhân đôi tiền tố.
    service.saveNote(jobId, "O1", "PKG1", "refund   hàng   lỗi");
    assertThat(existing.getNote()).isEqualTo("refund hàng lỗi");
  }

  /** Đơn "đã trả và refund" giữ ĐÚNG nhãn của nó, không bị hạ xuống thành "refund". */
  @Test
  void saveNote_donDaTraVaRefund_giuDungNhanCuaMinh() {
    givenRefundFlags("50.97", 1);
    CostRecordNote existing = givenExistingNote("đã trả và refund");

    service.saveNote(jobId, "O1", "PKG1", "kiểm tra lại");
    assertThat(existing.getNote()).isEqualTo("đã trả và refund kiểm tra lại");

    service.saveNote(jobId, "O1", "PKG1", "");
    assertThat(existing.getNote()).isEqualTo("đã trả và refund");
  }
}
