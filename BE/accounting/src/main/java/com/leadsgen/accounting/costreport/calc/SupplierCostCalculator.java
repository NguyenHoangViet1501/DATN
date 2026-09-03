package com.leadsgen.accounting.costreport.calc;

import java.util.List;

/**
 * Công thức tính giá vốn của MỘT xưởng. Nhận trọn các dòng của 1 đơn (ship và label thu theo
 * shipment nên phải nhìn cả đơn), trả kết quả từng dòng.
 *
 * <p>Mỗi xưởng một class: cách tính khác nhau (có/không ship, label gộp ProActive, cách tính phí
 * in…) nên KHÔNG nhồi if-else vào một chỗ — thêm xưởng là thêm class + đăng ký ở {@link
 * SupplierCostCalculatorRegistry}.
 */
public interface SupplierCostCalculator {

  /** Tag xưởng (cột Location của bảng giá, vd "Matterhorn") mà calculator này phụ trách. */
  String workshopTag();

  /**
   * @param orderLines mọi dòng của 1 đơn (ship/label thu theo shipment nên phải nhìn cả đơn)
   * @param prices bảng giá trả sup của đợt hiệu lực (service nạp sẵn)
   * @param taxInfo dữ kiện thuế mức đơn — xem {@link SupplierTaxPolicy}
   */
  List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo);
}
