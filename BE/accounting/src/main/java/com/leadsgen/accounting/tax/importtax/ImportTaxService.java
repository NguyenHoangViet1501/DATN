package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.tax.importtax.dto.ImportTaxCatalogPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxJobPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxJobResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxProductRowResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxSummaryResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Service quan ly thue nhap khau US/WW/EU.
 */
public interface ImportTaxService {

  /**
   * Lay danh sach catalog thue nhap khau phan trang (nhom theo product), theo thue DANG AP tai ngay
   * {@code at} (null = hom nay).
   */
  ImportTaxCatalogPageResponse list(
      int page, int size, String q, String tag, String calcType, LocalDate at);

  /**
   * Lay danh sach cac SKU chi tiet (variants) cua mot dong san pham, theo thue dang ap tai {@code
   * at} (null = hom nay).
   */
  List<ImportTaxProductRowResponse> listVariants(
      String shortcode,
      String size,
      String locationId,
      String calcType,
      LocalDate at
  );

  /**
   * Import thue nhap khau tu du lieu file CSV (luu lich su thanh 1 job) cho CUA SO hieu luc
   * [{@code applyFrom}, {@code applyTo}] — chinh xac den GIO; {@code applyTo} null = cua so mo.
   */
  ImportTaxSummaryResponse importTax(
      byte[] csvBytes,
      String sourceFile,
      String calcType,
      LocalDateTime applyFrom,
      LocalDateTime applyTo);

  /**
   * Lay lich su import thue phan trang (moi nhat truoc), loc theo ngay created_at va TEN FILE
   * ({@code q}, chua chuoi, khong phan biet hoa thuong; rong = khong loc).
   */
  ImportTaxJobPageResponse listJobs(int page, int size, LocalDate from, LocalDate to, String q);

  /**
   * Lay chi tiet 1 job import thue (kem danh sach canh bao/dong bi bo).
   */
  ImportTaxJobResponse getJob(UUID jobId);

  /**
   * Thu hoi 1 lan import: xoa mem toan bo thue duoc import trong cung file (batch).
   */
  ImportTaxJobResponse revoke(UUID jobId);

  /**
   * Xoa mot cau hinh thue theo ID.
   */
  void delete(Long id);
}
