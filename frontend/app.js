import { action, api, download, encode, esc, lines, main, query, state, title } from './shared.js';
import { account, auth, catalog, course, payment, study, testPage } from './student.js';
import { admin, journal, question, reports, teach } from './staff.js';

const navigation = document.querySelector('#navigation');
const toast = document.querySelector('#toast');
let toastTimer;
let renderId = 0;

function notify(message, error = false) {
  clearTimeout(toastTimer);
  toast.textContent = message;
  toast.classList.toggle('error', error);
  toast.hidden = false;
  toastTimer = setTimeout(() => { toast.hidden = true; }, error ? 8000 : 5000);
}

function menu(section) {
  const links = [['catalog', 'Каталог']];
  if (!state.user) {
    links.push(['auth/login', 'Войти']);
  } else {
    links.push(['account', 'Кабинет']);
    if (state.user.role === 'TEACHER') links.push(['teach', 'Мои курсы']);
    if (state.user.role === 'ADMIN') links.push(['admin', 'Администрирование']);
  }
  navigation.innerHTML = links.map(([href, text]) =>
    `<a href="#${href}"${href.split('/')[0] === section ? ' aria-current="page"' : ''}>${text}</a>`
  ).join('') + (state.user ? action('Выйти', 'logout') : '');
}

const screens = {
  catalog,
  course,
  auth: (mode, ...rest) => auth(mode, rest),
  account,
  payment,
  study,
  test: testPage,
  teach,
  admin,
  reports
};

function getRoute() {
  const parts = location.hash.slice(1).split('/').filter(Boolean);
  return Object.hasOwn(screens, parts[0]) ? parts : ['catalog'];
}

async function render({ focus = false } = {}) {
  const [section, ...args] = getRoute();
  const id = ++renderId;
  state.route = [section, ...args];
  menu(section);
  main.setAttribute('aria-busy', 'true');
  try {
    const html = await screens[section](...args);
    if (id !== renderId) return;
    main.innerHTML = html;
    if (focus) main.focus({ preventScroll: true });
  } catch (error) {
    if (id !== renderId) return;
    if (error.status === 401 && state.token) {
      clearSession();
      main.innerHTML = auth('login', state.route);
      menu('auth');
      notify('Сеанс завершён. Войдите снова.', true);
    } else {
      main.innerHTML = `${title('Не удалось открыть страницу')}<div class="error-panel"><p>${esc(error.message)}</p>
        <div class="actions">${action('Повторить', 'refresh')}<a href="#catalog">К каталогу</a></div></div>`;
    }
  } finally {
    if (id === renderId) main.setAttribute('aria-busy', 'false');
  }
}

function go(route) {
  if (location.hash === `#${route}`) return render();
  location.hash = route;
}

function clearSession() {
  sessionStorage.removeItem('kpk-token');
  state.token = null;
  state.user = null;
}

async function signIn(email, password) {
  const result = await api('/auth/login', { method: 'POST', body: { email, password } });
  state.token = result.token;
  try {
    state.user = await api('/me');
    sessionStorage.setItem('kpk-token', state.token);
  } catch (error) {
    clearSession();
    throw error;
  }
}

const formHandlers = {
  filters(data) {
    state.filters = data;
    return render();
  },
  async login(data) {
    await signIn(data.email, data.password);
    go(data.returnTo || (state.user.role === 'ADMIN' ? 'admin' : state.user.role === 'TEACHER' ? 'teach' : 'account'));
    notify('Вы вошли в систему.');
  },
  async register(data) {
    const { email, password } = data;
    await api('/auth/register', { method: 'POST', body: { email, password } });
    await signIn(email, password);
    go(data.returnTo || 'account/profile');
    notify('Аккаунт создан.');
  },
  async forgot({ email }) {
    await api('/auth/forgot-password', { method: 'POST', body: { email } });
    go('auth/reset');
    notify('Если аккаунт существует, код отправлен на почту.');
  },
  async reset(data) {
    await api('/auth/reset-password', { method: 'POST', body: data });
    clearSession();
    go('auth/login');
    notify('Пароль сохранён.');
  },
  async profile(data) {
    const previousEmail = state.user.email;
    state.user = await api('/me', { method: 'PUT', body: data });
    if (state.user.email !== previousEmail) {
      clearSession();
      go('auth/login');
      notify('Email обновлён. Войдите с новым адресом.');
      return;
    }
    await render();
    notify('Профиль сохранён.');
  },
  async application(data) {
    await api('/teacher/applications', { method: 'POST', body: { ...data, works: lines(data.works) } });
    await refresh('Заявка отправлена.');
  },
  async enroll({ courseId, flowId }) {
    const result = await api(`/courses/${encode(courseId)}/enroll` + query({ flowId }), { method: 'POST' });
    if (result.payment || result.enrollment.paymentId && result.enrollment.status === 'PENDING_REVIEW') {
      go(`payment/${result.payment?.id || result.enrollment.paymentId}/${result.enrollment.id}`);
      notify('Запись сохранена.');
    } else {
      go(`study/${result.enrollment.id}`);
      notify('Курс доступен в личном кабинете.');
    }
  },
  async 'take-test'(data) {
    const answers = Object.fromEntries(Object.entries(data)
      .filter(([key]) => key.startsWith('answer-')).map(([key, value]) => [key.slice(7), Number(value)]));
    const result = await api(`/tests/${encode(data.testId)}/submit`, {
      method: 'POST', body: { enrollmentId: data.enrollmentId, answers }
    });
    go(`study/${data.enrollmentId}`);
    notify(result.passed ? `Тест сдан: ${result.score}%.` : `Результат: ${result.score}%. Можно попробовать снова.`);
  },
  async 'save-course'(data) {
    const { id, title, description, category, price, duration, capacity } = data;
    const saved = await api(id ? `/courses/${encode(id)}` : '/courses', {
      method: id ? 'PUT' : 'POST',
      body: { title, description, category: category || null, price: Number(price), duration: Number(duration),
        capacity: capacity === '' ? null : Number(capacity) }
    });
    if (id) await refresh('Курс сохранён.');
    else {
      go(`teach/${saved.id}`);
      notify('Черновик создан.');
    }
  },
  async 'new-flow'({ courseId, ...body }) {
    await api(`/courses/${encode(courseId)}/flows`, { method: 'POST', body: { ...body, capacity: Number(body.capacity) } });
    await refresh('Поток добавлен.');
  },
  async 'new-module'({ courseId, title, sortOrder }) {
    await api(`/courses/${encode(courseId)}/modules`, { method: 'POST', body: { title, sortOrder: Number(sortOrder) } });
    await refresh('Модуль добавлен.');
  },
  async 'new-lesson'({ moduleId, title, sortOrder, materials }) {
    await api(`/modules/${encode(moduleId)}/lessons`, {
      method: 'POST', body: { title, sortOrder: Number(sortOrder), materials: lines(materials) }
    });
    await refresh('Урок добавлен.');
  },
  async 'new-test'({ courseId, title, passingScore }, form) {
    const questions = [...form.querySelectorAll('[data-question]')].map(element => ({
      text: element.querySelector('[name="text"]').value,
      options: lines(element.querySelector('[name="options"]').value),
      answer: Number(element.querySelector('[name="answer"]').value) - 1
    }));
    if (questions.some(item => item.options.length < 2 || item.answer >= item.options.length)) {
      throw new Error('В каждом вопросе должно быть хотя бы два варианта. Проверьте номер правильного ответа.');
    }
    await api(`/courses/${encode(courseId)}/tests`, {
      method: 'POST', body: { title, passingScore: Number(passingScore), questions }
    });
    await refresh('Тест сохранён.');
  },
  async attendance({ enrollmentId, lessonId, attended, grade }) {
    await api(`/enrollments/${encode(enrollmentId)}/lessons/${encode(lessonId)}/attendance`, {
      method: 'PUT', body: { attended: attended === '' ? null : attended === 'true', grade: grade === '' ? null : Number(grade) }
    });
    notify('Отметка сохранена.');
  },
  async 'reject-course'({ courseId, comment }) {
    await moderate(courseId, 'REJECTED', comment);
  },
  async 'review-application'({ id, comment }, form, submitter) {
    const decision = submitter?.value === 'reject' ? 'reject' : 'approve';
    if (decision === 'reject' && !comment.trim()) throw new Error('Укажите причину отклонения.');
    await api(`/admin/teacher/applications/${encode(id)}/${decision}` + query({ comment }), { method: 'POST' });
    await refresh('Решение по заявке сохранено.');
  },
  async 'review-payment'({ id, comment }, form, submitter) {
    const approved = submitter?.value !== 'reject';
    if (!approved && !comment.trim()) throw new Error('Укажите причину отклонения.');
    await api(`/admin/payments/${encode(id)}/review`, { method: 'POST', body: { approved, comment } });
    await refresh('Решение по оплате сохранено.');
  },
  async 'request-refund'({ id, reason }) {
    if (!reason.trim()) throw new Error('Укажите причину возврата.');
    await api(`/payments/${encode(id)}/refund-request`, { method: 'POST', body: { reason } });
    await refresh('Заявка на возврат отправлена администратору.');
  },
  async 'decline-refund'({ id, comment }) {
    if (!comment.trim()) throw new Error('Укажите причину отказа.');
    await api(`/admin/payments/${encode(id)}/refund-request/decline`, { method: 'POST', body: { comment } });
    await refresh('Запрос на возврат отклонён.');
  },
  async role({ id, role }) {
    await api(`/admin/users/${encode(id)}/role` + query({ newRole: role }), { method: 'PUT' });
    await refresh('Роль обновлена.');
  },
  async category({ name }) {
    if (!name.trim()) throw new Error('Укажите название категории.');
    await api(`/admin/categories/${encode(name.trim())}`, { method: 'PUT' });
    await refresh('Категория добавлена.');
  },
  async report({ report, courseId, status, from, to }) {
    const path = report === 'enrollments' ? '/reports/enrollments' : `/admin/reports/${report}`;
    const params = report === 'payments'
      ? { courseId, status, from: from && `${from}T00:00:00Z`, to: to && `${to}T23:59:59Z` }
      : { courseId, status, from, to };
    if (from && to && from > to) throw new Error('Начало периода не может быть позже окончания.');
    await download(path + query(params), `${report}.xlsx`);
  }
};

async function refresh(message) {
  await render();
  if (message) notify(message);
}

async function moderate(id, status, comment) {
  await api(`/courses/${encode(id)}/moderation`, { method: 'POST', body: { status, comment } });
  await refresh('Статус курса обновлён.');
}

const clickHandlers = {
  refresh: () => render(),
  logout() {
    clearSession();
    go('catalog');
    notify('Вы вышли из системы.');
  },
  'reset-filters'() {
    state.filters = {};
    return render();
  },
  async pay(id) {
    await api(`/payments/${encode(id)}/sandbox`, { method: 'POST' });
    await refresh('Тестовая оплата прошла. Покупка ожидает проверки.');
  },
  invoice: id => download(`/payments/${encode(id)}/invoice/document`, `invoice-${id}.pdf`),
  certificate: (id, number) => download(`/certificates/${encode(id)}`, `${number || 'certificate'}.pdf`),
  async lesson(id, enrollmentId) {
    await api(`/lessons/${encode(id)}/complete` + query({ enrollmentId }), { method: 'POST' });
    await refresh('Урок отмечен как пройденный.');
  },
  moderate: (id, status) => moderate(id, status),
  async 'hide-course'(id) {
    if (!confirm('Скрыть курс из каталога?')) return;
    await api(`/courses/${encode(id)}`, { method: 'DELETE' });
    await refresh('Курс скрыт.');
  },
  'add-question'(id, info, element) {
    const questions = element.form.querySelector('[data-questions]');
    if (questions.children.length >= 100) throw new Error('В тесте может быть не более 100 вопросов.');
    questions.insertAdjacentHTML('beforeend', question());
    questions.lastElementChild.querySelector('textarea').focus();
  },
  'remove-question'(id, info, element) {
    const block = element.closest('[data-question]');
    if (block.parentElement.children.length === 1) throw new Error('Оставьте хотя бы один вопрос.');
    block.remove();
  },
  async 'confirm-study'(id) {
    await api(`/enrollments/${encode(id)}/complete`, { method: 'POST' });
    await refresh('Результат подтверждён. Сертификат выдан.');
  },
  async 'sync-lms'(id) {
    await api(`/enrollments/${encode(id)}/lms/sync`, { method: 'POST' });
    await refresh('Данные из LMS получены.');
  },
  async refund(id) {
    if (!confirm('Подтвердить полный возврат оплаты?')) return;
    await api(`/admin/payments/${encode(id)}/refund`, { method: 'POST' });
    await refresh('Возврат оформлен.');
  },
  async 'user-status'(id, status) {
    if (status === 'BLOCKED' && !confirm('Заблокировать аккаунт пользователя?')) return;
    await api(`/admin/users/${encode(id)}/status` + query({ status }), { method: 'PUT' });
    await refresh('Статус пользователя обновлён.');
  },
  async 'add-course-category'(id, info, element) {
    const form = element.form;
    const editor = element.closest('[data-category-editor]');
    const input = form.elements.namedItem('newCategory');
    const select = form.elements.namedItem('category');
    const name = input.value.trim();
    if (!name) {
      input.focus();
      throw new Error('Укажите название категории.');
    }
    const category = await api(`/admin/categories/${encode(name)}`, { method: 'PUT' });
    const existing = [...select.options].some(option => option.value === category.name);
    if (!existing) select.add(new Option(category.name, category.name));
    select.value = category.name;
    input.value = '';
    editor.open = false;
    select.focus();
    notify('Категория добавлена и выбрана.');
  },
  async 'delete-category'(name) {
    if (!confirm(`Удалить категорию «${name}»?`)) return;
    await api(`/admin/categories/${encode(name)}`, { method: 'DELETE' });
    await refresh('Категория удалена.');
  },
  async 'audit-page'(page) {
    const block = document.querySelector('#journal');
    block.innerHTML = await journal(block.dataset.service, Number(page));
  }
};

async function perform(elements, task) {
  elements.forEach(element => { element.disabled = true; });
  try {
    await task();
  } catch (error) {
    notify(error.message, true);
  } finally {
    elements.forEach(element => { element.disabled = false; });
  }
}

document.addEventListener('submit', event => {
  const form = event.target;
  const handler = formHandlers[form.dataset.form];
  if (!handler) return;
  event.preventDefault();
  const data = Object.fromEntries(new FormData(form));
  perform([...form.querySelectorAll('button[type="submit"]')], () => handler(data, form, event.submitter));
});

document.addEventListener('click', event => {
  const element = event.target.closest('[data-action]');
  const handler = element && clickHandlers[element.dataset.action];
  if (!handler || element.disabled) return;
  perform([element], () => handler(element.dataset.id, element.dataset.info, element));
});

document.addEventListener('keydown', event => {
  if (event.key !== 'Enter' || event.isComposing || event.target.name !== 'newCategory') return;
  const editor = event.target.closest('[data-category-editor]');
  if (!editor) return;
  event.preventDefault();
  editor.querySelector('[data-action="add-course-category"]').click();
});

window.addEventListener('hashchange', () => {
  if (location.hash === '#main') return;
  window.scrollTo(0, 0);
  render({ focus: true });
});

if (state.token) {
  try {
    state.user = await api('/me');
  } catch (error) {
    if (error.status === 401 || error.status === 403) clearSession();
    else notify(error.message, true);
  }
}
await render();
