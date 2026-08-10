package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostInvoiceFillResult;
import java.util.UUID;

/** Điền hoá đơn + số xưởng vào kỳ invoice theo tháng (nút "Fill hoá đơn"). */
public interface CostInvoiceFillService {

  /**
   * Lấy hoá đơn + số xưởng từ các lần ĐỐI SOÁT GIÁ VỐN đã hoàn thành có {@code payment_date} trong
   * tháng của kỳ, khớp theo cặp ({@code order_id}, {@code package_id}); chỉ xét các đơn ĐÃ import
   * vào kỳ này. Sau khi điền thì đối soát lại để ra chênh lệch + trạng thái khớp/lệch.
   *
   * <p>Chạy lại được nhiều lần (idempotent): mỗi lần là một ẢNH CHỤP hiện trạng — ghi đè theo dữ
   * liệu đối soát giá vốn mới nhất, và GỠ TRẮNG số của lần fill trước ở những package không còn
   * nguồn hợp lệ (kỳ giá vốn bị đưa về chưa hoàn thành / xoá / payment date ra ngoài tháng).
   *
   * @throws com.leadsgen.accounting.shared.exception.BusinessException nếu job không phải kỳ
   *     invoice theo tháng
   */
  CostInvoiceFillResult fillInvoices(UUID jobId);
}
