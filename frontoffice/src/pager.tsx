export const PAGE_SIZE = 10;

export function slicePage<T>(items: T[], page: number): T[] {
  const pages = Math.max(1, Math.ceil(items.length / PAGE_SIZE));
  const current = Math.min(Math.max(page, 0), pages - 1);
  return items.slice(current * PAGE_SIZE, current * PAGE_SIZE + PAGE_SIZE);
}

export function Pager({
  page,
  total,
  onPage,
}: {
  page: number;
  total: number;
  onPage: (page: number) => void;
}) {
  if (total === 0) {
    return null;
  }
  const pages = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const current = Math.min(page, pages - 1);
  const from = current * PAGE_SIZE + 1;
  const to = Math.min(total, (current + 1) * PAGE_SIZE);
  return (
    <div className="pager">
      <button type="button" disabled={current === 0} onClick={() => onPage(current - 1)}>
        Anterior
      </button>
      <span>
        {from}–{to} de {total}
      </span>
      <button type="button" disabled={current >= pages - 1} onClick={() => onPage(current + 1)}>
        Siguiente
      </button>
    </div>
  );
}
