package com.leadsgen.accounting.salereport;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadsgen.accounting.salereport.domain.SaleReportJob;
import com.leadsgen.accounting.salereport.domain.SaleReportJobStatus;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vòng đời job Sale report. {@code submit} lưu PENDING (commit ngay) rồi phát event để worker @Async
 * chạy query Oracle nền. Các mark* chạy transaction riêng để trạng thái luôn được ghi kể cả khi
 * query lỗi. Kết quả lưu JSON (headers + rows) ở result_json.
 */
@Service
@RequiredArgsConstructor
public class SaleReportJobServiceImpl implements SaleReportJobService {

  private static final int MAX_ERROR = 1000;

  private final SaleReportJobRepository jobRepository;
  private final ApplicationEventPublisher eventPublisher;
  private final ObjectMapper objectMapper;

  @Override
  @Transactional
  public SaleReportJob submit(LocalDate from, LocalDate to) {
    SaleReportJob job =
        jobRepository.save(
            SaleReportJob.builder()
                .fromDate(from)
                .toDate(to)
                .queryType(com.leadsgen.accounting.salereport.domain.SaleReportQueryType.DATE_RANGE)
                .status(SaleReportJobStatus.PENDING)
                .build());
    eventPublisher.publishEvent(new SaleReportJobSubmittedEvent(job.getId(), from, to));
    return job;
  }

  @Override
  @Transactional
  public SaleReportJob submitPackageJob(java.util.List<String> packageIds) {
    if (packageIds == null || packageIds.isEmpty()) {
      throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Danh sách Package ID không được rỗng.");
    }
    SaleReportJob job =
        jobRepository.save(
            SaleReportJob.builder()
                .queryType(com.leadsgen.accounting.salereport.domain.SaleReportQueryType.PACKAGE_IDS)
                .packageCount(packageIds.size())
                .status(SaleReportJobStatus.PENDING)
                .build());
    eventPublisher.publishEvent(new SaleReportJobSubmittedEvent(job.getId(), packageIds));
    return job;
  }

  @Override
  @Transactional(readOnly = true)
  public SaleReportJob get(UUID id) {
    return jobRepository
        .findById(id)
        .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
  }

  @Override
  @Transactional
  public boolean markRunning(UUID id) {
    SaleReportJob job = get(id);
    if (job.getStatus() != SaleReportJobStatus.PENDING) {
      return false; // đã bị hủy/kết thúc trước khi worker chạy → bỏ qua
    }
    job.setStatus(SaleReportJobStatus.RUNNING);
    job.setStartedAt(Instant.now());
    jobRepository.save(job);
    return true;
  }

  @Override
  @Transactional
  public void markSucceeded(UUID id, SaleReportRawData data, boolean truncated) {
    SaleReportJob job = get(id);
    if (job.getStatus() != SaleReportJobStatus.RUNNING) {
      return; // bị hủy trong lúc chạy → giữ nguyên trạng thái (không ghi đè CANCELLED)
    }
    job.setStatus(SaleReportJobStatus.SUCCEEDED);
    job.setRowCount(data.rows().size());
    job.setColCount(data.headers().size());
    job.setTruncated(truncated);
    job.setResultJson(toJson(data));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markFailed(UUID id, String errorMessage) {
    SaleReportJob job = get(id);
    if (job.getStatus() != SaleReportJobStatus.RUNNING) {
      return; // bị hủy trong lúc chạy → không ghi đè CANCELLED thành FAILED
    }
    job.setStatus(SaleReportJobStatus.FAILED);
    job.setErrorMessage(cap(errorMessage));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public SaleReportJob cancel(UUID id) {
    SaleReportJob job = get(id);
    if (job.getStatus() == SaleReportJobStatus.PENDING
        || job.getStatus() == SaleReportJobStatus.RUNNING) {
      job.setStatus(SaleReportJobStatus.CANCELLED);
      job.setFinishedAt(Instant.now());
      jobRepository.save(job);
    }
    return job;
  }

  @Override
  @Transactional(readOnly = true)
  public SaleReportRawData result(UUID id) {
    SaleReportJob job = get(id);
    if (job.getStatus() != SaleReportJobStatus.SUCCEEDED || job.getResultJson() == null) {
      throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
    }
    return fromJson(job.getResultJson());
  }

  @Override
  @Transactional(readOnly = true)
  public byte[] exportCsv(UUID id) {
    return SaleReportCsvWriter.write(result(id));
  }

  private String toJson(SaleReportRawData data) {
    try {
      return objectMapper.writeValueAsString(data);
    } catch (JsonProcessingException e) {
      throw new BusinessException(ErrorCode.INTERNAL_ERROR);
    }
  }

  private SaleReportRawData fromJson(String json) {
    try {
      return objectMapper.readValue(json, SaleReportRawData.class);
    } catch (JsonProcessingException e) {
      throw new BusinessException(ErrorCode.INTERNAL_ERROR);
    }
  }

  private static String cap(String s) {
    if (s == null) {
      return null;
    }
    return s.length() <= MAX_ERROR ? s : s.substring(0, MAX_ERROR);
  }
}
