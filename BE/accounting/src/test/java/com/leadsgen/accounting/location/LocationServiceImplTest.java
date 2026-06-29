package com.leadsgen.accounting.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.location.dto.LocationResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
  }

  @Test
  void listTagged_rongTraVeListRong() {
    when(locationRepository.findByTagIsNotNullOrderByTagAscNameAsc()).thenReturn(List.of());
    assertThat(service.listTagged()).isEmpty();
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
