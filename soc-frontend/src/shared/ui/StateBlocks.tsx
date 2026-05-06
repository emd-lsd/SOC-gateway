export function LoadingBlock({ title = "Загрузка данных..." }: { title?: string }) {
  return <div className="state-block">{title}</div>;
}

export function ErrorBlock({ title = "Не удалось загрузить данные", detail }: { title?: string; detail?: string }) {
  return (
    <div className="state-block error">
      <strong>{title}</strong>
      {detail && <span>{detail}</span>}
    </div>
  );
}

export function EmptyBlock({ title = "Данных пока нет" }: { title?: string }) {
  return <div className="state-block">{title}</div>;
}
