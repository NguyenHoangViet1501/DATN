package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.location.dto.LocationResponse;
import com.leadsgen.accounting.location.dto.UpdateLocationEuRequest;
import com.leadsgen.accounting.location.dto.UpdateLocationEuRequest.TagEuFlag;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LocationServiceImpl implements LocationService {

  private final LocationRepository locationRepository;

  @Override
  @Transactional(readOnly = true)
  public List<LocationResponse> listTagged() {
    return locationRepository.findByTagIsNotNullOrderByTagAscNameAsc().stream()
        .map(LocationResponse::from)
        .toList();
  }

  @Override
  @Transactional
  public List<LocationResponse> updateEuFlags(UpdateLocationEuRequest request) {
    // Trùng tag lấy giá trị sau cùng; set đồng loạt mọi location cùng tag qua findByTagIn (1 query).
    Map<String, Boolean> euByTag =
        request.items().stream()
            .collect(Collectors.toMap(TagEuFlag::tag, TagEuFlag::eu, (first, second) -> second));

    List<Location> locations = locationRepository.findByTagIn(euByTag.keySet());
    for (Location location : locations) {
      Boolean eu = euByTag.get(location.getTag());
      if (eu != null) {
        location.setEu(eu);
      }
    }
    locationRepository.saveAll(locations);

    return listTagged();
  }
}
