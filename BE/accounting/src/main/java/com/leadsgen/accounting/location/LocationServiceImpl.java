package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.location.dto.LocationResponse;
import com.leadsgen.accounting.location.dto.UpdateLocationFlagsRequest;
import com.leadsgen.accounting.location.dto.UpdateLocationFlagsRequest.TagFlags;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service trien khai logic doc va cap nhat thong tin xuong.
 */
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
  public List<LocationResponse> updateFlags(UpdateLocationFlagsRequest request) {
    for (TagFlags item : request.items()) {
      // 3 khu vuc loai tru nhau: bat nhieu hon 1 co la du lieu sai (tax tinh theo dung 1 vung).
      int regions = (item.eu() ? 1 : 0) + (item.us() ? 1 : 0) + (item.uk() ? 1 : 0);
      if (regions > 1) {
        throw new BusinessException(
            ErrorCode.VALIDATION_ERROR,
            "Một xưởng (tag) chỉ được thuộc một trong EU / US / UK"
        );
      }
    }

    Map<String, TagFlags> flagsByTag = request.items().stream()
        .collect(Collectors.toMap(TagFlags::tag, f -> f, (first, second) -> second));

    List<Location> locations = locationRepository.findByTagIn(flagsByTag.keySet());
    for (Location location : locations) {
      TagFlags flags = flagsByTag.get(location.getTag());
      if (flags != null) {
        location.setEu(flags.eu());
        location.setUs(flags.us());
        location.setUk(flags.uk());
      }
    }
    locationRepository.saveAll(locations);

    return listTagged();
  }
}
