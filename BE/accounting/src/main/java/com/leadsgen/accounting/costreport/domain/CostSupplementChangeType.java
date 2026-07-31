package com.leadsgen.accounting.costreport.domain;

/** Kiểu thay đổi của 1 dòng trong lần import bổ sung. */
public enum CostSupplementChangeType {
  /** Dòng/package CHƯA có trong kỳ, file bổ sung tạo mới → thu hồi thì XOÁ dòng đó. */
  ADDED,
  /** Dòng/package đã có, file bổ sung ĐỔI GIÁ → thu hồi thì trả về giá cũ. */
  UPDATED
}
