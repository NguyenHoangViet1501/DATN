import { describe, expect, it } from "vitest";
import { NAV_ITEMS, visibleNavItems } from "./nav-items";

const USERS_HREF = "/dashboard/accounts/users";

function hrefs(items: ReturnType<typeof visibleNavItems>): string[] {
  return items.flatMap((i) => (i.children ?? []).map((c) => c.href).concat(i.href ? [i.href] : []));
}

/**
 * Menu chỉ là lớp trải nghiệm — ẩn cho gọn mắt, KHÔNG phải bảo mật. Test này khoá đúng một việc:
 * người không đủ quyền thì không thấy mục dẫn tới trang họ chắc chắn bị từ chối.
 */
describe("visibleNavItems", () => {
  it("ADMIN thấy mục Danh sách tài khoản", () => {
    expect(hrefs(visibleNavItems({ roles: ["ADMIN", "USER"] }))).toContain(USERS_HREF);
  });

  it("USER thường KHÔNG thấy mục Danh sách tài khoản", () => {
    expect(hrefs(visibleNavItems({ roles: ["USER"] }))).not.toContain(USERS_HREF);
  });

  it("chưa đăng nhập thì cũng không thấy", () => {
    expect(hrefs(visibleNavItems(null))).not.toContain(USERS_HREF);
  });

  /** Ẩn nhầm cả các mục không giới hạn quyền sẽ làm người dùng mất hết chức năng. */
  it("USER vẫn thấy đầy đủ các mục còn lại", () => {
    const forUser = hrefs(visibleNavItems({ roles: ["USER"] }));
    const forAdmin = hrefs(visibleNavItems({ roles: ["ADMIN", "USER"] }));

    expect(forUser).toContain("/dashboard/accounts");
    expect(forUser).toContain("/dashboard/accounts/change-password");
    expect(forUser).toContain("/dashboard/workshops");

    // Số mục bị ẩn suy ra TỪ CHÍNH dữ liệu, không đếm cứng: thêm mục ADMIN-only mới thì test vẫn
    // đúng, nhưng ẩn nhầm một mục không giới hạn quyền thì vẫn bị bắt.
    const adminOnly = NAV_ITEMS.flatMap((i) => i.children ?? []).filter(
      (c) => c.requiresRole === "ADMIN",
    );
    expect(forAdmin.length - forUser.length).toBe(adminOnly.length);
    for (const leaf of adminOnly) {
      expect(forUser).not.toContain(leaf.href);
    }
  });

  it("USER không thấy 2 mục lịch sử của Quản lý sản phẩm", () => {
    const forUser = hrefs(visibleNavItems({ roles: ["USER"] }));

    expect(forUser).not.toContain("/dashboard/products/import-history");
    expect(forUser).not.toContain("/dashboard/products/update-history");
    // Nhưng vẫn xem được danh mục sản phẩm.
    expect(forUser).toContain("/dashboard/products");
  });

  it("nhóm mà mọi mục con đều bị ẩn thì ẩn luôn cả nhóm", () => {
    const groupsForUser = visibleNavItems({ roles: ["USER"] });
    expect(groupsForUser.every((g) => !g.children || g.children.length > 0)).toBe(true);
  });

  /** Mặc định không giới hạn: thêm mục mới mà quên khai báo thì mọi người vẫn thấy, không mất tính năng. */
  it("mục không khai báo requiresRole thì ai cũng thấy", () => {
    const unrestricted = NAV_ITEMS.flatMap((i) => i.children ?? []).filter(
      (c) => c.requiresRole === undefined,
    );
    const forUser = hrefs(visibleNavItems({ roles: ["USER"] }));
    for (const leaf of unrestricted) {
      expect(forUser).toContain(leaf.href);
    }
  });
});
