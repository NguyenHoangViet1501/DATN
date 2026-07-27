package com.leadsgen.accounting.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 1 điểm trên biểu đồ xu hướng. Độ mịn theo {@code period}: tuần = 7 điểm/ngày (T2…CN), tháng = 4
 * điểm/tuần (Tuần 1…Tuần 4), năm = 12 điểm/tháng (T1…T12). Điểm không có dữ liệu vẫn trả về với giá
 * trị 0 để đường biểu đồ liền mạch.
 *
 * @param label nhãn hiển thị trên trục X
 * @param fullDate ngày ĐẦU của mốc (ISO yyyy-MM-dd) — dùng cho tooltip/sắp xếp
 * @param factoryCostNet doanh thu xưởng sau refund trong mốc = Σ buyer_paid_self − Σ amount_refund
 */
public record DashboardTimePointResponse(
    String label,
    LocalDate fullDate,
    BigDecimal buyerPaidActual,
    BigDecimal buyerPaidSelf,
    BigDecimal buyerPaidCms,
    BigDecimal factoryCostNet,
    BigDecimal tierDiffT6T0,
    long orderCount) {}
