'use strict';

/**
 * Access token хранится только в памяти вкладки. Refresh token браузер получает
 * в HttpOnly/SameSite cookie.
 */
const state = {
    accessToken: null,
    user: null,
    customers: [],
    orders: {page: 0, size: 25, totalPages: 0, totalElements: 0, first: true, last: true, query: '', content: []},
    selectedOrderIds: new Set(),
    activeOrderForNotes: null,
    users: [],
    refreshPromise: null
};

const $ = (id) => document.getElementById(id);
const escapeHtml = (value) => String(value ?? '').replace(/[&<>'"]/g, ch => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', "'": '&#39;', '"': '&quot;'}[ch]));
const roles = () => new Set((state.user?.roles || []).map(String));
const isAdmin = () => roles().has('ADMIN');
const canEdit = () => roles().has('MANAGER') || isAdmin();

/** Коды ролей в API остаются английскими; в интерфейсе используются русские названия. */
function roleLabel(value) {
    return ({
        ADMIN: 'Администратор',
        MANAGER: 'Менеджер',
        VIEWER: 'Наблюдатель'
    })[value] || value;
}

/** Русские имена полей для ошибок Bean Validation. */
function fieldLabel(value) {
    return ({
        orderNumber: 'номер заказа',
        customerId: 'покупатель',
        orderDate: 'дата заказа',
        status: 'статус',
        totalPrice: 'сумма',
        deliveryType: 'способ доставки',
        comment: 'комментарий',
        paid: 'оплата',
        tags: 'теги',
        version: 'версия',
        name: 'имя',
        phone: 'телефон',
        email: 'email',
        displayName: 'имя',
        temporaryPassword: 'временный пароль',
        roles: 'роли',
        body: 'текст заметки'
    })[value] || value;
}

/** Приводит первую букву текста после двоеточия к нижнему регистру. */
function lowerFirst(value) {
    const text = String(value ?? '');
    return text ? text.charAt(0).toLocaleLowerCase('ru-RU') + text.slice(1) : text;
}

/** Нормализует сообщения вида «поле: Ошибка» в «поле: ошибка». */
function normalizeAfterColon(value) {
    return String(value ?? '').replace(/:\s*([А-ЯЁA-Z])/g,
        (_, letter) => `: ${letter.toLocaleLowerCase('ru-RU')}`);
}

/**
 * Приводит ввод телефона к формату +7-999-999-99-99.
 * Если пользователь вставляет 8XXXXXXXXXX или 7XXXXXXXXXX, код страны нормализуется к +7.
 */
function formatRussianPhone(value) {
    let digits = String(value ?? '').replace(/\D/g, '');

    if (digits.startsWith('8')) {
        digits = `7${digits.slice(1)}`;
    }

    if (digits.startsWith('7')) {
        digits = digits.slice(1);
    }

    digits = digits.slice(0, 10);

    let result = '+7-';
    if (!digits.length) return result;

    result += digits.slice(0, 3);
    if (digits.length > 3) result += `-${digits.slice(3, 6)}`;
    if (digits.length > 6) result += `-${digits.slice(6, 8)}`;
    if (digits.length > 8) result += `-${digits.slice(8, 10)}`;

    return result;
}

/**
 * Маска телефона: при фокусе подставляет +7-, разрешает только цифры и служебные клавиши,
 * дефисы добавляет автоматически, вставленный текст очищает от лишних знаков.
 */
function bindPhoneMask(input) {
    if (!input) return;

    input.addEventListener('focus', () => {
        if (!input.value) input.value = '+7-';
    });

    input.addEventListener('keydown', event => {
        const allowedKeys = new Set([
            'Backspace', 'Delete', 'ArrowLeft', 'ArrowRight',
            'Home', 'End', 'Tab', 'Enter'
        ]);

        if (event.ctrlKey || event.metaKey || allowedKeys.has(event.key) || /^\d$/.test(event.key)) {
            return;
        }

        event.preventDefault();
    });

    input.addEventListener('input', () => {
        input.value = formatRussianPhone(input.value);
    });

    input.addEventListener('blur', () => {
        if (input.value === '+7-') input.value = '';
    });
}

function toast(message, error = false) {
    const node = $('toast');
    node.textContent = message;
    node.className = `toast show${error ? ' error' : ''}`;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => node.className = 'toast', 3500);
}

/** Ошибки modal dialog выводятся внутри формы, а не через общий toast. */
function showFormError(form, message) {
    const box = form.querySelector('[data-form-error]');
    if (!box) {
        toast(message, true);
        return;
    }
    box.textContent = message;
    box.hidden = false;
}

/** Очищает локальное сообщение об ошибке перед новой отправкой формы. */
function clearFormError(form) {
    const box = form.querySelector('[data-form-error]');
    if (!box) return;
    box.textContent = '';
    box.hidden = true;
}

async function parseError(response) {
    try {
        const body = await response.json();
        const fields = body.validationErrors
            ? Object.entries(body.validationErrors)
                .map(([key, value]) => `${fieldLabel(key)}: ${lowerFirst(value)}`)
                .join('; ')
            : '';

        const message = `${body.message || response.statusText}${fields ? ` — ${fields}` : ''}${body.correlationId ? ` [${body.correlationId}]` : ''}`;
        return normalizeAfterColon(message);
    } catch (_) {
        return `${response.status} ${response.statusText}`;
    }
}

/**
 * Общая функция HTTP-вызова обрабатывает 401 и ограничивает повторный refresh.
 * Параллельные запросы используют один refreshPromise.
 */
async function api(path, options = {}, retry = true) {
    const headers = new Headers(options.headers || {});
    if (state.accessToken) headers.set('Authorization', `Bearer ${state.accessToken}`);
    if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
    const response = await fetch(`/api${path}`, {...options, headers, credentials: 'include'});
    if (response.status === 401 && retry) {
        const refreshed = await refreshAccessToken();
        if (refreshed) return api(path, options, false);
    }
    if (!response.ok) throw new Error(await parseError(response));
    if (response.status === 204) return null;
    const type = response.headers.get('content-type') || '';
    return type.includes('application/json') ? response.json() : response;
}

async function refreshAccessToken() {
    if (!state.refreshPromise) {
        state.refreshPromise = fetch('/api/auth/refresh', {
            method: 'POST', credentials: 'include', headers: {'Content-Type': 'application/json'}, body: '{}'
        }).then(async response => {
            if (!response.ok) return false;
            const result = await response.json();
            state.accessToken = result.accessToken;
            state.user = result.user;
            return true;
        }).finally(() => state.refreshPromise = null);
    }
    return state.refreshPromise;
}

async function boot() {
    bindEvents();
    if (await refreshAccessToken()) {
        await enterApplication();
    } else {
        showLogin();
    }
}

function showLogin() {
    $('app-view').hidden = true;
    $('login-view').hidden = false;
    state.accessToken = null;
    state.user = null;
}

async function enterApplication() {
    $('login-view').hidden = true;
    $('app-view').hidden = false;
    applyRoleVisibility();
    $('current-user').innerHTML = `<strong>${escapeHtml(state.user.displayName)}</strong><br>${escapeHtml(state.user.email)}<br>${escapeHtml(state.user.roles.map(roleLabel).join(', '))}`;

    if (state.user.passwordChangeRequired) {
        toast('Для продолжения необходимо сменить временный пароль', true);
        const changed = await openPasswordDialog(true);
        if (!changed) return;
    }

    /*
     * Ошибка загрузки аналитики или справочника не считается ошибкой входа.
     * Пользователь остаётся в приложении и получает отдельное уведомление.
     */
    try {
        await Promise.all([loadCustomers(), loadDashboard()]);
    } catch (error) {
        console.error('[Farmer Market] Initial data loading failed', error);
        toast(`Вход выполнен, но часть данных не загрузилась: ${error.message}`, true);
    }
}

function applyRoleVisibility() {
    document.querySelectorAll('.admin-only').forEach(node => node.hidden = !isAdmin());
    document.querySelectorAll('.editor-only').forEach(node => node.hidden = !canEdit());
}

function switchTab(name) {
    document.querySelectorAll('.tab').forEach(tab => tab.classList.toggle('active', tab.id === `tab-${name}`));
    document.querySelectorAll('.nav-item').forEach(button => button.classList.toggle('active', button.dataset.tab === name));
    const titles = {
        dashboard: ['Аналитика', 'Сводная картина по заказам'],
        orders: ['Заказы', 'Умный поиск, карточки, заметки и массовые операции'],
        customers: ['Покупатели', 'Справочник покупателей'],
        users: ['Пользователи', 'Роли, блокировка и временные пароли'],
        audit: ['Журнал аудита', 'История действий пользователей']
    };
    [$('page-title').textContent, $('page-subtitle').textContent] = titles[name];
    if (name === 'orders') loadOrders();
    if (name === 'customers') loadCustomers();
    if (name === 'users' && isAdmin()) loadUsers();
    if (name === 'audit' && isAdmin()) loadAudit();
    if (name === 'dashboard') loadDashboard();
}

async function loadDashboard() {
    try {
        const data = await api('/analytics/summary');
        const metrics = [
            ['Всего', data.total], ['Активные', data.active], ['В архиве', data.archived],
            ['Оплачены', data.paid], ['Средний чек', formatMoney(data.averageTotal)]
        ];
        $('metric-grid').innerHTML = metrics.map(([name, value]) => `<article class="metric card"><span class="muted">${name}</span><strong>${escapeHtml(value)}</strong></article>`).join('');
        renderBars('chart-customers', data.byCustomer, value => value);
        renderBars('chart-status', data.byStatus, statusLabel);
        renderBars('chart-priority', data.byPriority, priorityLabel);
    } catch (error) { toast(error.message, true); }
}

function renderBars(id, values, labelFn) {
    const max = Math.max(1, ...values.map(item => item.count));
    $(id).innerHTML = values.length
        ? values.map(item => `<div class="bar-row"><span>${escapeHtml(labelFn(item.name))}</span><progress value="${item.count}" max="${max}"></progress><strong>${item.count}</strong></div>`).join('')
        : '<p class="muted">Нет данных</p>';
}

async function loadCustomers() {
    try {
        state.customers = await api('/customers?activeOnly=false');
        renderCustomers();
    } catch (error) { toast(error.message, true); }
}

function renderCustomers() {
    const body = $('customers-body');
    if (!body) return;
    body.innerHTML = state.customers.map(customer => `<tr>
        <td><strong>${escapeHtml(customer.name)}</strong></td>
        <td>${escapeHtml(customer.phone)}</td>
        <td>${escapeHtml(customer.email)}</td>
        <td><span class="badge ${customer.active ? 'success' : ''}">${customer.active ? 'Да' : 'Нет'}</span></td>
        <td class="admin-only"><div class="actions"><button class="secondary" data-customer-edit="${customer.id}">Изменить</button><button class="secondary" data-customer-toggle="${customer.id}">${customer.active ? 'Отключить' : 'Включить'}</button></div></td>
    </tr>`).join('') || '<tr><td colspan="5" class="muted">Покупатели не найдены</td></tr>';
    applyRoleVisibility();
}

async function loadOrders(page = state.orders.page) {
    try {
        const q = encodeURIComponent(state.orders.query);
        const result = await api(`/orders?q=${q}&page=${page}&size=${state.orders.size}&sort=date,desc`);
        state.orders = {...state.orders, ...result};
        state.selectedOrderIds.clear();
        renderOrders();
    } catch (error) { toast(error.message, true); }
}

function renderOrders() {
    $('orders-body').innerHTML = state.orders.content.map(order => `<tr class="${order.archived ? 'archived' : ''}">
        <td class="editor-only"><input type="checkbox" data-order-select="${order.id}"></td>
        <td><strong>${escapeHtml(order.orderNumber)}</strong></td>
        <td>${escapeHtml(order.customerName)}<br><small class="muted">${escapeHtml(order.customerEmail)}</small></td>
        <td>${escapeHtml(order.orderDate || '—')}</td>
        <td>${escapeHtml(formatMoney(order.totalPrice))}</td>
        <td>${escapeHtml(statusLabel(order.status))}</td>
        <td>${order.paid ? '<span class="badge success">Да</span>' : '<span class="badge warning">Нет</span>'}</td>
        <td><span class="badge priority-${order.priority}">${escapeHtml(priorityLabel(order.priority))}</span></td>
        <td>${order.tags.map(tag => `<span class="badge">${escapeHtml(tag)}</span>`).join(' ') || '—'}</td>
        <td><div class="actions">
            <button class="secondary" data-order-view="${order.id}">Карточка</button>
            ${canEdit() ? `<button class="secondary" data-order-edit="${order.id}">Изменить</button><button class="secondary" data-order-notes="${order.id}">Заметки</button><button class="danger-outline" data-order-archive="${order.id}">${order.archived ? 'Восстановить' : 'В архив'}</button>` : ''}
            ${isAdmin() && order.archived ? `<button class="danger-outline" data-order-permanent="${order.id}">Удалить навсегда</button>` : ''}
        </div></td>
    </tr>`).join('') || '<tr><td colspan="10" class="muted">Заказы не найдены</td></tr>';
    $('orders-page').textContent = `Страница ${state.orders.page + 1} из ${Math.max(1, state.orders.totalPages)} · записей ${state.orders.totalElements}`;
    $('orders-prev').disabled = state.orders.first;
    $('orders-next').disabled = state.orders.last;
    $('select-all-orders').checked = false;
    applyRoleVisibility();
}

function orderForm(order = null, readOnly = false) {
    const customerOptions = ['<option value="">Выберите покупателя</option>', ...state.customers
        .filter(c => c.active || (order && c.id === order.customerId))
        .map(c => `<option value="${c.id}" ${order && c.id === order.customerId ? 'selected' : ''}>${escapeHtml(c.name)}${c.active ? '' : ' (отключён)'}</option>`)].join('');
    const dis = readOnly ? 'disabled' : '';
    return `<div class="dialog-head"><h3>${order ? (readOnly ? 'Карточка заказа' : 'Изменение заказа') : 'Новый заказ'}</h3><button type="button" data-close-dialog="entity-dialog" class="icon-button">×</button></div>
    <div class="form-grid">
      <label>Номер заказа<input name="orderNumber" required maxlength="50" value="${escapeHtml(order?.orderNumber || generateOrderNumber())}" ${dis}></label>
      <label>Покупатель<select name="customerId" required ${dis}>${customerOptions}</select></label>
      <label>Дата заказа<input name="orderDate" type="date" value="${order?.orderDate || todayIso()}" ${dis}></label>
      <label>Статус<select name="status" ${dis}>${statusOptions(order?.status || 'CREATED')}</select></label>
      <label>Сумма, ₽<input name="totalPrice" type="number" min="0.01" max="1000000" step="0.01" inputmode="decimal" required value="${order?.totalPrice ?? ''}" ${dis}></label>
      <label>Доставка<select name="deliveryType" ${dis}>${deliveryOptions(order?.deliveryType || 'PICKUP')}</select></label>
      <label class="span-2">Комментарий<input name="comment" maxlength="255" value="${escapeHtml(order?.comment || '')}" ${dis}></label>
      <label class="inline"><input name="paid" type="checkbox" ${order?.paid ? 'checked' : ''} ${dis}> Оплачен</label>
      <label class="span-2">Теги через запятую<input name="tags" maxlength="1000" value="${escapeHtml((order?.tags || []).join(', '))}" ${dis}></label>
    </div>
    ${order ? `<p class="muted">Приоритет рассчитывается на сервере: <strong>${escapeHtml(priorityLabel(order.priority))}</strong></p>` : ''}
    ${readOnly ? '' : '<div class="form-message error" data-form-error hidden></div><button class="primary" type="submit">Сохранить</button>'}`;
}

async function openOrder(id = null, readOnly = false) {
    const order = id ? await api(`/orders/${id}`) : null;
    const form = $('entity-form');
    form.innerHTML = orderForm(order, readOnly);

    form.onsubmit = readOnly ? null : async event => {
        event.preventDefault();
        clearFormError(form);

        /*
         * reportValidity() запускает нативную browser-валидацию до похода в backend.
         * Так пользователь сразу видит проблему в конкретном поле.
         */
        if (!form.reportValidity()) return;

        const data = new FormData(form);
        const payload = {
            orderNumber: data.get('orderNumber'),
            customerId: data.get('customerId'),
            orderDate: empty(data.get('orderDate')),
            status: data.get('status'),
            totalPrice: Number(data.get('totalPrice')),
            deliveryType: data.get('deliveryType'),
            comment: empty(data.get('comment')),
            paid: data.get('paid') === 'on',
            tags: String(data.get('tags') || '').split(',').map(v => v.trim()).filter(Boolean),
            version: order?.version ?? null
        };
        try {
            await api(id ? `/orders/${id}` : '/orders', {method: id ? 'PUT' : 'POST', body: JSON.stringify(payload)});
            $('entity-dialog').close();
            toast('Заказ сохранён');
            await Promise.all([loadOrders(), loadDashboard()]);
        } catch (error) {
            showFormError(form, error.message);
        }
    };
    $('entity-dialog').showModal();
}

async function archiveOrder(id) {
    const order = state.orders.content.find(item => item.id === id);
    const action = order?.archived ? 'восстановить' : 'переместить в архив';
    if (!confirm(`Действительно ${action} заказ ${order?.orderNumber || ''}?`)) return;
    try {
        await api(`/orders/${id}${order?.archived ? '/restore' : ''}`, {method: order?.archived ? 'POST' : 'DELETE'});
        toast('Операция выполнена');
        await Promise.all([loadOrders(), loadDashboard()]);
    } catch (error) { toast(error.message, true); }
}

async function permanentDeleteOrder(id) {
    const order = state.orders.content.find(item => item.id === id);
    if (!confirm(`Удалить заказ ${order?.orderNumber || ''} безвозвратно? Операция необратима.`)) return;
    try {
        await api(`/orders/${id}/permanent`, {method: 'DELETE', headers: {'X-Confirm-Delete': 'PERMANENTLY_DELETE'}});
        toast('Заказ удалён безвозвратно');
        await Promise.all([loadOrders(), loadDashboard()]);
    } catch (error) { toast(error.message, true); }
}

async function openNotes(orderId) {
    state.activeOrderForNotes = orderId;
    await renderNotes();
    $('notes-dialog').showModal();
}

async function renderNotes() {
    try {
        const list = await api(`/orders/${state.activeOrderForNotes}/notes`);
        $('notes-list').innerHTML = list.map(note => `<article class="note"><div class="note-meta"><span>${escapeHtml(note.authorName)} · ${formatDate(note.createdAt)}</span><span>${note.pinned ? '📌' : ''}</span></div><p>${escapeHtml(note.body).replace(/\n/g, '<br>')}</p><div class="actions"><button class="danger-outline" data-note-delete="${note.id}">Удалить</button></div></article>`).join('') || '<p class="muted">Заметок пока нет</p>';
    } catch (error) { toast(error.message, true); }
}

async function bulkAction() {
    if (!state.selectedOrderIds.size) return toast('Выберите хотя бы один заказ', true);
    const action = prompt('Действие: ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG', 'ARCHIVE');
    if (!action) return;
    const payload = {ids: [...state.selectedOrderIds], action: action.trim().toUpperCase(), status: null, tag: null};
    if (payload.action === 'SET_STATUS') payload.status = prompt('Статус: CREATED, CONFIRMED, PROCESSING, COMPLETED, CANCELLED', 'CONFIRMED');
    if (payload.action === 'ADD_TAG' || payload.action === 'REMOVE_TAG') payload.tag = prompt('Тег');
    try {
        const result = await api('/orders/bulk', {method: 'POST', body: JSON.stringify(payload)});
        const failures = result.failures.map(failure => failure.message).join('; ');
        toast(`Успешно: ${result.succeeded} из ${result.requested}${failures ? `. Ошибки: ${failures}` : ''}`, result.failures.length > 0);
        await Promise.all([loadOrders(), loadDashboard()]);
    } catch (error) { toast(error.message, true); }
}

async function exportCsv() {
    try {
        const response = await api(`/orders/export?q=${encodeURIComponent(state.orders.query)}`);
        const blob = await response.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `orders-${todayIso()}.csv`;
        link.click();
        URL.revokeObjectURL(url);
    } catch (error) { toast(error.message, true); }
}

function customerForm(customer = null) {
    return `<div class="dialog-head"><h3>${customer ? 'Изменение' : 'Новый'} покупатель</h3><button type="button" data-close-dialog="entity-dialog" class="icon-button">×</button></div>
    <label>Имя<input name="name" required maxlength="100" value="${escapeHtml(customer?.name || '')}"></label>
    <label>Телефон<input name="phone" type="tel" inputmode="numeric" autocomplete="tel" maxlength="16" pattern="\\+7-[0-9]{3}-[0-9]{3}-[0-9]{2}-[0-9]{2}" title="Формат: +7-999-999-99-99" placeholder="+7-999-999-99-99" required value="${escapeHtml(customer?.phone ? formatRussianPhone(customer.phone) : '')}"></label>
    <label>Email<input name="email" type="email" required maxlength="100" value="${escapeHtml(customer?.email || '')}"></label>
    ${customer ? `<label class="inline"><input name="active" type="checkbox" ${customer.active ? 'checked' : ''}> Активен</label>` : ''}
    <div class="form-message error" data-form-error hidden></div>
    <button class="primary" type="submit">Сохранить</button>`;
}

async function openCustomer(id = null) {
    const customer = id ? state.customers.find(item => item.id === id) : null;
    const form = $('entity-form');
    form.innerHTML = customerForm(customer);
    bindPhoneMask(form.elements.phone);
    form.onsubmit = async event => {
        event.preventDefault();
        clearFormError(form);
        if (!form.reportValidity()) return;
        const data = new FormData(form);
        const payload = {
            name: data.get('name'),
            phone: data.get('phone'),
            email: data.get('email'),
            active: customer ? data.get('active') === 'on' : null,
            version: customer?.version ?? null
        };
        try {
            await api(id ? `/customers/${id}` : '/customers', {method: id ? 'PUT' : 'POST', body: JSON.stringify(payload)});
            $('entity-dialog').close();
            toast('Покупатель сохранён');
            await loadCustomers();
        } catch (error) { showFormError(form, error.message); }
    };
    $('entity-dialog').showModal();
}

async function toggleCustomer(id) {
    const customer = state.customers.find(item => item.id === id);
    try {
        await api(`/customers/${id}/active?active=${!customer.active}&version=${customer.version}`, {method: 'PATCH'});
        await loadCustomers();
    } catch (error) { toast(error.message, true); }
}

async function loadUsers() {
    try {
        const page = await api('/admin/users?page=0&size=100&sort=email,asc');
        state.users = page.content;
        $('users-body').innerHTML = page.content.map(user => `<tr><td>${escapeHtml(user.email)}</td><td>${escapeHtml(user.displayName)}</td><td>${user.roles.map(r => `<span class="badge">${escapeHtml(roleLabel(r))}</span>`).join(' ')}</td><td>${user.enabled ? 'Да' : 'Нет'}</td><td>${user.passwordChangeRequired ? 'Да' : 'Нет'}</td><td><div class="actions"><button class="secondary" data-user-edit="${user.id}">Изменить</button><button class="secondary" data-user-reset="${user.id}">Сбросить пароль</button></div></td></tr>`).join('');
    } catch (error) { toast(error.message, true); }
}

function userForm(user = null) {
    const checked = role => user?.roles.includes(role) || (!user && role === 'VIEWER');
    return `<div class="dialog-head"><h3>${user ? 'Изменение' : 'Новый'} пользователь</h3><button type="button" data-close-dialog="entity-dialog" class="icon-button">×</button></div>
    <label>Email<input name="email" type="email" required maxlength="254" value="${escapeHtml(user?.email || '')}"></label>
    <label>Отображаемое имя<input name="displayName" required maxlength="160" value="${escapeHtml(user?.displayName || '')}"></label>
    ${user ? '' : '<label>Временный пароль<input name="temporaryPassword" type="password" required minlength="12" maxlength="128"></label>'}
    <fieldset><legend>Роли</legend>${['VIEWER', 'MANAGER', 'ADMIN'].map(r => `<label class="inline"><input type="checkbox" name="roles" value="${r}" ${checked(r) ? 'checked' : ''}> ${escapeHtml(roleLabel(r))}</label>`).join('')}</fieldset>
    ${user ? `<label class="inline"><input type="checkbox" name="enabled" ${user.enabled ? 'checked' : ''}> Активен</label>` : ''}
    <div class="form-message error" data-form-error hidden></div>
    <button class="primary" type="submit">Сохранить</button>`;
}

async function openUser(id = null) {
    const user = id ? state.users.find(item => item.id === id) : null;
    const form = $('entity-form');
    form.innerHTML = userForm(user);
    form.onsubmit = async event => {
        event.preventDefault();
        clearFormError(form);
        if (!form.reportValidity()) return;
        const data = new FormData(form);
        const payload = {
            email: data.get('email'),
            displayName: data.get('displayName'),
            roles: data.getAll('roles'),
            ...(user ? {enabled: data.get('enabled') === 'on', version: user.version} : {temporaryPassword: data.get('temporaryPassword')})
        };
        try {
            await api(id ? `/admin/users/${id}` : '/admin/users', {method: id ? 'PUT' : 'POST', body: JSON.stringify(payload)});
            $('entity-dialog').close();
            toast('Пользователь сохранён');
            await loadUsers();
        } catch (error) { showFormError(form, error.message); }
    };
    $('entity-dialog').showModal();
}

async function resetUserPassword(id) {
    const password = prompt('Новый временный пароль (не менее 12 символов, регистры, цифра и спецсимвол)');
    if (!password) return;
    try {
        await api(`/admin/users/${id}/reset-password`, {method: 'POST', body: JSON.stringify({temporaryPassword: password})});
        toast('Пароль сброшен');
        await loadUsers();
    } catch (error) { toast(error.message, true); }
}

async function loadAudit() {
    try {
        const q = encodeURIComponent($('audit-search').value.trim());
        const page = await api(`/admin/audit?q=${q}&page=0&size=100&sort=occurred,desc`);
        $('audit-body').innerHTML = page.content.map(item => `<tr><td>${formatDate(item.occurredAt)}</td><td>${escapeHtml(item.actorEmail || 'system')}</td><td>${escapeHtml(item.eventType)}</td><td>${escapeHtml(item.entityType || '—')}</td><td>${escapeHtml(item.summary)}</td><td><code>${escapeHtml(item.correlationId || '—')}</code></td></tr>`).join('');
    } catch (error) { toast(error.message, true); }
}

function openPasswordDialog(required = false) {
    return new Promise(resolve => {
        const dialog = $('entity-dialog');
        const form = $('entity-form');

        const currentPasswordField = required
            ? ''
            : '<label>Текущий пароль<input name="current" type="password" required maxlength="128" autocomplete="current-password"></label>';

        form.innerHTML = `<div class="dialog-head"><h3>${required ? 'Установка постоянного пароля' : 'Смена пароля'}</h3>${required ? '' : '<button type="button" data-close-dialog="entity-dialog" class="icon-button">×</button>'}</div>
            ${currentPasswordField}
            <label>Новый пароль<input name="next" type="password" required minlength="12" maxlength="128" autocomplete="new-password"></label>
            <label>Повторите новый пароль<input name="confirm" type="password" required minlength="12" maxlength="128" autocomplete="new-password"></label>
            <p class="muted">Минимум 12 символов: верхний/нижний регистр, цифра и специальный символ.</p>
            <div class="form-message error" data-form-error hidden></div>
            <button class="primary" type="submit">${required ? 'Установить пароль' : 'Изменить'}</button>`;

        let completed = false;

        const onClose = () => {
            dialog.removeEventListener('close', onClose);
            if (!completed) resolve(false);
        };
        dialog.addEventListener('close', onClose);

        form.onsubmit = async event => {
            event.preventDefault();
            clearFormError(form);

            const data = new FormData(form);
            const next = String(data.get('next') || '');
            const confirm = String(data.get('confirm') || '');

            if (next !== confirm) {
                showFormError(form, 'Новые пароли не совпадают');
                return;
            }

            try {
                if (required) {
                    await api('/auth/change-initial-password', {
                        method: 'POST',
                        body: JSON.stringify({newPassword: next})
                    });

                    /*
                     * Access JWT был выпущен до смены пароля и ещё содержит
                     * passwordChangeRequired=true. Refresh-cookie ротируется, после чего
                     * клиент получает новый access JWT с актуальным значением из БД.
                     */
                    const refreshed = await refreshAccessToken();
                    if (!refreshed) {
                        completed = true;
                        dialog.close();
                        showLogin();
                        toast('Пароль изменён, но сессию не удалось обновить. Войдите новым паролем.', true);
                        resolve(false);
                        return;
                    }

                    state.user.passwordChangeRequired = false;
                    completed = true;
                    dialog.close();
                    toast('Постоянный пароль установлен');
                    resolve(true);
                    return;
                }

                await api('/auth/change-password', {
                    method: 'POST',
                    body: JSON.stringify({
                        currentPassword: data.get('current'),
                        newPassword: next
                    })
                });

                completed = true;
                dialog.close();
                toast('Пароль изменён. Выполните вход заново.');
                resolve(true);
                await logout();
            } catch (error) {
                showFormError(form, error.message);
            }
        };

        dialog.showModal();
    });
}

async function logout() {
    try { await fetch('/api/auth/logout', {method: 'POST', credentials: 'include', headers: {'Content-Type': 'application/json'}, body: '{}'}); } catch (_) {}
    showLogin();
}

function bindEvents() {
    $('login-form').addEventListener('submit', async event => {
        event.preventDefault();

        const form = $('login-form');
        const button = form.querySelector('button[type="submit"]');
        const errorNode = $('login-error');

        errorNode.hidden = true;
        button.disabled = true;
        const originalCaption = button.textContent;
        button.textContent = 'Входим…';

        try {
            const response = await fetch('/api/auth/login', {
                method: 'POST',
                credentials: 'include',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({
                    email: $('login-email').value,
                    password: $('login-password').value,
                    clientType: 'WEB'
                })
            });

            if (!response.ok) {
                throw new Error(await parseError(response));
            }

            const result = await response.json();
            state.accessToken = result.accessToken;
            state.user = result.user;
            $('login-password').value = '';

            await enterApplication();
        } catch (error) {
            /*
             * Если ошибка возникает после успешного HTTP login, экран входа снова
             * открывается и сообщение выводится в видимой форме.
             */
            console.error('[Farmer Market] Login flow failed', error);
            showLogin();
            errorNode.textContent = error.message || 'Не удалось выполнить вход';
            errorNode.hidden = false;
        } finally {
            button.disabled = false;
            button.textContent = originalCaption;
        }
    });

    $('navigation').addEventListener('click', event => {
        const button = event.target.closest('[data-tab]');
        if (button && !button.hidden) switchTab(button.dataset.tab);
    });
    $('logout').addEventListener('click', logout);
    $('change-password').addEventListener('click', () => openPasswordDialog(false));

    $('search-orders').addEventListener('click', () => {
        state.orders.query = $('order-search').value.trim();
        state.orders.page = 0;
        loadOrders(0);
    });
    $('order-search').addEventListener('keydown', event => {
        if (event.key === 'Enter') $('search-orders').click();
    });
    $('orders-prev').addEventListener('click', () => loadOrders(state.orders.page - 1));
    $('orders-next').addEventListener('click', () => loadOrders(state.orders.page + 1));
    $('add-order').addEventListener('click', () => openOrder());
    $('bulk-action').addEventListener('click', bulkAction);
    $('export-csv').addEventListener('click', exportCsv);
    $('import-csv').addEventListener('click', () => {
        $('csv-result').textContent = '';
        $('csv-apply').disabled = true;
        $('csv-dialog').showModal();
    });

    $('add-customer').addEventListener('click', () => openCustomer());
    $('add-user').addEventListener('click', () => openUser());
    $('search-audit').addEventListener('click', loadAudit);

    $('orders-body').addEventListener('click', handleOrderTableClick);
    $('orders-body').addEventListener('change', event => {
        const checkbox = event.target.closest('[data-order-select]');
        if (!checkbox) return;
        checkbox.checked
            ? state.selectedOrderIds.add(checkbox.dataset.orderSelect)
            : state.selectedOrderIds.delete(checkbox.dataset.orderSelect);
    });
    $('select-all-orders').addEventListener('change', event => {
        document.querySelectorAll('[data-order-select]').forEach(checkbox => {
            checkbox.checked = event.target.checked;
            event.target.checked
                ? state.selectedOrderIds.add(checkbox.dataset.orderSelect)
                : state.selectedOrderIds.delete(checkbox.dataset.orderSelect);
        });
    });

    $('customers-body').addEventListener('click', event => {
        const edit = event.target.closest('[data-customer-edit]');
        const toggle = event.target.closest('[data-customer-toggle]');
        if (edit) openCustomer(edit.dataset.customerEdit);
        if (toggle) toggleCustomer(toggle.dataset.customerToggle);
    });
    $('users-body').addEventListener('click', event => {
        const edit = event.target.closest('[data-user-edit]');
        const reset = event.target.closest('[data-user-reset]');
        if (edit) openUser(edit.dataset.userEdit);
        if (reset) resetUserPassword(reset.dataset.userReset);
    });

    $('note-form').addEventListener('submit', async event => {
        event.preventDefault();
        try {
            await api(`/orders/${state.activeOrderForNotes}/notes`, {
                method: 'POST',
                body: JSON.stringify({body: $('note-body').value, pinned: $('note-pinned').checked, version: null})
            });
            $('note-body').value = '';
            $('note-pinned').checked = false;
            await renderNotes();
        } catch (error) { toast(error.message, true); }
    });
    $('notes-list').addEventListener('click', async event => {
        const button = event.target.closest('[data-note-delete]');
        if (!button || !confirm('Удалить заметку?')) return;
        try {
            await api(`/orders/${state.activeOrderForNotes}/notes/${button.dataset.noteDelete}`, {method: 'DELETE'});
            await renderNotes();
        } catch (error) { toast(error.message, true); }
    });

    $('csv-preview').addEventListener('click', () => runCsv(false));
    $('csv-apply').addEventListener('click', () => runCsv(true));

    document.body.addEventListener('click', event => {
        const close = event.target.closest('[data-close-dialog]');
        if (close) $(close.dataset.closeDialog).close();
    });
}

function handleOrderTableClick(event) {
    const view = event.target.closest('[data-order-view]');
    const edit = event.target.closest('[data-order-edit]');
    const notes = event.target.closest('[data-order-notes]');
    const archive = event.target.closest('[data-order-archive]');
    const permanent = event.target.closest('[data-order-permanent]');
    if (view) openOrder(view.dataset.orderView, true);
    if (edit) openOrder(edit.dataset.orderEdit, false);
    if (notes) openNotes(notes.dataset.orderNotes);
    if (archive) archiveOrder(archive.dataset.orderArchive);
    if (permanent) permanentDeleteOrder(permanent.dataset.orderPermanent);
}

async function runCsv(apply) {
    const file = $('csv-file').files[0];
    if (!file) return toast('Выберите CSV-файл', true);
    const form = new FormData();
    form.append('file', file);
    try {
        const result = await api(`/orders/import/${apply ? 'apply' : 'preview'}?mode=${$('csv-mode').value}`, {method: 'POST', body: form});
        $('csv-result').textContent = JSON.stringify(result, null, 2);
        $('csv-apply').disabled = apply ? true : result.invalidRows > 0 || result.validRows === 0;
        if (apply) {
            toast('Импорт завершён');
            await Promise.all([loadOrders(), loadDashboard()]);
        }
    } catch (error) {
        toast(error.message, true);
        $('csv-result').textContent = error.message;
    }
}

function statusOptions(selected = 'CREATED') {
    return ['CREATED', 'CONFIRMED', 'PROCESSING', 'COMPLETED', 'CANCELLED']
        .map(v => `<option value="${v}" ${v === selected ? 'selected' : ''}>${statusLabel(v)}</option>`).join('');
}

function deliveryOptions(selected = 'PICKUP') {
    return ['PICKUP', 'COURIER', 'POST']
        .map(v => `<option value="${v}" ${v === selected ? 'selected' : ''}>${deliveryLabel(v)}</option>`).join('');
}

function statusLabel(value) {
    return ({CREATED: 'Создан', CONFIRMED: 'Подтверждён', PROCESSING: 'В обработке', COMPLETED: 'Завершён', CANCELLED: 'Отменён'})[value] || value;
}

function priorityLabel(value) {
    return ({NOT_APPLICABLE: 'Не применяется', LOW: 'Низкий', NORMAL: 'Обычный', HIGH: 'Высокий', URGENT: 'Срочный'})[value] || value;
}

function deliveryLabel(value) {
    return ({PICKUP: 'Самовывоз', COURIER: 'Курьер', POST: 'Почта'})[value] || value;
}

function formatDate(value) {
    return value ? new Intl.DateTimeFormat('ru-RU', {dateStyle: 'short', timeStyle: 'short'}).format(new Date(value)) : '—';
}

function formatMoney(value) {
    return value == null ? '—' : `${Number(value).toLocaleString('ru-RU', {minimumFractionDigits: 2, maximumFractionDigits: 2})} ₽`;
}

function todayIso() {
    const now = new Date();
    return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

function generateOrderNumber() {
    return `ORD-${new Date().getFullYear()}-${String(Date.now()).slice(-6)}`;
}

function empty(value) {
    const normalized = String(value ?? '').trim();
    return normalized || null;
}

boot().catch(error => {
    console.error('[Farmer Market] Boot failed', error);
    showLogin();
    toast(error.message || 'Не удалось инициализировать приложение', true);
});
