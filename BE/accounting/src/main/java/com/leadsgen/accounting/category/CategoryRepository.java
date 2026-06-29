package com.leadsgen.accounting.category;

import com.leadsgen.accounting.category.domain.Category;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, String> {

  /** name UNIQUE → trả 0 hoặc 1. */
  Optional<Category> findByName(String name);
}
