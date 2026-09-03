package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn tag {@code Rocky UK} — CÙNG xưởng Print Logistics với {@link
 * RockySupplierCostCalculator}, chỉ khác cách hệ thống nguồn đặt tag cho location UK.
 *
 * <p>Đây là chỗ DUY NHẤT trong package cố ý KẾ THỪA calculator của xưởng khác: hai tag này là một
 * xưởng, dùng chung một file bảng giá và một luật thu, nên đổi luật là phải đổi cả hai — ngược hẳn
 * với {@link GearmentSupplierCostCalculator} / {@link SwiftPodSupplierCostCalculator} (hai xưởng
 * độc lập nên phải là 2 class rời).
 *
 * <p>Phải khai riêng vì {@link SupplierCostCalculatorRegistry} tra theo ĐÚNG một tag, mà cả hai tag
 * đều xuất hiện thật: migration {@code V25} từng gộp {@code Rocky UK} → {@code Rocky}, nhưng nút
 * "Tự động cập nhật sản phẩm" ghi đè {@code locations.tag} từ hệ thống nguồn nên tag cũ quay lại.
 * Thiếu class này thì đơn của location UK ra "chưa có công thức giá vốn cho xưởng Rocky UK".
 */
@Component
public class RockyUkSupplierCostCalculator extends RockySupplierCostCalculator {

  public static final String TAG = "Rocky UK";

  @Override
  public String workshopTag() {
    return TAG;
  }
}
