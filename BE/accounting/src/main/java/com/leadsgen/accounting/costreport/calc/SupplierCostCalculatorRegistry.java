package com.leadsgen.accounting.costreport.calc;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Tag xưởng → công thức tính giá vốn của xưởng đó. Spring tự gom mọi {@link SupplierCostCalculator}
 * nên thêm xưởng chỉ cần thêm 1 class, không sửa file này.
 *
 * <p>Tag chưa có công thức → {@link Optional#empty()}: caller đánh dấu đơn "chưa hỗ trợ xưởng X"
 * thay vì tính bừa bằng công thức của xưởng khác.
 *
 * <p>Khoá tra thường là TAG, nhưng calculator được phép khai TÊN LOCATION khi nhiều xưởng riêng
 * dùng chung một tag (tag {@code China} = 5 xưởng khác nhau) — caller tra tên trước rồi mới tới
 * tag, xem {@code SupplierCostCalculationService#workshopKeyOf}.
 */
@Component
public class SupplierCostCalculatorRegistry {

  private final Map<String, SupplierCostCalculator> byTag;

  public SupplierCostCalculatorRegistry(List<SupplierCostCalculator> calculators) {
    this.byTag =
        calculators.stream()
            .collect(
                Collectors.toMap(
                    c -> normalize(c.workshopTag()), Function.identity(), (a, b) -> a));
  }

  public Optional<SupplierCostCalculator> forTag(String workshopTag) {
    return workshopTag == null
        ? Optional.empty()
        : Optional.ofNullable(byTag.get(normalize(workshopTag)));
  }

  private static String normalize(String tag) {
    return tag.trim().toLowerCase(Locale.ROOT);
  }
}
