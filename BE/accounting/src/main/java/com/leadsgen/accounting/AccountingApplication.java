package com.leadsgen.accounting;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AccountingApplication {

  public static void main(String[] args) {
    // Chạy JVM ở UTC để khớp hibernate.jdbc.time_zone=UTC: LocalDateTime (vd payment_date — NGÀY
    // doanh thu) lưu NGUYÊN VĂN wall-clock, Instant vẫn đúng UTC. Chỗ cần giờ VN dùng ZoneId tường
    // minh (Asia/Ho_Chi_Minh) nên không bị ảnh hưởng.
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    SpringApplication.run(AccountingApplication.class, args);
  }
}
