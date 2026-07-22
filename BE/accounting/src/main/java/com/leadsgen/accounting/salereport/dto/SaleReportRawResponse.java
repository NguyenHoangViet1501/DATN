package com.leadsgen.accounting.salereport.dto;

import com.leadsgen.accounting.salereport.SaleReportRawData;
import java.util.List;

/**
 * Sale report thô để hiển thị FE: {@code headers} = tên cột theo thứ tự, {@code rows} = từng dòng
 * (chuỗi đã format), {@code truncated} = true khi số dòng chạm ngưỡng hiển thị (cần thu hẹp ngày
 * hoặc xuất CSV để lấy đủ).
 */
public record SaleReportRawResponse(List<String> headers, List<String[]> rows, boolean truncated) {

  public static SaleReportRawResponse of(SaleReportRawData data, boolean truncated) {
    return new SaleReportRawResponse(data.headers(), data.rows(), truncated);
  }
}
