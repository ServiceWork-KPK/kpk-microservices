import {
  action, api, back, button, date, empty, encode, esc, field, formats, hidden, label, link,
  money, optional, query, safeUrl, state, tabs, tag, title
} from './shared.js';
import { auth, courseCard } from './student.js';

const roles = ['USER', 'TEACHER', 'ADMIN'];

function courseForm(item, categories) {
  const values = [...new Set([...(item?.category ? [item.category] : []), ...categories.map(c => c.name)])];
  return `<form class="stack" data-form="save-course">${item ? hidden('id', item.id) : ''}
    ${field('Название курса', 'title', { value: item?.title, attrs: 'required maxlength="500"' })}
    ${field('Описание', 'description', { type: 'textarea', value: item?.description, attrs: 'maxlength="8000"' })}
    ${field('Категория', 'category', { value: item?.category, options: [['', 'Без категории'], ...values.map(value => [value, value])] })}
    ${state.user.role === 'ADMIN' ? `<details data-category-editor${values.length ? '' : ' open'}>
      <summary>Добавить категорию</summary>
      <div class="stack">
        ${values.length ? '' : '<p class="fine">Справочник пока пуст. Добавьте, например, «ИТ», «Менеджмент» или «Языки».</p>'}
        ${field('Название категории', 'newCategory', { attrs: 'maxlength="255"' })}
        <div class="actions">${action('Добавить в справочник', 'add-course-category')}</div>
      </div>
    </details>` : values.length ? '' : '<p class="fine">Справочник пока пуст. Добавить категорию может администратор.</p>'}
    <div class="columns">
      ${field('Цена, ₽', 'price', { type: 'number', value: item?.price ?? 0, attrs: 'required min="0" max="9999999999.99" step="0.01"' })}
      ${field('Длительность, ч', 'duration', { type: 'number', value: item?.duration, attrs: 'required min="1" step="1"' })}
    </div>
    ${field('Лимит мест без потока', 'capacity', { type: 'number', value: item?.capacity, attrs: 'min="1" step="1"', placeholder: 'Без ограничения' })}
    <div class="actions">${button(item ? 'Сохранить курс' : 'Создать черновик')}</div>
  </form>`;
}

export async function teach(courseId, view = 'details') {
  if (!state.user) return auth('login', ['teach', courseId, view].filter(Boolean));
  if (!['TEACHER', 'ADMIN'].includes(state.user.role)) return empty('Действие недоступно', 'Управление курсами доступно преподавателю и администратору.');
  if (courseId === 'new') {
    return `${back('К моим курсам', 'teach')}${title('Создание курса')}<section class="panel">${courseForm(null, await api('/categories'))}</section>`;
  }
  if (!courseId) {
    const courses = await api('/me/courses');
    return `${title('Мои курсы', 'Создавайте программы, потоки и итоговые тесты.')}
      <div class="actions block">${link('Создать курс', 'teach/new', '')}${link('Отчёты', 'reports')}</div>
      <div class="block">${courses.length ? `<div class="cards">${courses.map(c => courseCard(c, `teach/${c.id}`, true)).join('')}</div>`
        : empty('Вы ещё не создали курс', 'Начните с черновика и добавьте структуру обучения.')}</div>`;
  }
  const id = encode(courseId);
  const item = await api(`/courses/${id}`);
  const root = `teach/${courseId}`;
  const links = [[`${root}/details`, 'Курс и потоки'], [`${root}/materials`, 'Уроки и тест'], [`${root}/students`, 'Слушатели']];
  let content;
  switch (view) {
    case 'materials':
      content = await materials(id, item);
      break;
    case 'students':
      content = await students(id);
      break;
    default: {
      const [flows, categories] = await Promise.all([api(`/courses/${id}/flows`), api('/categories')]);
      const submit = ['DRAFT', 'REJECTED', 'HIDDEN'].includes(item.status);
      content = `<div class="columns">
        <section class="panel"><div class="heading-row"><h2>Параметры курса</h2>${tag(item.status)}</div>
          ${item.moderationComment ? `<p class="fine break">Комментарий: ${esc(item.moderationComment)}</p>` : ''}
          ${courseForm(item, categories)}
          <div class="actions block">
            ${submit ? action('Отправить на модерацию', 'moderate', item.id, 'PENDING_MODERATION') : ''}
            ${item.status === 'PUBLISHED' ? link('Открыть в каталоге', `course/${item.id}`) : ''}
            ${!['DRAFT', 'HIDDEN'].includes(item.status) ? action('Скрыть курс', 'hide-course', item.id, '', 'danger small') : ''}
          </div>
        </section>
        <section class="panel"><h2>Потоки</h2>
          ${flows.length ? flows.map(({ flow, availableSeats }) => `<div class="row"><strong>${esc(flow.title)}</strong>
            <p class="fine">${date(flow.startsOn)} – ${date(flow.endsOn)} · ${esc(label(flow.format))} · мест: ${availableSeats} из ${flow.capacity}</p></div>`).join('')
            : '<p class="muted">Потоков пока нет.</p>'}
          <details class="block"><summary>Добавить поток</summary><form class="stack" data-form="new-flow">${hidden('courseId', item.id)}
            ${field('Название потока', 'title', { attrs: 'required maxlength="255"' })}
            <div class="columns">${field('Начало', 'startsOn', { type: 'date', attrs: 'required' })}
            ${field('Окончание', 'endsOn', { type: 'date', attrs: 'required' })}</div>
            ${field('Формат', 'format', { options: formats.map(key => [key, label(key)]) })}
            ${field('Число мест', 'capacity', { type: 'number', attrs: 'required min="1" step="1"' })}
            ${button('Добавить поток')}</form></details>
        </section>
      </div>`;
    }
  }
  return `${back('К моим курсам', 'teach')}${title(item.title)}${tabs(links, `${root}/${view}`)}${content}`;
}

export function question() {
  return `<fieldset class="stack" data-question><legend>Вопрос</legend>
    ${field('Текст вопроса', 'text', { type: 'textarea', attrs: 'required maxlength="2000"' })}
    ${field('Варианты ответа, по одному в строке', 'options', { type: 'textarea', attrs: 'required' })}
    ${field('Номер правильного варианта', 'answer', { type: 'number', value: 1, attrs: 'required min="1" step="1"' })}
    <div class="actions">${action('Убрать вопрос', 'remove-question', '', '', 'danger small')}</div>
  </fieldset>`;
}

async function materials(id, course) {
  const [modules, existingTest] = await Promise.all([api(`/courses/${id}/materials`), optional(`/courses/${id}/tests`)]);
  const canEdit = state.user.role === 'TEACHER' && state.user.id === course.teacherId;
  return `<div class="columns">
    <section class="panel"><h2>Модули и уроки</h2>
      ${modules.map(module => `<div class="row"><h3>${esc(module.title)}</h3>
        ${module.lessons.length ? `<ul>${module.lessons.map(lesson => `<li>${esc(lesson.title)}</li>`).join('')}</ul>` : '<p class="fine">Уроков пока нет.</p>'}
        ${canEdit ? `<details><summary>Добавить урок</summary>
          <form class="stack" data-form="new-lesson">${hidden('moduleId', module.id)}
            ${field('Название урока', 'title', { attrs: 'required maxlength="500"' })}
            ${field('Порядок', 'sortOrder', { type: 'number', value: module.lessons.length + 1, attrs: 'required min="0" step="1"' })}
            ${field('Ссылки на материалы, по одной в строке', 'materials', { type: 'textarea', placeholder: 'https://…' })}
            ${button('Сохранить урок')}
          </form></details>` : ''}</div>`).join('') || '<p class="muted">Модулей пока нет.</p>'}
      ${canEdit ? `<details class="block"><summary>Добавить модуль</summary><form class="stack" data-form="new-module">${hidden('courseId', course.id)}
        ${field('Название модуля', 'title', { attrs: 'required maxlength="500"' })}
        ${field('Порядок', 'sortOrder', { type: 'number', value: modules.length + 1, attrs: 'required min="0" step="1"' })}
        ${button('Сохранить модуль')}</form></details>` : '<p class="fine">Модули, уроки и тест добавляет преподаватель курса.</p>'}
    </section>
    <section class="panel"><h2>Итоговый тест</h2>
      ${existingTest ? `<h3>${esc(existingTest.title)}</h3><p>Проходной балл: ${existingTest.passingScore}%. Вопросов: ${existingTest.questions.length}.</p>
        <ol>${existingTest.questions.map(x => `<li>${esc(x.text)}</li>`).join('')}</ol>` : canEdit ?
        `<form class="stack" data-form="new-test">${hidden('courseId', course.id)}
          ${field('Название теста', 'title', { attrs: 'required maxlength="255"' })}
          ${field('Проходной балл, %', 'passingScore', { type: 'number', value: 70, attrs: 'required min="1" max="100" step="1"' })}
          <div class="stack" data-questions>${question()}</div>
          <div class="actions">${action('Добавить вопрос', 'add-question')}${button('Сохранить тест')}</div>
        </form>` : '<p class="muted">Итогового теста пока нет.</p>'}
    </section>
  </div>`;
}

async function students(id) {
  const [items, modules] = await Promise.all([api(`/courses/${id}/students`), api(`/courses/${id}/materials`)]);
  const lessons = modules.flatMap(module => module.lessons);
  const rows = await Promise.all(items.map(async item => {
    const progress = await api(`/enrollments/${encode(item.id)}/progress`);
    const entries = new Map(progress.lessons.map(entry => [entry.lessonId, entry]));
    const best = Math.max(...progress.results.map(result => result.score), 0);
    const passed = progress.results.some(result => result.passed);
    return `<article class="row"><div class="heading-row"><h3>${esc(item.studentName || item.userId)}</h3>${tag(item.status)}</div>
      <p class="meta">Уроки: ${progress.completed}/${progress.total} · Тест: ${progress.results.length ? `${best}%` : 'ещё не пройден'}</p>
      ${item.status === 'ACTIVE' ? `<div class="actions">
        ${passed ? action('Подтвердить результат и выдать сертификат', 'confirm-study', item.id, '', '') : ''}
        ${action('Синхронизировать с LMS', 'sync-lms', item.id)}
      </div>
      ${lessons.length ? `<details class="block"><summary>Посещаемость и оценки</summary>
        ${lessons.map(lesson => {
          const entry = entries.get(lesson.id);
          return `<div class="row"><h4>${esc(lesson.title)}</h4><form class="stack" data-form="attendance">
            ${hidden('enrollmentId', item.id)}${hidden('lessonId', lesson.id)}
            <div class="columns">
            ${field('Посещаемость', 'attended', { value: entry?.attended ?? '', options: [['', 'Не отмечено'], ['true', 'Присутствовал'], ['false', 'Отсутствовал']] })}
            ${field('Оценка из 100', 'grade', { type: 'number', value: entry?.grade, attrs: 'min="0" max="100" step="1"' })}</div>
            <div class="actions">${button('Сохранить отметку', 'secondary small')}</div></form></div>`;
        }).join('')}</details>` : ''}` : ''}
    </article>`;
  }));
  return `<section class="panel"><div class="heading-row"><h2>Слушатели</h2>${link('Отчёт по курсу', `reports/${id}`, 'secondary small')}</div>
    ${rows.length ? rows.join('') : '<p class="muted">На этот курс ещё никто не записался.</p>'}</section>`;
}

const adminLinks = [['courses', 'Курсы'], ['applications', 'Заявки'], ['payments', 'Платежи'], ['users', 'Пользователи'],
  ['categories', 'Категории'], ['audit', 'Журнал']].map(([key, text]) => [`admin/${key}`, text]);

export async function admin(view = 'courses', selection = '') {
  if (!state.user) return auth('login', ['admin', view, selection].filter(Boolean));
  if (state.user.role !== 'ADMIN') return empty('Действие недоступно', 'Этот раздел предназначен для администратора.');
  let content;
  switch (view) {
    case 'applications':
      content = await applications(selection);
      break;
    case 'payments':
      content = await payments(selection);
      break;
    case 'users':
      content = await users();
      break;
    case 'categories':
      content = await categories();
      break;
    case 'audit':
      content = await audit(selection || 'courses');
      break;
    default:
      content = await moderation(selection);
  }
  return `${title('Панель администратора')}${tabs([...adminLinks, ['reports', 'Отчёты']], `admin/${view}`)}${content}`;
}

async function moderation(selection) {
  const filters = [['', 'Все'], ...['PENDING_MODERATION', 'PUBLISHED', 'DRAFT', 'REJECTED', 'HIDDEN'].map(x => [x, label(x)])];
  const items = await api('/admin/courses' + query({ status: selection }));
  return `<section class="panel block"><div class="heading-row"><h2>Модерация курсов</h2>${link('Создать курс', 'teach/new', '')}</div>
    ${tabs(filters.map(([value, name]) => [`admin/courses${value ? `/${value}` : ''}`, name]), `admin/courses${selection ? `/${selection}` : ''}`)}
    ${items.map(item => `<article class="row"><div class="heading-row"><h3>${esc(item.title)}</h3>${tag(item.status)}</div>
      <div class="actions">${link('Открыть настройки', `teach/${item.id}`, 'secondary small')}
        ${item.status === 'PENDING_MODERATION' ? action('Опубликовать', 'moderate', item.id, 'PUBLISHED', 'small') : ''}
        ${item.status === 'PUBLISHED' ? link('Открыть в каталоге', `course/${item.id}`, 'secondary small') : ''}</div>
      ${item.status === 'PENDING_MODERATION' ? `<details class="block"><summary>Отклонить курс</summary>
        <form class="stack" data-form="reject-course">${hidden('courseId', item.id)}
          ${field('Причина отклонения', 'comment', { attrs: 'required maxlength="255"' })}
          <div class="actions">${button('Отклонить', 'danger small')}</div></form></details>` : ''}
    </article>`).join('') || '<p class="muted">По выбранному статусу курсов нет.</p>'}
  </section>`;
}

async function applications(selection) {
  const [items, users] = await Promise.all([api('/admin/teacher/applications'), api('/admin/users')]);
  const rolesByEmail = new Map(users.map(user => [user.email.toLowerCase(), user.role]));
  const hasTeacherRole = item => rolesByEmail.get(item.userEmail.toLowerCase()) === 'TEACHER';
  const showAll = selection === 'all';
  const visible = showAll ? items : items.filter(item => item.status === 'PENDING' && !hasTeacherRole(item));
  return `<section class="panel"><h2>Заявки преподавателей</h2>
    ${tabs([['admin/applications', 'Ожидают назначения роли'], ['admin/applications/all', 'Все заявки']],
      showAll ? 'admin/applications/all' : 'admin/applications')}
    ${visible.map(item => `<article class="row"><div class="heading-row"><h3>${esc(item.userEmail)}</h3>${tag(item.status)}</div>
      ${item.status === 'PENDING' && hasTeacherRole(item) ? '<p class="fine">Роль преподавателя уже назначена. Заявка ещё не рассмотрена.</p>' : ''}
      <p class="break">${esc(item.qualification)}</p>
      <ul>${item.works.map(value => {
        const url = safeUrl(value);
        return `<li class="break">${url ? `<a href="${esc(url)}" target="_blank" rel="noopener noreferrer">${esc(value)}</a>` : esc(value)}</li>`;
      }).join('')}</ul>
      ${item.comment ? `<p class="muted break">${esc(item.comment)}</p>` : ''}
      ${item.status === 'PENDING' ? `<form class="stack" data-form="review-application">${hidden('id', item.id)}
        ${field('Комментарий к решению', 'comment')}
        <div class="actions"><button class="button small" type="submit" value="approve">Одобрить</button>
          <button class="button danger small" type="submit" value="reject">Отклонить</button></div></form>` : ''}
    </article>`).join('') || `<p class="muted">${showAll ? 'Заявок пока нет.' : 'Нет заявок, ожидающих назначения роли.'}</p>`}</section>`;
}

async function payments(selection) {
  const filters = [['', 'Все'], ['refund-requests', 'Заявки на возврат'],
    ...['PENDING_REVIEW', 'PENDING', 'APPROVED', 'REJECTED', 'FAILED', 'REFUNDED'].map(x => [x, label(x)])];
  const filterTabs = tabs(filters.map(([value, name]) => [`admin/payments${value ? `/${value}` : ''}`, name]),
    `admin/payments${selection ? `/${selection}` : ''}`);
  if (selection === 'refund-requests') {
    return `<section class="panel"><h2>Платежи</h2>${filterTabs}${await refundRequests()}</section>`;
  }
  const items = await api('/admin/payments' + query({ status: selection }));
  return `<section class="panel"><h2>Платежи</h2>
    ${filterTabs}
    ${items.map(item => `<article class="row"><div class="heading-row"><h3>${esc(money(item.amount))}</h3>${tag(item.status)}</div>
      <p class="fine break">Платёж ${esc(item.id)} · ${date(item.createdAt)}</p>
      <div class="actions">${link('Открыть курс', `teach/${item.courseId}`, 'secondary small')}
        ${item.paidAt ? action('Скачать квитанцию', 'invoice', item.id) : ''}
        ${['PENDING_REVIEW', 'APPROVED', 'REJECTED'].includes(item.status) && item.paidAt ? action('Оформить полный возврат', 'refund', item.id, '', 'danger small') : ''}</div>
      ${item.reviewComment ? `<p class="muted break">${esc(item.reviewComment)}</p>` : ''}
      ${item.status === 'PENDING_REVIEW' ? `<form class="stack block" data-form="review-payment">${hidden('id', item.id)}
        ${field('Комментарий к покупке', 'comment', { attrs: 'maxlength="250"' })}
        <div class="actions"><button class="button small" type="submit" value="approve">Одобрить покупку</button>
          <button class="button danger small" type="submit" value="reject">Отклонить покупку</button></div></form>` : ''}
    </article>`).join('') || '<p class="muted">По выбранному статусу платежей нет.</p>'}
  </section>`;
}

async function refundRequests() {
  const [requests, users, courses] = await Promise.all([
    api('/admin/payments/refund-requests'), api('/admin/users'), api('/admin/courses')
  ]);
  const emails = new Map(users.map(item => [item.id, item.email]));
  const titles = new Map(courses.map(item => [item.id, item.title]));
  return requests.map(item => `<article class="row">
    <div class="heading-row"><h3><a href="#teach/${encode(item.courseId)}">${esc(titles.get(item.courseId) || 'Открыть курс')}</a></h3>
      ${tag(item.status === 'REFUNDED' ? 'REFUNDED' : item.refundRequestStatus)}</div>
    <p class="fine break">${esc(emails.get(item.userId) || item.userId)} · ${esc(money(item.amount))} · ${date(item.refundRequestedAt)}</p>
    <p class="break"><strong>Причина возврата</strong><br>${esc(item.refundReason)}</p>
    ${item.refundDecisionComment ? `<p class="fine break">Причина отказа: ${esc(item.refundDecisionComment)}</p>` : ''}
    ${item.refundAccessPending ? '<p class="fine">Закрытие доступа к курсу ещё обрабатывается.</p>' : ''}
    ${item.refundRequestStatus === 'REQUESTED' ? `
      <div class="actions">${action('Одобрить и оформить возврат', 'refund', item.id, '', 'small')}</div>
      <details class="block"><summary>Отклонить заявку</summary>
        <form class="stack" data-form="decline-refund">${hidden('id', item.id)}
          ${field('Причина отказа', 'comment', { type: 'textarea', attrs: 'required maxlength="1000"' })}
          <div class="actions">${button('Подтвердить отказ', 'danger small')}</div>
        </form></details>` : ''}
  </article>`).join('') || '<p class="muted">Заявок на возврат пока нет.</p>';
}

async function users() {
  const items = await api('/admin/users');
  return `<section class="panel"><h2>Пользователи</h2>
    ${items.map(item => `<article class="row"><div class="heading-row"><h3>${esc(item.email)}</h3>${tag(item.status)}</div>
      ${item.id !== state.user.id ? `<div class="actions">
        <form class="actions" data-form="role">${hidden('id', item.id)}
          ${field('Роль', 'role', { value: item.role, options: roles.map(key => [key, label(key)]) })}
          ${button('Сохранить роль', 'secondary small')}</form>
        ${action(item.status === 'ACTIVE' ? 'Заблокировать' : 'Разблокировать', 'user-status', item.id,
          item.status === 'ACTIVE' ? 'BLOCKED' : 'ACTIVE', item.status === 'ACTIVE' ? 'danger small' : 'secondary small')}
      </div>` : `<p class="muted">${esc(label(item.role))} · Ваш аккаунт</p>`}
    </article>`).join('')}
  </section>`;
}

async function categories() {
  const items = await api('/categories');
  return `<section class="panel"><h2>Категории курсов</h2><form class="stack" data-form="category">
    ${field('Название новой категории', 'name', { attrs: 'required maxlength="255"' })}
    <div class="actions">${button('Добавить категорию')}</div>
    </form><div class="block">${items.map(item => `<div class="row heading-row"><strong>${esc(item.name)}</strong>
      ${action('Удалить', 'delete-category', item.name, '', 'danger small')}</div>`).join('') || '<p class="muted">Категорий пока нет.</p>'}</div>
  </section>`;
}

async function audit(selection) {
  const ids = ['auth', 'courses', 'payments'];
  const service = ids.includes(selection) ? selection : 'courses';
  return `<section class="panel"><h2>Журнал действий</h2>
    ${tabs([['admin/audit/auth', 'Пользователи'], ['admin/audit/courses', 'Обучение'], ['admin/audit/payments', 'Оплата']], `admin/audit/${service}`)}
    <div class="stack" id="journal" data-service="${service}" data-page="0">${await journal(service, 0)}</div></section>`;
}

export async function journal(service, page) {
  const result = await api(`/${service}/admin/audit?page=${page}`);
  return result.content.length ? `<div class="table-wrap"><table><thead><tr><th scope="col">Дата</th>
    <th scope="col">Действие</th><th scope="col">Объект</th><th scope="col">Результат</th></tr></thead>
    <tbody>${result.content.map(entry => `<tr><td>${date(entry.occurredAt)}</td>
      <td>${esc(entry.action)}</td><td class="break">${esc(entry.subject)}</td><td>${esc(label(entry.outcome))}</td></tr>`).join('')}</tbody></table></div>
    <div class="actions">${page > 0 ? action('Предыдущая страница', 'audit-page', page - 1) : ''}
      ${page + 1 < result.totalPages ? action('Следующая страница', 'audit-page', page + 1) : ''}</div>`
    : '<p class="muted">Действий пока нет.</p>';
}

export async function reports(courseId = '') {
  if (!state.user) return auth('login', ['reports', courseId].filter(Boolean));
  if (!['TEACHER', 'ADMIN'].includes(state.user.role)) return empty('Действие недоступно', 'Отчёты доступны преподавателю и администратору.');
  const adminUser = state.user.role === 'ADMIN';
  const courses = await api(adminUser ? '/admin/courses' : '/me/courses');
  const courseOptions = [['', 'Все'], ...courses.map(item => [item.id, item.title])];
  const period = () => `<div class="columns">${field('Дата с', 'from', { type: 'date' })}${field('Дата по', 'to', { type: 'date' })}</div>`;
  const form = (heading, report, fields) => `<section class="panel"><h2>${heading}</h2><form class="stack" data-form="report">
    ${hidden('report', report)}${fields}${period()}<div class="actions">${button('Скачать Excel')}</div></form></section>`;
  return `${title('Выгрузки Excel')}<div class="columns">
    ${form('Записи и успеваемость', 'enrollments', field('Курс', 'courseId', { value: courseId, options: courseOptions }))}
    ${adminUser ? form('Заявки преподавателей', 'teacher-applications', field('Статус', 'status', { options: [['', 'Все'], ...['PENDING', 'APPROVED', 'REJECTED'].map(x => [x, label(x)])] })) : ''}
    ${adminUser ? form('Оплаты и возвраты', 'payments',
      field('Курс', 'courseId', { options: courseOptions }) + field('Статус', 'status', { options: [['', 'Все'],
        ...['PENDING', 'PENDING_REVIEW', 'APPROVED', 'REJECTED', 'FAILED', 'REFUNDED'].map(x => [x, label(x)])] })) : ''}
  </div>`;
}
