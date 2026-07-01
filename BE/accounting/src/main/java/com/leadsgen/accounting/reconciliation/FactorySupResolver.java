package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Gộp tên xưởng (partner) về 1 tên SUP CHÍNH theo TAG trong bảng locations — DÙNG CHUNG cho báo cáo
 * nhóm xưởng và Check detail (để 2 nơi gộp giống nhau). Quy tắc: tag "Grand" → "MadEngine" (gom mọi
 * MadEngine Ens/Maradona/...); tag khác → tên KHÔNG chứa "TTS" ngắn nhất cùng tag (TSC + TSC TTS →
 * "TSC"). Partner không khớp location nào → thử khớp mờ (bỏ ký tự đặc biệt + hậu tố tts/ky), không
 * được thì giữ nguyên.
 */
@Component
@RequiredArgsConstructor
public class FactorySupResolver {

  private static final String GRAND_TAG = "Grand";
  private static final String GRAND_SUP = "MadEngine";
  private static final String TTS = "TTS";

  private final LocationRepository locationRepository;

  /** Nạp bảng tag 1 lần rồi trả resolver dùng cho cả 1 báo cáo (tránh query lặp). */
  public Resolver snapshot() {
    Map<String, List<Location>> byTag =
        locationRepository.findByTagIsNotNullOrderByTagAscNameAsc().stream()
            .collect(Collectors.groupingBy(Location::getTag));
    Map<String, String> canonicalByName = new HashMap<>();
    byTag.forEach(
        (tag, locs) -> {
          String canonical = canonicalSup(tag, locs);
          for (Location loc : locs) {
            canonicalByName.put(loc.getName(), canonical);
          }
        });
    return new Resolver(canonicalByName);
  }

  private static String canonicalSup(String tag, List<Location> locs) {
    if (GRAND_TAG.equalsIgnoreCase(tag)) {
      return GRAND_SUP;
    }
    return locs.stream()
        .map(Location::getName)
        .filter(n -> n != null && !n.toUpperCase(Locale.ROOT).contains(TTS))
        .min(Comparator.comparingInt(String::length))
        .orElseGet(() -> locs.get(0).getName());
  }

  private static final String MADENGINE_PREFIX = "madengine";

  /** Chuẩn hoá khớp mờ: bỏ ký tự không alphanumeric + hậu tố "tts" để TSC TTS ≈ TSC. */
  private static String normalize(String s) {
    if (s == null) {
      return "";
    }
    String lower = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    return lower.endsWith("tts") ? lower.substring(0, lower.length() - 3) : lower;
  }

  /** Bỏ hậu tố nhãn " TTS"/"TTS" (giữ nguyên hoa/thường) cho xưởng KHÔNG có trong locations. */
  private static String stripLabelSuffix(String s) {
    String lower = s.toLowerCase(Locale.ROOT);
    if (lower.endsWith(" tts")) {
      return s.substring(0, s.length() - 4).trim();
    }
    if (lower.endsWith("tts")) {
      return s.substring(0, s.length() - 3).trim();
    }
    return s;
  }

  /**
   * Snapshot resolver: giữ map tag đã nạp, gộp partner → sup chính (immutable, dùng trong 1 call).
   */
  public static final class Resolver {
    private final Map<String, String> canonicalByName;

    private Resolver(Map<String, String> canonicalByName) {
      this.canonicalByName = canonicalByName;
    }

    /** Tên sup chính của partner; null → null. Không khớp được → giữ nguyên (đã trim). */
    public String resolve(String partnerName) {
      if (partnerName == null) {
        return null;
      }
      String trimmed = partnerName.trim();
      String exact = canonicalByName.get(trimmed);
      if (exact != null) {
        return exact;
      }
      String norm = normalize(trimmed);
      // MadEngine có NHIỀU xưởng (Ens/Maradona/Embroidery/KY/Licensing/...) → mọi tên bắt đầu
      // "madengine" gộp về "MadEngine", kể cả xưởng chưa có trong locations.
      if (norm.startsWith(MADENGINE_PREFIX)) {
        return GRAND_SUP;
      }
      for (Map.Entry<String, String> e : canonicalByName.entrySet()) {
        if (normalize(e.getKey()).equals(norm)) {
          return e.getValue();
        }
      }
      // Không khớp location: vẫn gộp biến thể "... TTS" về tên gốc (đồng nhất với Check detail).
      return stripLabelSuffix(trimmed);
    }
  }
}
