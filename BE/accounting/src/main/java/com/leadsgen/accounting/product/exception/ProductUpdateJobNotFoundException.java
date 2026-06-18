package com.leadsgen.accounting.product.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Không tìm thấy job "Update sản phẩm" theo id. */
public class ProductUpdateJobNotFoundException extends BusinessException {

  public ProductUpdateJobNotFoundException(String message) {
    super(ErrorCode.PRODUCT_UPDATE_JOB_NOT_FOUND, message);
  }
}
