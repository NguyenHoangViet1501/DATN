package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.dto.LocationResponse;
import java.util.List;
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
}
