package com.leadsgen.accounting.tax.vat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.tax.vat.domain.VatExemptSeller;
import com.leadsgen.accounting.tax.vat.dto.CreateVatExemptSellerRequest;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VatExemptSellerServiceImplTest {

  private static final String APPROVED = "approved";

  @Mock private VatExemptSellerRepository repository;
  @InjectMocks private VatExemptSellerServiceImpl service;

  @Test
  void listApproved_mapEntitySangResponse() {
    when(repository.findByStateOrderByCompanyAsc(APPROVED))
        .thenReturn(List.of(seller("Srl4deadJ0aEkOPj", "A27428", "PL7272445205", "PL", "ROBERT")));

    List<VatExemptSellerResponse> result = service.listApproved();

    assertThat(result).hasSize(1);
    VatExemptSellerResponse r = result.get(0);
    assertThat(r.id()).isEqualTo("Srl4deadJ0aEkOPj");
    assertThat(r.userId()).isEqualTo("A27428");
    assertThat(r.state()).isEqualTo(APPROVED);
  }

  @Test
  void softDelete_chuyenStateDeleted() {
    VatExemptSeller entity = seller("id1", "A1", "V1", "PL", "Cty");
    when(repository.findById("id1")).thenReturn(Optional.of(entity));

    VatExemptSellerResponse result = service.softDelete("id1");

    assertThat(result.state()).isEqualTo("deleted");
    verify(repository).save(entity);
  }

  @Test
  void softDelete_khongThayThiNem() {
    when(repository.findById("missing")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.softDelete("missing")).isInstanceOf(BusinessException.class);
  }

  @Test
  void addManual_taoMoiKhiUserChuaTonTaiApproved() {
    when(repository.existsByUserIdAndState("A100", APPROVED)).thenReturn(false);

    VatExemptSellerResponse result =
        service.addManual(new CreateVatExemptSellerRequest("A100", "PL123", "PL", "Cty mới"));

    assertThat(result.userId()).isEqualTo("A100");
    assertThat(result.state()).isEqualTo(APPROVED);
    assertThat(result.id()).isNotBlank();
    verify(repository).save(any(VatExemptSeller.class));
  }

  @Test
  void addManual_userTrungApprovedThiNem() {
    when(repository.existsByUserIdAndState("A1", APPROVED)).thenReturn(true);

    assertThatThrownBy(
            () -> service.addManual(new CreateVatExemptSellerRequest("A1", null, null, null)))
        .isInstanceOf(BusinessException.class);
    verify(repository, never()).save(any());
  }

  private static VatExemptSeller seller(
      String id, String userId, String vatNumber, String countryCode, String company) {
    VatExemptSeller s = new VatExemptSeller();
    s.setId(id);
    s.setUserId(userId);
    s.setVatNumber(vatNumber);
    s.setCountryCode(countryCode);
    s.setCompany(company);
    s.setValid(true);
    s.setState(APPROVED);
    s.setSourceCreated(LocalDate.of(2025, 8, 11));
    return s;
  }
}
