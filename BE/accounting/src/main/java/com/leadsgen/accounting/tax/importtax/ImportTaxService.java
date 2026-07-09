package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.tax.importtax.dto.ImportTaxCatalogPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxProductRowResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxSummaryResponse;
import java.util.List;

/**
 * Service quan ly thue nhap khau US/WW.
 */
public interface ImportTaxService {

  /**
   * Lay danh sach catalog thue nhap khau phan trang (nhom theo product).
   */
  ImportTaxCatalogPageResponse list(int page, int size, String q, String tag);

  /**
   * Lay danh sach cac SKU chi tiet (variants) cua mot dong san pham.
   */
  List<ImportTaxProductRowResponse> listVariants(
      String shortcode,
      String size,
      String locationId
  );

  /**
   * Import thue nhap khau tu du lieu file CSV.
   */
  ImportTaxSummaryResponse importTax(byte[] csvBytes);

  /**
   * Xoa mot cau hinh thue theo ID.
   */
  void delete(Long id);
}
