package com.leadsgen.accounting.costreport.calc;

/** Dịch vụ thêm mà report bật cho dòng (cột Additional Service). */
public record SupplierCostServices(
    boolean priority, boolean orderWithLabel, boolean proactiveTracking) {

  public static final SupplierCostServices NONE = new SupplierCostServices(false, false, false);
}
