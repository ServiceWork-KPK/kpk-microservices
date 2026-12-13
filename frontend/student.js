import {
  action, api, back, button, date, empty, encode, esc, field, formats, hidden, label, link,
  money, optional, query, safeUrl, state, tabs, tag, title
} from './shared.js';

export function courseCard(course, destination, status = false) {
  return `<article class="card">
    <div class="course-label">${status ? tag(course.status) : course.category ? `<span class="tag">${esc(course.category)}</span>` : ''}</div>
    <h3>${esc(course.title)}</h3>
    <p class="muted">${esc(course.description || 'Посмотрите программу курса и доступные потоки.')}</p>
    <div class="meta"><span class="price">${esc(money(course.price))}</span><span>${esc(course.duration)} ч</span></div>
    <div class="actions">${link(status ? 'Управлять' : 'Открыть курс', destination)}</div>
  </article>`;
}

export async function catalog() {
  const [courses, categories] = await Promise.all([api('/courses' + query(state.filters)), api('/categories')]);
  const filtered = Object.values(state.filters).some(Boolean);
  return `<section class="hero"><div>
    <h1>Курсы повышения квалификации</h1>
    <p>Выберите программу, запишитесь на удобный поток и получите сертификат после обучения.</p>
    ${state.user ? link('Личный кабинет', 'account', '') : link('Создать аккаунт', 'auth/register', '')}
  </div></section>
  <section aria-labelledby="catalog-heading">
    <div class="heading-row"><h2 id="catalog-heading">Каталог</h2><span class="muted">${courses.length} в списке</span></div>
    <form class="filters panel" data-form="filters">
      ${field('Поиск', 'q', { type: 'search', value: state.filters.q, placeholder: 'Название курса' })}
      ${field('Категория', 'category', { value: state.filters.category, options: [['', 'Все'], ...categories.map(c => [c.name, c.name])] })}
      ${field('Формат', 'format', { value: state.filters.format, options: [['', 'Любой'], ...formats.map(x => [x, label(x)])] })}
      ${field('Цена до, ₽', 'maxPrice', { type: 'number', value: state.filters.maxPrice, attrs: 'min="0" step="0.01"' })}
      ${field('Начало с', 'startsFrom', { type: 'date', value: state.filters.startsFrom })}
      ${button('Найти')}
    </form>
    ${filtered ? `<div class="actions block">${action('Сбросить фильтры', 'reset-filters')}</div>` : ''}
    <div class="block">${courses.length ? `<div class="cards">${courses.map(c => courseCard(c, `course/${c.id}`)).join('')}</div>`
      : filtered ? empty('Курсы не найдены', 'Измените поисковый запрос или сбросьте фильтры.')
        : empty('Каталог пока пуст', 'Опубликованные программы появятся здесь.')}</div>
  </section>`;
}

export async function course(id) {
  const [item, flows, program] = await Promise.all([
    api(`/courses/${encode(id)}`), api(`/courses/${encode(id)}/flows`), optional(`/courses/${encode(id)}/program`)
  ]);
  const available = flows.filter(x => x.availableSeats > 0 && x.flow.endsOn >= new Date().toLocaleDateString('sv-SE'));
  const enrollment = item.status !== 'PUBLISHED' ? '<p class="muted">Запись откроется после публикации.</p>' : !state.user
    ? `<p>Войдите, чтобы записаться.</p>${link('Войти', `auth/login/course/${id}`, '')}`
    : state.user.role !== 'USER' ? '<p class="muted">Запись доступна слушателям.</p>'
    : flows.length && !available.length ? '<p class="muted">Свободных мест в открытых потоках нет.</p>'
    : `<form class="stack" data-form="enroll">${hidden('courseId', id)}
      ${available.length ? field('Выберите поток', 'flowId', { attrs: 'required', options: [['', 'Выберите из списка'],
        ...available.map(x => [x.flow.id, `${x.flow.title} · ${date(x.flow.startsOn)}`])] }) : ''}
      ${button('Записаться на курс')}</form>`;
  return `${back('К каталогу', 'catalog')}${title(item.title, item.description)}
    <div class="detail-grid">
      <div>
        <section class="panel block"><h2>Программа</h2>
          ${program?.length ? program.map(module => `<div class="module"><h3>${esc(module.title)}</h3>
            ${module.lessons.length ? `<ol>${module.lessons.map(l => `<li>${esc(l.title)}</li>`).join('')}</ol>` : '<p class="fine">Уроки пока отсутствуют.</p>'}</div>`).join('')
            : '<p class="muted">Программа пока не добавлена.</p>'}
        </section>
        <section class="panel block"><h2>Потоки</h2>
          ${flows.length ? flows.map(({ flow, availableSeats }) => `<div class="row"><strong>${esc(flow.title)}</strong>
            <div class="meta"><span>${date(flow.startsOn)} – ${date(flow.endsOn)}</span><span>${esc(label(flow.format))}</span><span>Свободных мест: ${esc(availableSeats)}</span></div></div>`).join('')
            : '<p>Запись открывается без выбора потока.</p>'}
        </section>
      </div>
      <aside class="panel"><h2>Запись на курс</h2>
        <p class="price">${esc(money(item.price))}</p><p class="muted">${esc(item.duration)} ч обучения${item.category ? ` · ${esc(item.category)}` : ''}</p>
        ${enrollment}
      </aside>
    </div>`;
}

export function auth(mode = 'login', redirect = []) {
  const routes = [['auth/login', 'Вход'], ['auth/register', 'Регистрация'], ['auth/forgot', 'Восстановление']];
  const selected = mode === 'reset' ? 'forgot' : mode;
  const returnTo = redirect.length ? hidden('returnTo', redirect.join('/')) : '';
  let content;
  if (mode === 'reset') {
    content = `<h1>Новый пароль</h1><form class="stack" data-form="reset">
      ${field('Код из письма', 'token', { attrs: 'required autocomplete="one-time-code"' })}
      ${field('Новый пароль', 'newPassword', { type: 'password', attrs: 'required minlength="8" autocomplete="new-password"' })}
      ${button('Сохранить пароль')}</form>`;
  } else if (mode === 'forgot') {
    content = `<h1>Восстановление доступа</h1><form class="stack" data-form="forgot">
      ${field('Email', 'email', { type: 'email', attrs: 'required autocomplete="email"' })}
      ${button('Запросить код')}${link('У меня есть код', 'auth/reset')}</form>`;
  } else {
    const register = mode === 'register';
    content = `<h1>${register ? 'Создать аккаунт' : 'Войти в учебный центр'}</h1>
      <form class="stack" data-form="${register ? 'register' : 'login'}">${returnTo}
        ${field('Email', 'email', { type: 'email', attrs: 'required autocomplete="username"' })}
        ${field('Пароль', 'password', { type: 'password', attrs: register
          ? 'required minlength="8" autocomplete="new-password"' : 'required autocomplete="current-password"' })}
        ${button(register ? 'Зарегистрироваться' : 'Войти')}
      </form>`;
  }
  return `<section class="panel auth-box">${tabs(routes, `auth/${selected}`)}${content}</section>`;
}

function enrollmentCard(item, refund) {
  const pending = ['PENDING_PAYMENT', 'PENDING_REVIEW'].includes(item.status);
  const refunded = refund?.paymentStatus === 'REFUNDED';
  const study = !refunded && ['ACTIVE', 'COMPLETED'].includes(item.status);
  const paymentId = item.paymentId || (pending ? item.id : null);
  return `<article class="row"><div class="heading-row"><h3>${esc(item.course.title)}</h3>${tag(refunded ? 'REFUNDED' : item.status)}</div>
    <p class="fine">Дата записи: ${date(item.createdAt)}</p>
    <div class="actions">
      ${study ? link('Перейти к урокам', `study/${item.id}`) : ''}
      ${paymentId ? link('Посмотреть оплату', `payment/${paymentId}/${item.id}`) : ''}
    </div>
    ${!refunded && refund?.refundRequestStatus ? `<p>${tag(refund.refundRequestStatus)}</p>` : ''}
    ${!refunded && refund?.refundDecisionComment ? `<p class="fine break">Причина отказа: ${esc(refund.refundDecisionComment)}</p>` : ''}
    ${refund?.refundAccessPending ? '<p class="fine">Закрытие доступа к курсу ещё обрабатывается.</p>' : ''}
    ${study && refund?.canRequest ? `<details class="block"><summary>Запросить возврат</summary>
      <form class="stack" data-form="request-refund">${hidden('id', paymentId)}
        ${field('Причина возврата', 'reason', { type: 'textarea', attrs: 'required maxlength="1000"' })}
        <p class="fine">Администратор рассмотрит заявку. При возврате доступ к курсу закроется.</p>
        <div class="actions">${button('Отправить заявку', 'secondary small')}</div>
      </form></details>` : ''}
  </article>`;
}

export async function account(view = 'overview') {
  if (!state.user) return auth('login', ['account']);
  const available = [['account/overview', 'Обзор'], ['account/profile', 'Профиль'], ['account/notifications', 'Уведомления']];
  if (state.user.role === 'USER') available.push(['account/application', 'Стать преподавателем']);
  let content;
  switch (view) {
    case 'profile':
      content = `<section class="panel auth-box"><h2>Профиль</h2><form class="stack" data-form="profile">
        ${field('Имя для сертификата', 'displayName', { value: state.user.displayName, attrs: 'maxlength="150" autocomplete="name"' })}
        ${field('Email', 'email', { type: 'email', value: state.user.email, attrs: 'required autocomplete="email"' })}
        <p class="fine">После смены email войдите снова.</p>${button('Сохранить')}</form></section>`;
      break;
    case 'application': {
      if (state.user.role !== 'USER') return title('Заявка на роль преподавателя') + empty('Действие недоступно', 'Заявку может подать слушатель.');
      const applications = await api('/teacher/applications/my');
      content = `<div class="columns"><section class="panel"><h2>Новая заявка</h2><form class="stack" data-form="application">
        ${field('Квалификация и опыт', 'qualification', { type: 'textarea', attrs: 'required' })}
        ${field('Ссылки на работы, по одной в строке', 'works', { type: 'textarea', attrs: 'required', placeholder: 'https://…' })}
        ${button('Отправить заявку')}</form></section>
        <section class="panel"><h2>История заявок</h2>${applications.length ? applications.map(item =>
          `<div class="row">${tag(item.status)}<p class="break">${esc(item.qualification)}</p>${item.comment ? `<p class="muted break">${esc(item.comment)}</p>` : ''}</div>`
        ).join('') : '<p class="muted">Заявок пока нет.</p>'}</section></div>`;
      break;
    }
    case 'notifications': {
      const items = await api('/me/notifications');
      content = `<section class="panel"><h2>Уведомления</h2>${items.length ? items.map(item =>
        `<div class="row"><p>${esc(item.message)}</p><p class="fine">${date(item.createdAt)}</p></div>`
      ).join('') : '<p class="muted">Новых уведомлений пока нет.</p>'}</section>`;
      break;
    }
    default: {
      const teaching = state.user.role === 'TEACHER';
      const isLearner = state.user.role === 'USER';
      const [enrollments, documents, courses] = await Promise.all([
        api('/me/enrollments'), api('/me/certificates'), teaching ? api('/me/courses') : null
      ]);
      const refunds = enrollments.some(item => item.paymentId) ? await optional('/payments/my/refunds') : null;
      const refundsByPayment = new Map((refunds || []).map(item => [item.paymentId, item]));
      const overview = teaching
        ? `<section class="panel block"><div class="heading-row"><h2>Курсы, которые я веду</h2>
          ${link('Управлять курсами', 'teach')}</div>
          ${courses.length ? courses.map(item => `<article class="row heading-row">
            <h3><a href="#teach/${encode(item.id)}">${esc(item.title)}</a></h3>${tag(item.status)}
          </article>`).join('') : '<p class="muted">У вас пока нет созданных курсов.</p>'}</section>`
        : state.user.role === 'ADMIN' ? `<div class="block actions">${link('Панель администратора', 'admin')}</div>` : '';
      const enrollmentsPanel = isLearner || enrollments.length
        ? `<section class="panel"><h2>${isLearner ? 'Мои курсы' : 'Мои записи на курсы'}</h2>
          ${enrollments.length ? enrollments.map(item => enrollmentCard(item, refundsByPayment.get(item.paymentId))).join('')
            : `<p class="muted">У вас пока нет записей на курсы.</p>${link('Перейти в каталог', 'catalog')}`}</section>` : '';
      const certificatesPanel = isLearner || documents.length
        ? `<section class="panel"><h2>Сертификаты</h2>${documents.length ? documents.map(item =>
          `<div class="row"><h3>${esc(item.courseTitle)}</h3><p class="fine">${date(item.issuedAt)}</p>
            ${action('Скачать PDF', 'certificate', item.id, item.number)}</div>`
        ).join('') : '<p class="muted">Сертификат появится после успешного завершения курса.</p>'}</section>` : '';
      content = overview + (enrollmentsPanel || certificatesPanel
        ? `<div class="columns block">${enrollmentsPanel}${certificatesPanel}</div>` : '');
    }
  }
  return `${title('Личный кабинет', `${state.user.displayName || state.user.email} · ${label(state.user.role)}`)}
    ${tabs(available, `account/${view}`)}${content}`;
}

export async function payment(id, enrollmentId) {
  if (!state.user) return auth('login', ['payment', id, enrollmentId].filter(Boolean));
  const item = await optional(`/payments/${encode(id)}`);
  if (!item) {
    const enrollments = await api('/me/enrollments');
    const pending = enrollments.find(entry => entry.id === enrollmentId);
    return `${back('К личному кабинету', 'account')}${title('Оплата курса')}
      <section class="panel"><p>Платёж ещё не создан.</p>
        ${pending ? link('Вернуться к записи на курс', `course/${pending.course.id}`) : link('Перейти в кабинет', 'account')}</section>`;
  }
  const checkout = safeUrl(item.paymentUrl);
  const sandbox = checkout && new URL(checkout).pathname === `/payments/${id}/sandbox`;
  const statusText = {
    PENDING: 'После оплаты администратор проверит покупку.',
    PENDING_REVIEW: 'Оплата получена. Материалы откроются после одобрения покупки.',
    APPROVED: 'Покупка одобрена. Можно перейти к обучению.',
    REJECTED: 'Администратор отклонил покупку.', REFUNDED: 'Возврат оформлен.',
    FAILED: 'Платёж не прошёл.'
  }[item.status];
  return `${back('К личному кабинету', 'account')}${title('Оплата курса')}
    <section class="panel auth-box"><div class="heading-row"><h2>${esc(money(item.amount))}</h2>${tag(item.status)}</div>
      <p>${esc(statusText)}</p>${item.reviewComment ? `<p class="muted break">${esc(item.reviewComment)}</p>` : ''}
      ${item.status !== 'REFUNDED' && item.refundRequestStatus ? `<p>${tag(item.refundRequestStatus)}</p>` : ''}
      ${item.status !== 'REFUNDED' && item.refundDecisionComment ? `<p class="fine break">Причина отказа: ${esc(item.refundDecisionComment)}</p>` : ''}
      ${item.refundAccessPending ? '<p class="fine">Закрытие доступа к курсу ещё обрабатывается.</p>' : ''}
      <div class="actions">
        ${item.status === 'PENDING' ? sandbox ? action('Провести тестовую оплату', 'pay', id, enrollmentId, '')
          : checkout ? `<a class="button" href="${esc(checkout)}" target="_blank" rel="noopener noreferrer">Открыть страницу оплаты</a>` : '' : ''}
        ${item.paidAt ? action('Скачать квитанцию', 'invoice', id) : ''}
        ${item.status === 'APPROVED' && enrollmentId ? link('К урокам', `study/${enrollmentId}`) : ''}
        ${action('Обновить статус', 'refresh')}
      </div></section>`;
}

export async function study(id) {
  if (!state.user) return auth('login', ['study', id]);
  const enrollments = await api('/me/enrollments');
  const item = enrollments.find(entry => entry.id === id);
  if (!item) return `${back('К личному кабинету', 'account')}${empty('Запись не найдена', 'Выберите курс в личном кабинете.')}`;
  if (!['ACTIVE', 'COMPLETED'].includes(item.status)) {
    return `${back('К личному кабинету', 'account')}${title(item.course.title)}${empty('Доступ ещё закрыт', label(item.status))}`;
  }
  const courseId = item.course.id;
  const [modules, progress] = await Promise.all([
    api(`/courses/${encode(courseId)}/materials?enrollmentId=${encode(id)}`), api(`/enrollments/${encode(id)}/progress`)
  ]);
  const entries = new Map(progress.lessons.map(entry => [entry.lessonId, entry]));
  const passed = progress.results.some(result => result.passed);
  const ready = progress.completed >= progress.total;
  const test = ready && !passed && item.status === 'ACTIVE'
    ? await optional(`/courses/${encode(courseId)}/tests?enrollmentId=${encode(id)}`) : null;
  const score = Math.max(...progress.results.map(result => result.score), 0);
  return `${back('Мои курсы', 'account')}${title(item.course.title)}
    <div class="detail-grid"><section class="panel"><h2>Уроки</h2>
      ${modules.length ? modules.map(module => `<div class="module"><h3>${esc(module.title)}</h3>
        ${module.lessons.map(lesson => {
          const entry = entries.get(lesson.id);
          const materials = (lesson.materials || []).map(value => [value, safeUrl(value)]);
          return `<div class="lesson"><div class="heading-row"><h4>${esc(lesson.title)}</h4>${entry?.completedAt ? tag('COMPLETED') : ''}</div>
            ${materials.length ? `<ul>${materials.map(([text, url]) => `<li>${url ? `<a href="${esc(url)}" target="_blank" rel="noopener noreferrer">${esc(text)}</a>` : esc(text)}</li>`).join('')}</ul>` : ''}
            ${entry?.grade != null ? `<p class="fine">Оценка: ${esc(entry.grade)} / 100</p>` : ''}
            ${!entry?.completedAt && item.status === 'ACTIVE' ? action('Отметить урок пройденным', 'lesson', lesson.id, id) : ''}</div>`;
        }).join('') || '<p class="fine">Уроков пока нет.</p>'}</div>`).join('') : '<p class="muted">Преподаватель ещё не добавил уроки.</p>'}
    </section>
    <aside><section class="panel block"><h2>Прогресс</h2><p>${progress.completed} из ${progress.total} уроков</p>
      <progress aria-label="Прогресс курса" max="${Math.max(progress.total, 1)}" value="${progress.completed}"></progress>${tag(item.status)}</section>
      <section class="panel block"><h2>Итоговый тест</h2>
        ${progress.results.length ? `<p>Лучший результат: <strong>${score}%</strong></p>` : ''}
        ${item.status === 'COMPLETED' ? link('Перейти к сертификатам', 'account')
          : passed ? '<p>Тест сдан. Преподаватель подтвердит итоговую оценку, после чего появится сертификат.</p>'
            : !ready ? '<p>Завершите все уроки, чтобы открыть тест.</p>'
              : test ? link('Начать тест', `test/${test.id}/${id}`, '') : '<p class="muted">Тест пока не добавлен.</p>'}
      </section>
    </aside></div>`;
}

export async function testPage(id, enrollmentId) {
  if (!state.user) return auth('login', ['test', id, enrollmentId]);
  const test = await api(`/tests/${encode(id)}?enrollmentId=${encode(enrollmentId)}`);
  return `${back('К урокам', `study/${enrollmentId}`)}${title(test.title, `Проходной балл: ${test.passingScore}%`)}
    <form class="panel stack" data-form="take-test">${hidden('testId', id)}${hidden('enrollmentId', enrollmentId)}
      ${test.questions.map((question, index) => `<fieldset class="stack"><legend>${index + 1}. ${esc(question.text)}</legend>
        ${question.options.map((value, i) => `<label class="choice"><input type="radio" name="answer-${esc(question.id)}" value="${i}" required> ${esc(value)}</label>`).join('')}
      </fieldset>`).join('')}
      <div class="actions">${button('Отправить ответы')}</div>
    </form>`;
}
