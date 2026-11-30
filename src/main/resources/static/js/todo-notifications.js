(() => {
    'use strict';
    const script = document.currentScript;
    const key = 'todo.notifications.v1';
    const historyKey = key + '.sent';
    const intervals = [1, 5, 15, 30, 60];
    const days = [0, 1, 3, 7];
    const defaults = { enabled: false, interval: 5, days: 1 };
    const read = (name, fallback) => {
        try { return JSON.parse(localStorage.getItem(name)) || fallback; }
        catch (_) { return fallback; }
    };
    const load = () => {
        const value = read(key, defaults);
        return { enabled: value.enabled === true,
            interval: intervals.includes(value.interval) ? value.interval : 5,
            days: days.includes(value.days) ? value.days : 1 };
    };
    const supported = () => window.isSecureContext && 'Notification' in window;
    const status = document.getElementById('notification-status');
    const message = text => { if (status) status.textContent = text; };
    let settings = load();
    let timer;
    let generation = 0;
    let sent = read(historyKey, {});
    if (!sent || typeof sent !== 'object' || Array.isArray(sent)) sent = {};
    // Keep an in-memory fallback when storage is unavailable.
    const localDay = () => new Date().toLocaleDateString('sv-SE');
    async function check(version) {
        try {
            const response = await fetch(script.dataset.remindersUrl + '?days=' + settings.days,
                { cache: 'no-store', signal: AbortSignal.timeout(15000) });
            if (!response.ok) throw new Error('HTTP ' + response.status);
            const tasks = await response.json();
            if (version !== generation || !settings.enabled || Notification.permission !== 'granted') return;
            const notify = () => {
                if (version !== generation || !settings.enabled || Notification.permission !== 'granted') return;
                const today = localDay();
                sent = Object.fromEntries(Object.entries({ ...sent, ...read(historyKey, {}) })
                    .filter(([, day]) => day === today));
                for (const task of tasks) {
                    const id = task.id + ':' + task.dueDate;
                    if (sent[id] === today) continue;
                    const notification = new Notification('ToDo 期限リマインダー', {
                        body: task.title + '\n期限: ' + task.dueDate,
                        tag: 'todo-reminder-' + task.id
                    });
                    notification.onclick = () => {
                        window.focus();
                        window.location.assign(script.dataset.todosUrl + encodeURIComponent(task.id));
                        notification.close();
                    };
                    sent[id] = today;
                    try { localStorage.setItem(historyKey, JSON.stringify(sent)); } catch (_) { /* Memory fallback. */ }
                }
            };
            // Serialize the history check and delivery across tabs where Web Locks is available.
            if (navigator.locks) await navigator.locks.request(key, notify);
            else notify();
            message('通知は有効です。最終チェック: ' + new Date().toLocaleTimeString('ja-JP'));
        } catch (_) {
            if (version === generation) message('期限チェックまたは通知に失敗しました。次回のチェックで再試行します。');
        } finally {
            if (version === generation && settings.enabled && supported() && Notification.permission === 'granted') {
                timer = setTimeout(() => check(version), settings.interval * 60000);
            }
        }
    }
    function restart() {
        clearTimeout(timer);
        generation++;
        if (!supported()) { message('この環境では通知を利用できません。対応ブラウザとHTTPSまたはlocalhostをご利用ください。'); return; }
        if (Notification.permission === 'denied') {
            message('通知が拒否されています。ブラウザのサイト設定から通知を許可してください。'); return;
        }
        if (settings.enabled && Notification.permission === 'granted') check(generation);
        else message(settings.enabled ? '保存ボタンを押して通知を許可してください。' : '通知は無効です。');
    }
    const form = document.getElementById('notification-settings');
    function fill() {
        if (!form) return;
        form.querySelector('#notification-enabled').checked = settings.enabled;
        form.querySelector('#notification-interval').value = settings.interval;
        form.querySelector('#notification-days').value = settings.days;
    }
    if (form) {
        fill();
        form.addEventListener('submit', async event => {
            event.preventDefault();
            const next = {
                enabled: form.querySelector('#notification-enabled').checked,
                interval: Number(form.querySelector('#notification-interval').value),
                days: Number(form.querySelector('#notification-days').value)
            };
            if (!intervals.includes(next.interval) || !days.includes(next.days)) return;
            const button = form.querySelector('button');
            button.disabled = true;
            try {
                if (next.enabled) {
                    if (!supported()) { restart(); return; }
                    // Request immediately in this user gesture; never request during polling.
                    const permission = Notification.permission === 'default'
                        ? await Notification.requestPermission() : Notification.permission;
                    if (permission !== 'granted') {
                        message(permission === 'denied' ? '通知が拒否されています。ブラウザのサイト設定をご確認ください。' : '通知の許可が必要です。もう一度保存してください。');
                        return;
                    }
                }
                localStorage.setItem(key, JSON.stringify(next));
                settings = next;
                restart();
            } catch (_) { message('設定を保存できませんでした。ブラウザの通知・ストレージ設定をご確認ください。'); }
            finally { button.disabled = false; }
        });
    }
    window.addEventListener('storage', event => {
        if (event.key === key || event.key === null) { settings = load(); fill(); restart(); }
    });
    restart();
})();
