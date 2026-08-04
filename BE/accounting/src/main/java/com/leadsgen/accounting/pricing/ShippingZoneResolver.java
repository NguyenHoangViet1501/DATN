package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingZoneMember;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Resolve địa chỉ đơn (country, state) → <b>zone key</b> cho variant ở 1 location.
 *
 * <p>Membership zone định nghĩa theo <b>tag</b> (file giá; vd Matterhorn 11 mã, Grand 8 mã).
 * Variant chỉ mang {@code location_id} → tra {@code locations.tag} rồi tra {@code
 * shipping_zone_members}. Quy tắc:
 *
 * <ol>
 *   <li>country=US &amp; state ∈ bảng (theo tag) → zone_key của state (US_STATE).
 *   <li>country=US, state không match → {@code US} (đất liền).
 *   <li>country (≠US): chuẩn hóa tên đầy đủ → ISO-2 ({@link CountryCodeResolver}), ∈ bảng →
 *       zone_key nhóm country (vd {@code C_AT_FR_NL}).
 *   <li>còn lại → {@code WW}.
 * </ol>
 *
 * <p>Nhờ scope theo tag, cùng state AS là US_STATE ở tag Matterhorn nhưng US ở tag Grand.
 */
@Component
@RequiredArgsConstructor
public class ShippingZoneResolver {

  private static final Set<String> US_COUNTRY = Set.of("US", "USA", "UNITED STATES");

  private final ShippingZoneMemberRepository memberRepository;
  private final LocationRepository locationRepository;
  private final CountryCodeResolver countryCodeResolver;

  /**
   * @param locationId location sản xuất của variant (→ tag → bộ zone của file)
   * @param country mã/tên quốc gia đơn (vd "US")
   * @param state mã bang đơn (vd "AA", "CA"); có thể null/blank
   * @return zone key để query variant_shipping_prices(method, zone)
   */
  public String resolve(String locationId, String country, String state, PriceSource source) {
    String tag = tagOf(locationId);
    if (isUnitedStates(country)) {
      // Đơn US: CHỈ tra thành viên US_STATE — không để state (vd "CA" = California) ăn nhầm member
      // COUNTRY cùng mã ("CA" = Canada). Không khớp state → US đất liền.
      String zone = lookup(tag, state, source, ZoneKind.US_STATE);
      return zone != null ? zone : ShippingZones.US;
    }
    // Report ghi tên nước đầy đủ ("United Kingdom") còn member_code là mã ISO-2 ("GB") → chuẩn hóa.
    // Đơn ngoài US: CHỈ tra thành viên COUNTRY.
    String zone = lookup(tag, countryCodeResolver.toIso2(country), source, ZoneKind.COUNTRY);
    return zone != null ? zone : ShippingZones.WW;
  }

  private String tagOf(String locationId) {
    if (locationId == null) {
      return null;
    }
    return locationRepository.findById(locationId).map(Location::getTag).orElse(null);
  }

  private String lookup(String tag, String code, PriceSource source, ZoneKind kind) {
    if (tag == null || code == null || code.isBlank()) {
      return null;
    }
    return memberRepository
        .findByTagAndMemberCodeAndPriceSourceAndKind(
            tag, code.trim().toUpperCase(Locale.ROOT), source, kind)
        .map(ShippingZoneMember::getZoneKey)
        .orElse(null);
  }

  private static boolean isUnitedStates(String country) {
    return country != null && US_COUNTRY.contains(country.trim().toUpperCase(Locale.ROOT));
  }
}
