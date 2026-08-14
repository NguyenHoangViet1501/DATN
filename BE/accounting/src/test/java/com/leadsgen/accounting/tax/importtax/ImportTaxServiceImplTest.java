package com.leadsgen.accounting.tax.importtax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJob;
import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Import thuế nhập khẩu — trọng tâm là cách đọc ô Color: "All color", danh sách màu, và "The rest
 * color" (ca này trước đây bị bỏ nên hàng nghìn SKU trắng thuế).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ImportTaxServiceImplTest {

  private static final String LOCATION_ID = "LOC-DENALI";

  /** Mốc bắt đầu áp dụng (chính xác đến giờ) của cửa sổ thuế dùng chung cho các test import. */
  private static final LocalDateTime APPLY_FROM = LocalDate.of(2026, 7, 1).atStartOfDay();

  @Mock private VariantImportTaxRepository repository;
  @Mock private ProductVariantRepository variantRepository;
  @Mock private LocationRepository locationRepository;
  @Mock private ProductRepository productRepository;
  @Mock private ImportTaxJobRepository jobRepository;
  @Mock private ImportTaxJobDetailRepository jobDetailRepository;

  private ImportTaxServiceImpl service() {
    when(jobRepository.save(any(ImportTaxJob.class)))
        .thenAnswer(
            inv -> {
              ImportTaxJob job = inv.getArgument(0);
              if (job.getId() == null) {
                job.setId(UUID.randomUUID());
              }
              return job;
            });
    Location loc = new Location();
    loc.setId(LOCATION_ID);
    loc.setTag("Denali");
    when(locationRepository.findAll()).thenReturn(List.of(loc));
    when(repository.findByVariantIdInAndCalcType(anyList(), anyString())).thenReturn(List.of());
    return new ImportTaxServiceImpl(
        repository,
        variantRepository,
        locationRepository,
        productRepository,
        jobRepository,
        jobDetailRepository);
  }

  private static ProductVariant variant(String color, String size) {
    return ProductVariant.builder()
        .id("V-" + color + "-" + size)
        .productShortcode("USG5000")
        .locationId(LOCATION_ID)
        .sku("USG5000-" + color.replace(" ", "") + "-" + size)
        .sizeName(size)
        .colorName(color)
        .active(true)
        .build();
  }

  /**
   * Header 2 tầng + các dòng data như file xưởng gửi (Category, Product, Size, Color, …, EU, WW).
   */
  private static byte[] csv(String... dataRows) {
    StringBuilder sb = new StringBuilder(",,,,,,Tax,\n");
    sb.append("Category,Product,Size name,Color,Shortcode,Location,EU,WW\n");
    for (String row : dataRows) {
      sb.append(row).append('\n');
    }
    return sb.toString().getBytes(StandardCharsets.UTF_8);
  }

  /** Service lưu bằng {@code saveAll(map.values())} nên phải bắt Iterable, không phải List. */
  private Map<String, VariantImportTax> savedByVariantId() {
    ArgumentCaptor<Iterable<VariantImportTax>> captor = ArgumentCaptor.captor();
    verify(repository).saveAll(captor.capture());
    Map<String, VariantImportTax> out = new java.util.LinkedHashMap<>();
    captor.getValue().forEach(t -> out.put(t.getVariantId(), t));
    return out;
  }

  /**
   * Ca đã gây mất thuế: file liệt kê tường minh vài màu rồi để phần còn lại cho "The rest color".
   * Dòng rest color phải áp cho ĐÚNG các màu chưa được liệt kê.
   */
  @Test
  void theRestColor_apThueChoCacMauChuaDuocLietKe() {
    List<ProductVariant> variants =
        List.of(
            variant("Ash", "S"),
            variant("Black", "S"),
            variant("Azalea", "S"),
            variant("Kiwi", "S"));
    when(variantRepository.findByProductShortcodeIn(any())).thenReturn(variants);

    service()
        .importTax(
            csv(
                "Printed Apparel,Unisex T-Shirt,S,\"Ash,Black\",USG5000,Denali,3.5,",
                "Printed Apparel,Unisex T-Shirt,S,The rest color,USG5000,Denali,4.5,"),
            "tax.csv",
            "package",
            APPLY_FROM,
            null);

    Map<String, VariantImportTax> saved = savedByVariantId();
    assertThat(saved).hasSize(4);
    assertThat(saved.get("V-Ash-S").getTaxEu()).isEqualByComparingTo("3.5");
    assertThat(saved.get("V-Black-S").getTaxEu()).isEqualByComparingTo("3.5");
    // Hai màu không có trong danh sách tường minh → nhận mức của dòng "The rest color".
    assertThat(saved.get("V-Azalea-S").getTaxEu()).isEqualByComparingTo("4.5");
    assertThat(saved.get("V-Kiwi-S").getTaxEu()).isEqualByComparingTo("4.5");
  }

  /** Dòng rest color đứng TRƯỚC dòng màu cụ thể vẫn phải loại đúng (index quét cả file trước). */
  @Test
  void theRestColor_dungTruocDongMauCuThe_vanLoaiDung() {
    when(variantRepository.findByProductShortcodeIn(any()))
        .thenReturn(List.of(variant("Ash", "S"), variant("Azalea", "S")));

    service()
        .importTax(
            csv(
                "Printed Apparel,Unisex T-Shirt,S,The rest color,USG5000,Denali,4.5,",
                "Printed Apparel,Unisex T-Shirt,S,Ash,USG5000,Denali,3.5,"),
            "tax.csv",
            "package",
            APPLY_FROM,
            null);

    Map<String, VariantImportTax> saved = savedByVariantId();
    assertThat(saved.get("V-Ash-S").getTaxEu()).isEqualByComparingTo("3.5");
    assertThat(saved.get("V-Azalea-S").getTaxEu()).isEqualByComparingTo("4.5");
  }

  /** Màu tường minh của size KHÁC không được loại oan màu của size đang xét. */
  @Test
  void theRestColor_chiLoaiMauTuongMinhCuaCungSize() {
    when(variantRepository.findByProductShortcodeIn(any()))
        .thenReturn(List.of(variant("Ash", "S"), variant("Ash", "M")));

    service()
        .importTax(
            csv(
                "Printed Apparel,Unisex T-Shirt,S,Ash,USG5000,Denali,3.5,",
                "Printed Apparel,Unisex T-Shirt,M,The rest color,USG5000,Denali,4.5,"),
            "tax.csv",
            "package",
            APPLY_FROM,
            null);

    Map<String, VariantImportTax> saved = savedByVariantId();
    assertThat(saved.get("V-Ash-S").getTaxEu()).isEqualByComparingTo("3.5");
    // Size M chưa có dòng màu cụ thể nào → "The rest color" vẫn phủ màu Ash của size M.
    assertThat(saved.get("V-Ash-M").getTaxEu()).isEqualByComparingTo("4.5");
  }

  /** Mọi màu đã được liệt kê → dòng rest color không còn gì để áp, và lý do bỏ qua phải nói rõ. */
  @Test
  void theRestColor_khongConMauNao_ghiLyDoRieng() {
    when(variantRepository.findByProductShortcodeIn(any()))
        .thenReturn(List.of(variant("Ash", "S")));

    var summary =
        service()
            .importTax(
                csv(
                    "Printed Apparel,Unisex T-Shirt,S,Ash,USG5000,Denali,3.5,",
                    "Printed Apparel,Unisex T-Shirt,S,The rest color,USG5000,Denali,4.5,"),
                "tax.csv",
                "package",
                APPLY_FROM,
                null);

    assertThat(summary.skippedRows()).isEqualTo(1);
    assertThat(summary.details())
        .anyMatch(d -> d.contains("không còn màu nào chưa được liệt kê ở dòng khác"));
  }

  @Test
  void importCuaSoMoi_taoBanGhiMoi_khongDeCuaSoCu() {
    // Variant đã có cửa sổ 1/7; import cho cửa sổ 11/7 phải TẠO bản ghi mới (giữ mức cũ cho kỳ cũ),
    // không sửa đè bản 1/7 — nếu đè thì đối soát lại kỳ trước sẽ ra số của kỳ sau.
    when(variantRepository.findByProductShortcodeIn(any())).thenReturn(List.of(variant("Ash", "S")));
    VariantImportTax cuaSoCu =
        VariantImportTax.builder()
            .id(1L)
            .variantId("V-Ash-S")
            .calcType("package")
            .taxEu(new java.math.BigDecimal("3.00"))
            .applyFrom(APPLY_FROM)
            .build();
    // Stub SAU khi dựng service: service() tự stub finder này về rỗng.
    ImportTaxServiceImpl svc = service();
    when(repository.findByVariantIdInAndCalcType(anyList(), anyString()))
        .thenReturn(List.of(cuaSoCu));

    svc.importTax(
        csv("Printed Apparel,Unisex T-Shirt,S,Ash,USG5000,Denali,4.5,"),
        "tax.csv",
        "package",
        LocalDate.of(2026, 7, 11).atStartOfDay(),
        null);

    Map<String, VariantImportTax> saved = savedByVariantId();
    VariantImportTax moi = saved.get("V-Ash-S");
    assertThat(moi.getId()).isNull(); // bản ghi MỚI, không phải bản 1/7
    assertThat(moi.getTaxEu()).isEqualByComparingTo("4.5");
    assertThat(moi.getApplyFrom()).isEqualTo(LocalDate.of(2026, 7, 11).atStartOfDay());
    assertThat(moi.getApplyTo()).isNull();
    assertThat(cuaSoCu.getTaxEu()).isEqualByComparingTo("3.00"); // cửa sổ cũ giữ nguyên
  }

  @Test
  void importLaiCungCuaSo_ghiDeDungBanGhiDo() {
    // Re-import đúng ngày bắt đầu cũ = sửa lại chính cửa sổ đó (không đẻ thêm bản trùng).
    when(variantRepository.findByProductShortcodeIn(any())).thenReturn(List.of(variant("Ash", "S")));
    VariantImportTax cuaSoCu =
        VariantImportTax.builder()
            .id(1L)
            .variantId("V-Ash-S")
            .calcType("package")
            .taxEu(new java.math.BigDecimal("3.00"))
            .applyFrom(APPLY_FROM)
            .build();
    ImportTaxServiceImpl svc = service();
    when(repository.findByVariantIdInAndCalcType(anyList(), anyString()))
        .thenReturn(List.of(cuaSoCu));

    svc.importTax(
        csv("Printed Apparel,Unisex T-Shirt,S,Ash,USG5000,Denali,4.5,"),
        "tax.csv",
        "package",
        APPLY_FROM,
        LocalDate.of(2026, 7, 10).atTime(java.time.LocalTime.MAX));

    assertThat(cuaSoCu.getTaxEu()).isEqualByComparingTo("4.5");
    assertThat(cuaSoCu.getApplyTo()).isEqualTo(LocalDate.of(2026, 7, 10).atTime(java.time.LocalTime.MAX));
  }

  @Test
  void ketThucChiChonNgay_daySangCuoiNgayDo() {
    // Nhập END mà để giờ 00:00 = "hết hiệu lực cuối ngày đó" (chuẩn hoá dùng chung với bảng giá
    // xưởng qua ImportWindow) — nếu giữ nguyên 00:00 thì đơn trong ngày end sẽ mất thuế.
    when(variantRepository.findByProductShortcodeIn(any())).thenReturn(List.of(variant("Ash", "S")));

    service()
        .importTax(
            csv("Printed Apparel,Unisex T-Shirt,S,Ash,USG5000,Denali,4.5,"),
            "tax.csv",
            "package",
            APPLY_FROM,
            LocalDate.of(2026, 7, 10).atStartOfDay());

    assertThat(savedByVariantId().get("V-Ash-S").getApplyTo())
        .isEqualTo(LocalDateTime.of(2026, 7, 10, 23, 59, 59, 999_999_000));
  }

  @Test
  void lichSuImport_coTuKhoa_locTheoTenFileDaTrim() {
    when(jobRepository
            .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
                any(), any(), any(String.class), any()))
        .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));

    service().listJobs(0, 10, null, null, "  Fansipan ");

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(jobRepository)
        .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
            any(), any(), captor.capture(), any());
    assertThat(captor.getValue()).isEqualTo("Fansipan");
  }

  @Test
  void lichSuImport_tuKhoaRong_chiLocTheoNgay() {
    when(jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(any(), any(), any()))
        .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));

    service().listJobs(0, 10, null, null, "   ");

    verify(jobRepository)
        .findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(any(), any(), any());
  }

  @Test
  void thieuNgayBatDau_baoLoiRoRang() {
    assertThatThrownBy(
            () ->
                service()
                    .importTax(
                        csv("Printed Apparel,Unisex T-Shirt,S,Ash,USG5000,Denali,4.5,"),
                        "tax.csv",
                        "package",
                        null,
                        null))
        .hasMessageContaining("thời điểm bắt đầu áp dụng");
  }

  @Test
  void ngayKetThucTruocNgayBatDau_baoLoiRoRang() {
    assertThatThrownBy(
            () ->
                service()
                    .importTax(
                        csv("Printed Apparel,Unisex T-Shirt,S,Ash,USG5000,Denali,4.5,"),
                        "tax.csv",
                        "package",
                        LocalDate.of(2026, 7, 11).atStartOfDay(),
                        LocalDate.of(2026, 7, 1).atStartOfDay()))
        .hasMessageContaining("Thời điểm kết thúc áp dụng");
  }

  /** "All color" vẫn phủ mọi màu như trước (không bị ca rest color làm hồi quy). */
  @Test
  void allColor_phuMoiMau() {
    when(variantRepository.findByProductShortcodeIn(any()))
        .thenReturn(List.of(variant("Ash", "S"), variant("Black", "S")));

    service()
        .importTax(csv("Accessories,Mug,S,All color,USG5000,Denali,3.5,"),
            "tax.csv",
            "package",
            APPLY_FROM,
            null);

    Map<String, VariantImportTax> saved = savedByVariantId();
    assertThat(saved).hasSize(2);
    assertThat(saved.values())
        .allMatch(t -> t.getTaxEu().compareTo(new java.math.BigDecimal("3.5")) == 0);
  }
}
