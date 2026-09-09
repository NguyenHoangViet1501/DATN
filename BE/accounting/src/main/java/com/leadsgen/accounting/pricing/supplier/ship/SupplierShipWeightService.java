package com.leadsgen.accounting.pricing.supplier.ship;

import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipImportJobPageResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipImportJobResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightImportResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightTableResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightWorkshopResponse;
import java.time.LocalDate;
import java.util.List;

/** Lưu + xem giá ship trả sup theo BẬC CÂN. Chưa tham gia tính giá vốn. */
public interface SupplierShipWeightService {

  /**
   * Import 1 file (đồng bộ): mỗi lần import = 1 ĐỢT, re-import cùng đợt thì thay dữ liệu đợt đó.
   */
  ShipWeightImportResponse importSheet(
      byte[] content, String sourceFile, String workshopKey, ImportWindow window);

  /** Các xưởng đang có giá ship theo cân. */
  List<ShipWeightWorkshopResponse> listWorkshops();

  /**
   * Bảng giá của 1 xưởng ở ĐỢT hiệu lực vào {@code date} (null = hôm nay). Không có đợt nào phủ
   * ngày đó thì lấy đợt mới nhất để vẫn tra cứu được — giống bảng giá KM trên UI.
   */
  ShipWeightTableResponse getTable(String workshopKey, LocalDate date);

  /** Lịch sử import (mới nhất trước), lọc theo ngày tạo + tên file. */
  ShipImportJobPageResponse history(int page, int size, LocalDate from, LocalDate to, String q);

  /**
   * Thu hồi 1 lần import: tắt active mọi bậc giá của batch đó → bảng giá tự về đợt còn hiệu lực
   * trước đó. Idempotent: thu hồi lần hai không đổi gì.
   */
  ShipImportJobResponse revoke(java.util.UUID jobId);
}
