package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository de truy cap thong tin thue nhap khau US/WW theo variant.
 */
public interface VariantImportTaxRepository
    extends JpaRepository<VariantImportTax, Long> {

  /**
   * Tim cau hinh thue theo variant ID (bao gom ca ban ghi da xoa mem).
   */
  Optional<VariantImportTax> findByVariantId(String variantId);

  /**
   * Tim cau hinh thue dang hoat dong theo variant ID.
   */
  Optional<VariantImportTax> findByVariantIdAndDeletedFalse(
      String variantId);

  /**
   * Tim danh sach thue dang hoat dong cho tap variant IDs.
   */
  List<VariantImportTax> findByVariantIdInAndDeletedFalse(
      Collection<String> variantIds);
}
