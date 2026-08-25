package com.leadsgen.accounting.costreport.calc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Registry phải nhận đúng tag của từng xưởng, và KHÔNG có nhánh mặc định cho xưởng lạ. */
class SupplierCostCalculatorRegistryTest {

  private final SupplierCostCalculatorRegistry registry =
      new SupplierCostCalculatorRegistry(
          List.of(new MatterhornSupplierCostCalculator(), new SwiftPodSupplierCostCalculator()));

  @Test
  void nhậnTagCủaCảHaiXưởng_khôngPhânBiệtHoaThường() {
    assertThat(registry.forTag("Matterhorn")).isPresent();
    assertThat(registry.forTag("Denali")).isPresent();
    assertThat(registry.forTag("denali")).isPresent();
    assertThat(registry.forTag(" Denali ")).isPresent();
  }

  @Test
  void xưởngChưaKhaiCôngThức_trảRỗngChứKhôngTínhBừa() {
    assertThat(registry.forTag("Atlas")).isEmpty();
    assertThat(registry.forTag(null)).isEmpty();
    assertThat(registry.forTag("Swift POD")).isEmpty(); // tên hiển thị, không phải tag
  }
}
