package com.leadsgen.accounting.dashboard.cost;

import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsQuery;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse;

/** Dashboard giá vốn và lợi nhuận gộp (UC09.3). Read-only. */
public interface CostAnalyticsService {

  CostAnalyticsResponse analytics(CostAnalyticsQuery query);
}
