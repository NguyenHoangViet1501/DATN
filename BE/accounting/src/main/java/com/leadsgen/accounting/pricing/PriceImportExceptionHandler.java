package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.exception.PriceImportException;
import com.leadsgen.accounting.pricing.exception.PriceImportJobNotFoundException;
import java.time.Instant;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Map lỗi nghiệp vụ import → 422 với body chuẩn (code/message/trace_id/timestamp) §1.16/§1.17. */
@RestControllerAdvice(assignableTypes = PriceImportController.class)
public class PriceImportExceptionHandler {

  @ExceptionHandler(PriceImportException.class)
  public ProblemDetail handlePriceImport(PriceImportException ex) {
    return problem(HttpStatus.UNPROCESSABLE_ENTITY, "PRICE_IMPORT_FAILED", ex.getMessage());
  }

  @ExceptionHandler(PriceImportJobNotFoundException.class)
  public ProblemDetail handleJobNotFound(PriceImportJobNotFoundException ex) {
    return problem(HttpStatus.NOT_FOUND, "PRICE_IMPORT_JOB_NOT_FOUND", ex.getMessage());
  }

  private static ProblemDetail problem(HttpStatus status, String code, String message) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, message);
    problem.setProperties(
        Map.of(
            "code",
            code,
            "trace_id",
            String.valueOf(MDC.get("trace_id")),
            "timestamp",
            Instant.now().toString()));
    return problem;
  }
}
