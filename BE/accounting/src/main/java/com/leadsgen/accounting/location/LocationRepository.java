package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.domain.Location;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationRepository extends JpaRepository<Location, String> {

  /** Tra location theo tag (vd "Matterhorn") — cột Location trong file giá bán là tag. */
  List<Location> findByTag(String tag);

  /**
   * Location có tag (bỏ tag NULL), sắp theo tag rồi name để gom nhóm hiển thị. Master data bị chặn
   * kích thước (~vài chục dòng) nên trả hết, không phân trang.
   */
  List<Location> findByTagIsNotNullOrderByTagAscNameAsc();
}
