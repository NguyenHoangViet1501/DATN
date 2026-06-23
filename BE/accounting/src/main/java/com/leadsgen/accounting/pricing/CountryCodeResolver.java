package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.CountryAlias;
import jakarta.annotation.PostConstruct;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Chuẩn hóa cột COUNTRY của sale report (tên tiếng Anh đầy đủ vd "United Kingdom") → mã ISO-2 (vd
 * "GB") để khớp {@code shipping_zone_members.member_code}.
 *
 * <p>Bảng {@code country_aliases} chỉ ~28 dòng nên load 1 lần vào map trong bộ nhớ (snapshot bất
 * biến), tránh query mỗi dòng đối chiếu. Gọi {@link #reload()} sau khi cập nhật alias (vd import
 * CSV) để nạp lại. Map-only nên không dùng {@code @Cacheable}/TTL.
 */
@Component
@RequiredArgsConstructor
public class CountryCodeResolver {

  private static final Logger log = LoggerFactory.getLogger(CountryCodeResolver.class);
  private static final Pattern ISO2 = Pattern.compile("[A-Za-z]{2}");

  private final CountryAliasRepository aliasRepository;

  /** Snapshot tên nước UPPERCASE → ISO-2; thay nguyên cụm khi reload (đọc nhiều, ghi hiếm). */
  private volatile Map<String, String> nameToIso2 = Map.of();

  @PostConstruct
  public void reload() {
    Map<String, String> map =
        aliasRepository.findAll().stream()
            .collect(
                Collectors.toMap(
                    a -> a.getCountryName().trim().toUpperCase(Locale.ROOT),
                    CountryAlias::getIso2,
                    (a, b) -> a));
    this.nameToIso2 = Map.copyOf(map);
    log.info("Đã nạp {} country alias", this.nameToIso2.size());
  }

  /**
   * "United Kingdom" → "GB"; "FR" (sẵn 2 ký tự) → "FR"; null/blank hoặc chưa map → null (resolver
   * tự fallback WW).
   */
  public String toIso2(String country) {
    if (country == null) {
      return null;
    }
    String trimmed = country.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (ISO2.matcher(trimmed).matches()) {
      return trimmed.toUpperCase(Locale.ROOT);
    }
    String code = nameToIso2.get(trimmed.toUpperCase(Locale.ROOT));
    if (code == null) {
      log.debug("Country '{}' chưa có alias ISO-2 → fallback WW", trimmed);
    }
    return code;
  }
}
