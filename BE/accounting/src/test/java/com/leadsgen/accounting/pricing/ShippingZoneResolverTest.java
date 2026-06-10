package com.leadsgen.accounting.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.domain.ShippingZoneMember;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ShippingZoneResolverTest {

  // 2 location khác id nhưng cùng tag "Matterhorn" → dùng chung 1 bộ zone.
  private static final String LOC_TSC = "feeiFVNPgjmnzB8I";
  private static final String LOC_TSC_TTS = "hzxCJqcVBUcMwUSf";
  private static final String LOC_GRAND = "CiETbto5GQFbVk6D";

  @Mock private ShippingZoneMemberRepository memberRepository;
  @Mock private LocationRepository locationRepository;
  @InjectMocks private ShippingZoneResolver resolver;

  @BeforeEach
  void setUp() {
    lenient().when(locationRepository.findById(LOC_TSC)).thenReturn(Optional.of(loc("Matterhorn")));
    lenient()
        .when(locationRepository.findById(LOC_TSC_TTS))
        .thenReturn(Optional.of(loc("Matterhorn")));
    lenient().when(locationRepository.findById(LOC_GRAND)).thenReturn(Optional.of(loc("Grand")));

    // Matterhorn: AS & AK là US_STATE. Grand: chỉ AK (không có AS).
    lenient()
        .when(memberRepository.findByTagAndMemberCodeAndPriceSource("Matterhorn", "AS", PriceSource.FACTORY))
        .thenReturn(Optional.of(usState("AS")));
    lenient()
        .when(memberRepository.findByTagAndMemberCodeAndPriceSource("Matterhorn", "AK", PriceSource.FACTORY))
        .thenReturn(Optional.of(usState("AK")));
    lenient()
        .when(memberRepository.findByTagAndMemberCodeAndPriceSource("Grand", "AK", PriceSource.FACTORY))
        .thenReturn(Optional.of(usState("AK")));
    lenient()
        .when(memberRepository.findByTagAndMemberCodeAndPriceSource("Matterhorn", "NL", PriceSource.FACTORY))
        .thenReturn(Optional.of(country("NL", "C_AT_FR_NL")));
  }

  @Test
  void cungTag_haiLocationDungChungZone() {
    // 2 location id khác nhau nhưng cùng tag Matterhorn → cùng kết quả
    assertThat(resolver.resolve(LOC_TSC, "US", "AS", PriceSource.FACTORY)).isEqualTo(ShippingZones.US_STATE);
    assertThat(resolver.resolve(LOC_TSC_TTS, "US", "AS", PriceSource.FACTORY)).isEqualTo(ShippingZones.US_STATE);
  }

  @Test
  void usStateKhacNhauTheoTag() {
    // AS: Matterhorn = US_STATE, Grand = US (Grand không liệt kê AS)
    assertThat(resolver.resolve(LOC_TSC, "US", "AS", PriceSource.FACTORY)).isEqualTo(ShippingZones.US_STATE);
    assertThat(resolver.resolve(LOC_GRAND, "US", "AS", PriceSource.FACTORY)).isEqualTo(ShippingZones.US);
    // AK: cả 2 đều US_STATE
    assertThat(resolver.resolve(LOC_GRAND, "US", "AK", PriceSource.FACTORY)).isEqualTo(ShippingZones.US_STATE);
  }

  @Test
  void usBangLienKe_traUs() {
    assertThat(resolver.resolve(LOC_TSC, "US", "CA", PriceSource.FACTORY)).isEqualTo(ShippingZones.US);
    assertThat(resolver.resolve(LOC_TSC, "US", null, PriceSource.FACTORY)).isEqualTo(ShippingZones.US);
  }

  @Test
  void countryGroup_traZoneKeyNhom() {
    assertThat(resolver.resolve(LOC_TSC, "NL", null, PriceSource.FACTORY)).isEqualTo("C_AT_FR_NL");
  }

  @Test
  void ngoaiUs_khongMatch_traWw() {
    assertThat(resolver.resolve(LOC_GRAND, "JP", null, PriceSource.FACTORY)).isEqualTo(ShippingZones.WW);
    assertThat(resolver.resolve(LOC_TSC, "us", " as ", PriceSource.FACTORY)).isEqualTo(ShippingZones.US_STATE);
  }

  private static Location loc(String tag) {
    Location l = new Location();
    l.setTag(tag);
    return l;
  }

  private static ShippingZoneMember usState(String code) {
    return ShippingZoneMember.builder()
        .memberCode(code)
        .zoneKey(ShippingZones.US_STATE)
        .kind(ZoneKind.US_STATE)
        .build();
  }

  private static ShippingZoneMember country(String code, String zoneKey) {
    return ShippingZoneMember.builder()
        .memberCode(code)
        .zoneKey(zoneKey)
        .kind(ZoneKind.COUNTRY)
        .build();
  }
}
