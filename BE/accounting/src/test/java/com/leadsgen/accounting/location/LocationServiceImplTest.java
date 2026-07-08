package com.leadsgen.accounting.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.location.dto.LocationResponse;
import com.leadsgen.accounting.location.dto.UpdateLocationEuRequest;
import com.leadsgen.accounting.location.dto.UpdateLocationEuRequest.TagEuFlag;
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
  }

  @Test
  void listTagged_rongTraVeListRong() {
    when(locationRepository.findByTagIsNotNullOrderByTagAscNameAsc()).thenReturn(List.of());
    assertThat(service.listTagged()).isEmpty();
  }

  @Test
  void updateEuFlags_setDongLoatMoiLocationCungTag() {
    Location a = loc("id1", "TSC", "TSC info", "Matterhorn");
    Location b = loc("id2", "TSC TTS", "TSC Label", "Matterhorn");
    when(locationRepository.findByTagIn(java.util.Set.of("Matterhorn"))).thenReturn(List.of(a, b));
    when(locationRepository.findByTagIsNotNullOrderByTagAscNameAsc()).thenReturn(List.of(a, b));

    service.updateEuFlags(new UpdateLocationEuRequest(List.of(new TagEuFlag("Matterhorn", true))));

    ArgumentCaptor<List<Location>> captor = ArgumentCaptor.forClass(List.class);
    org.mockito.Mockito.verify(locationRepository).saveAll(captor.capture());
    assertThat(captor.getValue()).allMatch(Location::isEu);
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
