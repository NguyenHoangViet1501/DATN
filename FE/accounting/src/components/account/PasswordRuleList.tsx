import { Circle, CircleCheck } from "lucide-react";
import { PASSWORD_RULES } from "@/features/auth/schemas/auth-schema";

/**
 * Checklist quy tắc mật khẩu, tự đánh dấu khi đạt (dùng chung cho đổi / tạo / đặt lại mật khẩu —
 * luật lấy từ PASSWORD_RULES, khớp validation BE).
 */
export function PasswordRuleList({ password }: { password: string }) {
  return (
    <ul
      aria-label="Yêu cầu mật khẩu"
      className="flex flex-wrap gap-x-4 gap-y-1.5 rounded-lg border border-zinc-200 bg-zinc-50/70 px-3 py-2.5"
    >
      {PASSWORD_RULES.map((rule) => {
        const ok = rule.test(password);
        const Icon = ok ? CircleCheck : Circle;
        return (
          <li
            key={rule.label}
            className={
              "flex items-center gap-1.5 text-xs transition-colors " +
              (ok ? "font-medium text-emerald-600" : "text-zinc-500")
            }
          >
            <Icon className="h-3.5 w-3.5 shrink-0" aria-hidden />
            {rule.label}
          </li>
        );
      })}
    </ul>
  );
}
