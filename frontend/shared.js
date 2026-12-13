export const state = { token: sessionStorage.getItem('kpk-token'), user: null, route: [], filters: {} };
export const main = document.querySelector('#main');

export function esc(value) {
  return String(value ?? '').replace(/[&<>"']/g, char => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  })[char]);
}

const labels = {
  USER: 'Слушатель', TEACHER: 'Преподаватель', ADMIN: 'Администратор',
  DRAFT: 'Черновик', PENDING_MODERATION: 'На модерации', PUBLISHED: 'Опубликован', HIDDEN: 'Скрыт',
  ACTIVE: 'Активна', BLOCKED: 'Заблокирован', COMPLETED: 'Завершена', PENDING_PAYMENT: 'Ожидает оплаты',
  PENDING_REVIEW: 'Ожидает проверки', PENDING: 'В ожидании', APPROVED: 'Одобрено',
  REJECTED: 'Отклонено', FAILED: 'Оплата не прошла', REFUNDED: 'Возврат оформлен',
  REQUESTED: 'Запрос на возврат на рассмотрении', DECLINED: 'В возврате отказано', FULFILLED: 'Возврат оформлен',
  IN_PERSON: 'Очно', ONLINE_SCHEDULED: 'Онлайн по расписанию', ONLINE_SELF_PACED: 'В своём темпе', HYBRID: 'Смешанный формат'
};
export const formats = ['IN_PERSON', 'ONLINE_SCHEDULED', 'ONLINE_SELF_PACED', 'HYBRID'];
export const label = value => labels[value] ?? value ?? '—';
export const money = value => Number(value) === 0 ? 'Бесплатно' : new Intl.NumberFormat('ru-RU', {
  style: 'currency', currency: 'RUB', maximumFractionDigits: 2
}).format(value);
export function date(value) {
  if (!value) return '—';
  if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return value.split('-').reverse().join('.');
  return new Date(value).toLocaleDateString('ru-RU');
}

export function tag(value) {
  const appearance = ['PUBLISHED', 'ACTIVE', 'APPROVED', 'COMPLETED', 'REFUNDED', 'FULFILLED'].includes(value) ? 'good'
    : ['REJECTED', 'FAILED', 'BLOCKED', 'DECLINED', 'HIDDEN'].includes(value) ? 'off'
    : value === 'REQUESTED' || String(value).startsWith('PENDING') ? 'warn' : '';
  return `<span class="tag ${appearance}">${esc(label(value))}</span>`;
}

export const title = (heading, description = '') => `<div class="heading"><h1>${esc(heading)}</h1>${description ? `<p>${esc(description)}</p>` : ''}</div>`;
export const empty = (heading, text) => `<div class="empty"><h3>${esc(heading)}</h3><p>${esc(text)}</p></div>`;
export const button = (text, style = '') => `<button class="button ${style}" type="submit">${esc(text)}</button>`;
export const link = (text, route, style = 'secondary') => `<a class="button ${style}" href="#${esc(route)}">${esc(text)}</a>`;
export const back = (text, route) => `<a class="breadcrumb" href="#${esc(route)}">← ${esc(text)}</a>`;
export const action = (text, type, id = '', info = '', style = 'secondary small') =>
  `<button type="button" class="button ${style}" data-action="${esc(type)}" data-id="${esc(id)}" data-info="${esc(info)}">${esc(text)}</button>`;
export const tabs = (links, current) => `<div class="tabs">${links.map(([key, text]) =>
  `<a class="button secondary small" href="#${esc(key)}"${current === key ? ' aria-current="page"' : ''}>${esc(text)}</a>`).join('')}</div>`;

export function field(caption, name, { type = 'text', value = '', attrs = '', options, placeholder = '' } = {}) {
  const id = `field-${++field.next}`;
  let control;
  if (options) {
    control = `<select name="${name}" id="${id}" ${attrs}>${options.map(([key, text]) =>
      `<option value="${esc(key)}"${String(value) === String(key) ? ' selected' : ''}>${esc(text)}</option>`).join('')}</select>`;
  } else if (type === 'textarea') {
    control = `<textarea name="${name}" id="${id}" placeholder="${esc(placeholder)}" ${attrs}>${esc(value)}</textarea>`;
  } else {
    control = `<input type="${type}" name="${name}" id="${id}" value="${esc(value)}" placeholder="${esc(placeholder)}" ${attrs}>`;
  }
  return `<div class="field"><label for="${id}">${esc(caption)}</label>${control}</div>`;
}
field.next = 0;

export const hidden = (name, value) => `<input type="hidden" name="${name}" value="${esc(value)}">`;
export const encode = encodeURIComponent;
export const query = fields => {
  const params = new URLSearchParams(Object.entries(fields).filter(([, value]) => value !== '' && value != null));
  return params.size ? `?${params}` : '';
};
export const lines = value => String(value ?? '').split(/\r?\n/).map(entry => entry.trim()).filter(Boolean);

export function safeUrl(value) {
  try {
    const url = new URL(value, location.origin);
    return ['http:', 'https:'].includes(url.protocol) ? url.href : null;
  } catch {
    return null;
  }
}

export class ApiError extends Error {
  constructor(status, text) {
    const fallback = {
      400: 'Проверьте заполненные данные.', 401: 'Войдите в систему или проверьте email и пароль.',
      403: 'У вашей роли нет доступа к этому действию.', 404: 'Данные не найдены.',
      409: 'Действие недоступно при текущем статусе.', 502: 'Сервис временно недоступен. Повторите запрос.',
      503: 'Сервис временно недоступен. Повторите запрос.'
    };
    super(text || fallback[status] || 'Сервис вернул ошибку. Повторите запрос позже.');
    this.status = status;
  }
}

export async function api(path, { method = 'GET', body, download = false } = {}) {
  const headers = {};
  if (state.token) headers.Authorization = `Bearer ${state.token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  let response;
  try {
    response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError(503);
  }
  const json = (response.headers.get('content-type') || '').includes('json');
  if (!response.ok) {
    const payload = json ? await response.json() : await response.text();
    const message = json ? payload.detail || payload.message : payload.trim();
    throw new ApiError(response.status, !json && message.startsWith('<') ? '' : message);
  }
  if (download) return response.blob();
  if (response.status === 204 || response.status === 202) return null;
  return json ? response.json() : response.text();
}

export async function optional(path) {
  try { return await api(path); } catch (error) {
    if (error.status === 404 || error.status === 409) return null;
    throw error;
  }
}

export async function download(path, filename) {
  const blob = await api(path, { download: true });
  const url = URL.createObjectURL(blob);
  const anchor = Object.assign(document.createElement('a'), { href: url, download: filename });
  anchor.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
