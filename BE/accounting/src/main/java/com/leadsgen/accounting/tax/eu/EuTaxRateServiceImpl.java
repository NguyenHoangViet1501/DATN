package com.leadsgen.accounting.tax.eu;

import com.leadsgen.accounting.tax.eu.dto.EuTaxRateResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EuTaxRateServiceImpl implements EuTaxRateService {

  private final EuTaxRateRepository repository;

  @Override
  @Transactional(readOnly = true)
  public List<EuTaxRateResponse> listRates() {
    return repository.findAllByOrderByCountryNameAsc().stream()
        .map(EuTaxRateResponse::from)
        .toList();
  }
}
