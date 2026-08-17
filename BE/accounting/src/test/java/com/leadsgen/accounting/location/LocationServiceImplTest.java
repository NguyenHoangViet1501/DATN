package com.leadsgen.accounting.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.location.dto.LocationResponse;
import com.leadsgen.accounting.location.dto.UpdateLocationFlagsRequest;
import com.leadsgen.accounting.location.dto.UpdateLocationFlagsRequest.TagFlags;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LocationServiceImplTest {

  @Mock private LocationRepository locationRepository;
  @InjectMocks private LocationServiceImpl service;

  @Test
  void listTagged_mapEntitySangResponse() {
    when(locationRepository.findByTagIsNotNullOrderByTagAscNameAsc())
        .thenReturn(List.of(loc("id1", "TSC", "TSC info", "Matterhorn")));

    List<LocationResponse> result = service.listTagged();

    assertThat(result).hasSize(1);
    LocationResponse r = result.get(0);
    assertThat(r.id()).isEqualTo("id1");
    assertThat(r.name()).isEqualTo("TSC");
    assertThat(r.info()).isEqualTo("TSC info");
    assertThat(r.tag()).isEqualTo("Matterhorn");
    assertThat(r.eu()).isFalse();
    assertThat(r.us()).isFalse();
    assertThat(r.uk()).isFalse();
  }

  @Test
  void listTagged_rongTraVeListRong() {
    when(locationRepository.findByTagIsNotNullOrderByTagAscNameAsc()).thenReturn(List.of());
    assertThat(service.listTagged()).isEmpty();
  }

  @Test
  @SuppressWarnings("unchecked")
  void updateFlags_setDongLoatMoiLocationCungTag() {
    Location a = loc("id1", "TSC", "TSC info", "Matterhorn");
    Location b = loc("id2", "TSC TTS", "TSC Label", "Matterhorn");
    when(locationRepository.findByTagIn(java.util.Set.of("Matterhorn"))).thenReturn(List.of(a, b));
    when(locationRepository.findByTagIsNotNullOrderByTagAscNameAsc()).thenReturn(List.of(a, b));

    service.updateFlags(
        new UpdateLocationFlagsRequest(List.of(new TagFlags("Matterhorn", true, false, false))));

    ArgumentCaptor<List<Location>> captor = ArgumentCaptor.forClass(List.class);
    org.mockito.Mockito.verify(locationRepository).saveAll(captor.capture());
    assertThat(captor.getValue()).allMatch(Location::isEu);
    assertThat(captor.getValue()).allMatch(l -> !l.isUs());
    assertThat(captor.getValue()).allMatch(l -> !l.isUk());
  }

  @Test
  @SuppressWarnings("unchecked")
  void updateFlags_setCoUkTheoTag() {
    Location a = loc("id1", "TSC", "TSC info", "Matterhorn");
    when(locationRepository.findByTagIn(java.util.Set.of("Matterhorn"))).thenReturn(List.of(a));
    when(locationRepository.findByTagIsNotNullOrderByTagAscNameAsc()).thenReturn(List.of(a));

    service.updateFlags(
        new UpdateLocationFlagsRequest(List.of(new TagFlags("Matterhorn", false, false, true))));

    ArgumentCaptor<List<Location>> captor = ArgumentCaptor.forClass(List.class);
    org.mockito.Mockito.verify(locationRepository).saveAll(captor.capture());
    assertThat(captor.getValue()).allMatch(Location::isUk);
    assertThat(captor.getValue()).allMatch(l -> !l.isEu() && !l.isUs());
  }

  @Test
  void updateFlags_cannotBeBothEuAndUs() {
    UpdateLocationFlagsRequest request = new UpdateLocationFlagsRequest(
        List.of(new TagFlags("Matterhorn", true, true, false))
    );

    assertThatThrownBy(() -> service.updateFlags(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Một xưởng (tag) chỉ được thuộc một trong EU / US / UK");
  }

  @Test
  void updateFlags_cannotBeBothUkAndEu() {
    UpdateLocationFlagsRequest request = new UpdateLocationFlagsRequest(
        List.of(new TagFlags("Matterhorn", true, false, true))
    );

    assertThatThrownBy(() -> service.updateFlags(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Một xưởng (tag) chỉ được thuộc một trong EU / US / UK");
  }

  private static Location loc(String id, String name, String info, String tag) {
    Location l = new Location();
    l.setId(id);
    l.setName(name);
    l.setInfo(info);
    l.setTag(tag);
    return l;
  }
}
