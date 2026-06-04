import { redirect } from "next/navigation";

/** Trang gốc → điều hướng vào đăng nhập (đã đăng nhập thì /login sẽ tự đẩy sang /dashboard). */
export default function Home() {
  redirect("/login");
}
