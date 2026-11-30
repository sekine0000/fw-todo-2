(() => {
    const rows = document.getElementById('todo-rows');
    const status = document.getElementById('todo-live-status');
    if (!rows || !status || !window.EventSource) return;
    let source;
    let pending = false;
    let refreshing = false;
    let retry;
    const delay = ms => new Promise(resolve => window.setTimeout(resolve, ms));
    const animate = (row, name) => {
        row.classList.add(name);
        row.addEventListener('animationend', () => row.classList.remove(name), { once: true });
    };
    async function refresh() {
        pending = true;
        if (refreshing) return;
        refreshing = true;
        try {
            while (pending) {
                pending = false;
                const response = await fetch(window.location.href, { cache: 'no-store', headers: { Accept: 'text/html' } });
                if (!response.ok) throw new Error('refresh');
                const page = new DOMParser().parseFromString(await response.text(), 'text/html');
                const incoming = page.getElementById('todo-rows');
                if (!incoming) throw new Error('rows');
                const ids = new Set([...incoming.children].map(row => row.dataset.id));
                const removed = [...rows.children].filter(row => !ids.has(row.dataset.id));
                removed.forEach(row => row.classList.add('todo-live-deleted'));
                if (removed.length && !window.matchMedia('(prefers-reduced-motion: reduce)').matches) await delay(250);
                removed.forEach(row => row.remove());
                for (const next of [...incoming.children]) {
                    const current = [...rows.children].find(row => row.dataset.id === next.dataset.id);
                    const selected = current?.querySelector('.todo-select')?.checked;
                    // Compare before view labels and transient animation classes are added.
                    const signature = next.innerHTML + JSON.stringify(next.dataset);
                    if (!current || current.dataset.liveSignature !== signature) {
                        next.dataset.liveSignature = signature;
                        const checkbox = next.querySelector('.todo-select');
                        if (checkbox) checkbox.checked = !!selected;
                        current?.replaceWith(next);
                        rows.append(next);
                        animate(next, current ? 'todo-live-updated' : 'todo-live-added');
                    } else rows.append(current);
                }
                rows.closest('table').hidden = incoming.closest('table').hidden;
                document.getElementById('todo-empty')?.remove();
                const empty = page.getElementById('todo-empty');
                if (empty) document.getElementById('todo-view').before(empty);
                const pagination = document.querySelector('.pagination');
                const nextPagination = page.querySelector('.pagination');
                if (pagination) nextPagination ? pagination.replaceWith(nextPagination) : pagination.remove();
                else if (nextPagination) document.getElementById('todo-view').after(nextPagination);
                document.dispatchEvent(new Event('todo:synced'));
                status.textContent = 'リアルタイム更新中';
            }
        } catch {
            status.textContent = '一覧を再取得しています…';
            window.clearTimeout(retry);
            retry = window.setTimeout(refresh, 3000);
        } finally { refreshing = false; }
    }
    function connect() {
        source = new EventSource(status.dataset.eventsUrl);
        // Also reconcile after reconnect: missed events need no replay log.
        source.addEventListener('connected', refresh);
        ['task.created', 'task.updated', 'task.deleted'].forEach(name => source.addEventListener(name, refresh));
        source.onerror = () => { status.textContent = '接続を再試行しています…'; };
    }
    window.addEventListener('pagehide', () => { source?.close(); window.clearTimeout(retry); });
    window.addEventListener('pageshow', () => {
        if (!source || source.readyState === EventSource.CLOSED) connect();
    });
    connect();
    document.addEventListener('todo:refresh', refresh);
})();
