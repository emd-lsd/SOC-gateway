export function riskLabel(risk?: string | null) {
  switch (risk) {
    case "CRITICAL":
      return "Критический";
    case "HIGH":
      return "Высокий";
    case "MEDIUM":
      return "Средний";
    case "LOW":
      return "Низкий";
    default:
      return "Не определен";
  }
}

export function statusLabel(status?: string | null) {
  switch (status) {
    case "RECEIVED":
      return "Получен";
    case "VERDICT_READY":
      return "Вердикт готов";
    case "RESPONSE_PROPOSED":
      return "Ожидает подтверждения";
    case "BLOCKED":
      return "Заблокирован";
    case "LLM_FAILED":
      return "Ошибка LLM";
    case "FALSE_POSITIVE":
      return "Ложное срабатывание";
    case "RESOLVED":
      return "Закрыт";
    default:
      return status ?? "нет данных";
  }
}

export function tppStatusLabel(status?: string | null) {
  switch (status) {
    case "ACTIVE":
      return "Активен";
    case "BLOCKED":
      return "Заблокирован";
    case "MANUAL_REVIEW":
      return "На проверке";
    case "DISABLED":
      return "Отключен";
    default:
      return status ?? "нет данных";
  }
}
