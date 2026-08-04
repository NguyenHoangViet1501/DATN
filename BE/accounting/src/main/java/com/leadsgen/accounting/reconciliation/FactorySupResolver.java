package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Gộp tên xưởng (partner) về 1 tên SUP CHÍNH theo TAG trong bảng locations — DÙNG CHUNG cho báo cáo
 * nhóm xưởng và Check detail (để 2 nơi gộp giống nhau). Quy tắc: tag "Grand" → "MadEngine" (gom mọi
 * MadEngine Ens/Maradona/...); tag khác → GIỮ chính tên xưởng, chỉ bỏ hậu tố "TTS" (TSC + TSC TTS →
 * "TSC"). CHỈ gộp biến thể TTS của cùng 1 xưởng — KHÔNG gộp các xưởng tên khác nhau dù chung tag (vd
 * tag "China" gồm Champy/Xufa/Tayna/TianLong/EffiPrint là các xưởng RIÊNG, giữ nguyên từng tên).
 * Partner không khớp location nào → thử khớp mờ (bỏ ký tự đặc biệt + hậu tố tts/ky), không được thì
 * giữ nguyên.
 */
@Component
@RequiredArgsConstructor
public class FactorySupResolver {

  private static final String GRAND_TAG = "Grand";
  private static final String GRAND_SUP = "MadEngine";

  private final LocationRepository locationRepository;

  /** Nạp bảng tag 1 lần rồi trả resolver dùng cho cả 1 báo cáo (tránh query lặp). */
  public Resolver snapshot() {
    Map<String, String> canonicalByName = new HashMap<>();
    for (Location loc : locationRepository.findByTagIsNotNullOrderByTagAscNameAsc()) {
      if (loc.getName() != null) {
        canonicalByName.put(loc.getName(), canonicalName(loc.getTag(), loc.getName()));
      }
    }
    return new Resolver(canonicalByName);
  }

  /**
   * Tên SUP chính của 1 location: tag "Grand" → "MadEngine" (gom mọi MadEngine con); còn lại → CHÍNH
   * tên đó, chỉ BỎ hậu tố "TTS" (TSC TTS → TSC). Nhờ vậy chỉ gộp biến thể TTS của cùng xưởng, KHÔNG
   * gộp các xưởng tên khác nhau chung tag.
   */
  private static String canonicalName(String tag, String name) {
    if (GRAND_TAG.equalsIgnoreCase(tag)) {
      return GRAND_SUP;
    }
    return stripLabelSuffix(name);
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
