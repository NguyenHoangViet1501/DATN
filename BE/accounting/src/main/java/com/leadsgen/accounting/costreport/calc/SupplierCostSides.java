package com.leadsgen.accounting.costreport.calc;

/**
 * Số mặt in của 1 dòng, đọc từ cột Side của Sale report. Blank price là giá PHÔI TRẦN (chưa gồm mặt
 * in nào) nên MỌI mặt đều tính phí — khác giá bán, nơi giá tier đã gồm 1 mặt.
 */
public record SupplierCostSides(int front, int back, int other) {

  public static final SupplierCostSides NONE = new SupplierCostSides(0, 0, 0);
}
