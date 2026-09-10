package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.domain.RoleCode;
import com.leadsgen.accounting.auth.domain.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

  Optional<User> findByEmail(String email);

  /**
   * Dùng ở luồng cần quyền (đăng nhập, cấp lại token): nạp sẵn roles trong 1 query. Không có fetch
   * join thì {@code user.getRoles()} ngoài transaction sẽ ném LazyInitializationException (§1.11
   * tránh N+1 / open-in-view đang tắt).
   */
  @EntityGraph(attributePaths = "roles")
  Optional<User> findWithRolesByEmail(String email);

  @EntityGraph(attributePaths = "roles")
  Optional<User> findWithRolesById(UUID id);

  /** Mọi user mang một vai trò cụ thể — dùng để rà soát/hạ quyền (xem AdminAccountInitializer). */
  @EntityGraph(attributePaths = "roles")
  List<User> findAllWithRolesByRolesCode(RoleCode code);

  /**
   * Trang danh sách tài khoản. CỐ Ý không gắn {@code @EntityGraph}: fetch join collection kèm
   * phân trang khiến Hibernate kéo toàn bộ bảng về rồi cắt trang trong bộ nhớ
   * (HHH90003004). Roles được nạp riêng bằng {@link #findAllWithRolesByIdIn} — xem
   * UserAdminServiceImpl.
   */
  Page<User> findAllBy(Pageable pageable);

  /** Tìm theo email hoặc tên hiển thị, không phân biệt hoa thường (§1.16 filter danh sách). */
  @Query(
      """
      SELECT u FROM User u
      WHERE LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
         OR LOWER(COALESCE(u.displayName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
      """)
  Page<User> searchByEmailOrDisplayName(@Param("keyword") String keyword, Pageable pageable);

  /**
   * Nạp roles cho một nhóm user đã biết id — 1 query cho cả trang thay vì N query lazy.
   *
   * <p>Kết quả trả về là chính các entity đang được quản lý trong persistence context, nên sau lời
   * gọi này {@code getRoles()} trên các đối tượng của trang cũng đã sẵn sàng.
   */
  @EntityGraph(attributePaths = "roles")
  List<User> findAllWithRolesByIdIn(Collection<UUID> ids);

  boolean existsByEmail(String email);
}
