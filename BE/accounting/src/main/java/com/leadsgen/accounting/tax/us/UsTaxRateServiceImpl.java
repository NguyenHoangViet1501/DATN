package com.leadsgen.accounting.tax.us;

import com.leadsgen.accounting.tax.us.dto.UsTaxRateResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UsTaxRateServiceImpl implements UsTaxRateService {

  private final UsTaxRateRepository repository;

  @Override
  @Transactional(readOnly = true)
  public List<UsTaxRateResponse> listRates() {
    return repository.findAllByOrderByStateNameAsc().stream().map(UsTaxRateResponse::from).toList();
  }
}
