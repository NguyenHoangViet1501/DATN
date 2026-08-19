package com.leadsgen.accounting.location.dto;

import com.leadsgen.accounting.location.domain.Location;

/** Thông tin location/xưởng trả ra cho FE (id, name, info, tag, eu, us, uk). Wire JSON snake_case. */
public record LocationResponse(
    String id,
    String name,
    String info,
    String tag,
    boolean eu,
    boolean us,
    boolean uk
) {

  public static LocationResponse from(Location location) {
    return new LocationResponse(
        location.getId(),
        location.getName(),
        location.getInfo(),
        location.getTag(),
        location.isEu(),
        location.isUs(),
        location.isUk()
    );
  }
}
