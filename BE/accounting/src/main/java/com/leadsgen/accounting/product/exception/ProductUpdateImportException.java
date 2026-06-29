package com.leadsgen.accounting.product.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Lỗi nghiệp vụ khi import file "Update sản phẩm" (file sai định dạng, thiếu cột khóa...). */
public class ProductUpdateImportException extends BusinessException {

  public ProductUpdateImportException(String message) {
    super(ErrorCode.PRODUCT_UPDATE_FAILED, message);
  }

  public ProductUpdateImportException(String message, Throwable cause) {
    super(ErrorCode.PRODUCT_UPDATE_FAILED, message, cause);
  }
}
