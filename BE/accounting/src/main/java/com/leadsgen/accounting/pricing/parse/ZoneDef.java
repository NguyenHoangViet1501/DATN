package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.domain.ZoneKind;
import java.util.List;

/**
 * Định nghĩa 1 zone parse từ header file giá: key + loại + danh sách mã thành viên.
 *
 * <ul>
 *   <li>{@code US_STATE} → members = state code (AK, HI, PR...) đã chuẩn hoá (bỏ prefix "US-").
 *   <li>{@code COUNTRY} → members = country code (NL, AT, FR...); zoneKey = {@code C_<sorted>}.
 *   <li>US / WW → không có member (members rỗng); resolver xử lý fallback.
 * </ul>
 */
public record ZoneDef(String zoneKey, ZoneKind kind, List<String> members) {}
