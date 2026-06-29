package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.domain.Location;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationRepository extends JpaRepository<Location, String> {

  /** Tra location theo tag (vd "Matterhorn") — cột Location trong file giá bán là tag. */
  List<Location> findByTag(String tag);

  /**
   * Tra location theo tag KHÔNG phân biệt hoa/thường (file giá đầy đủ ghi "rocky" ↔ tag "Rocky").
   */
  List<Location> findByTagIgnoreCase(String tag);

  /** Lấy danh sách location thuộc tập tags. */
  List<Location> findByTagIn(java.util.Collection<String> tags);

  /**
   * Location có tag (bỏ tag NULL), sắp theo tag rồi name để gom nhóm hiển thị. Master data bị chặn
   * kích thước (~vài chục dòng) nên trả hết, không phân trang.
   */
  List<Location> findByTagIsNotNullOrderByTagAscNameAsc();
}
