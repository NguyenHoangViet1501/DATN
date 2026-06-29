/** Placeholder cho các trang chưa làm content (§trước mắt chỉ dựng khung). */
export function ComingSoon({ title }: { title: string }) {
  return (
    <section className="flex flex-col gap-2">
      <h2 className="text-xl font-semibold text-brand-navy">{title}</h2>
      <p className="text-zinc-500">Tính năng đang được phát triển.</p>
    </section>
  );
}
