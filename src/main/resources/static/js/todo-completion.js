(() => {
    const view = document.getElementById('todo-view');
    if (!view || !document.getElementById('bulk-delete-form')) return;
    const status = document.getElementById('completion-status');
    const pending = new Set();
    function prepare() {
        view.querySelectorAll('tbody tr').forEach(row => {
            const cell = row.cells[row.cells.length - 2];
            if (!cell || cell.querySelector('[data-completion-toggle]')) return;
            const button = document.createElement('button');
            button.type = 'button';
            button.className = 'completion-toggle';
            button.dataset.completionToggle = '';
            button.setAttribute('aria-pressed', String(row.dataset.completed === 'true'));
            const title = row.cells[1]?.querySelector('a')?.textContent || 'タスク';
            button.setAttribute('aria-label', `${title}を${row.dataset.completed === 'true' ? '未完了に戻す' : '完了にする'}`);
            while (cell.firstChild) button.append(cell.firstChild);
            cell.append(button);
            button.disabled = pending.has(row.dataset.id);
        });
    }
    view.addEventListener('click', async event => {
        const button = event.target.closest('[data-completion-toggle]');
        if (!button) return;
        const row = button.closest('tr');
        const id = row.dataset.id;
        if (pending.has(id)) return;
        const completed = row.dataset.completed !== 'true';
        const hadFocus = document.activeElement === button;
        pending.add(id);
        button.disabled = true;
        button.setAttribute('aria-busy', 'true');
        status.textContent = '状態を保存中…';
        try {
            const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };
            const token = document.querySelector('meta[name="_csrf"]')?.content;
            const header = document.querySelector('meta[name="_csrf_header"]')?.content;
            if (token && header) headers[header] = token;
            const response = await fetch(`${view.dataset.todosUrl}${id}/completion`, {
                method: 'POST', credentials: 'same-origin', headers,
                body: JSON.stringify({ completed }), signal: AbortSignal.timeout(12000)
            });
            const data = await response.json().catch(() => ({}));
            if (!response.ok || response.redirected) {
                throw new Error(data.message || '状態を変更できませんでした。ページを再読み込みしてお試しください。');
            }
            // Realtime updates may have replaced the original row during the request.
            const current = [...view.querySelectorAll('tbody tr')].find(item => item.dataset.id === id);
            if (current) {
                current.dataset.completed = String(data.completed === true);
                const cell = current.cells[current.cells.length - 2];
                cell.replaceChildren();
                const label = document.createElement('span');
                label.textContent = data.completed ? '完了' : '未完了';
                label.style.color = `var(--label-display-status-${data.completed ? 'done' : 'todo'})`;
                cell.append(label);
                if (data.completed && data.completedAt) cell.append(` ${data.completedAt.slice(0, 10)}`);
                if (data.completed) current.classList.remove('todo-overdue');
            }
            status.textContent = completed ? '完了にしました。' : '未完了に戻しました。';
            document.dispatchEvent(new Event('todo:refresh'));
        } catch (error) {
            status.textContent = error.message || '通信に失敗しました。もう一度お試しください。';
        } finally {
            pending.delete(id);
            prepare();
            view.querySelectorAll('tbody tr').forEach(item => {
                if (item.dataset.id !== id) return;
                const toggle = item.querySelector('[data-completion-toggle]');
                if (toggle) {
                    toggle.disabled = false;
                    toggle.removeAttribute('aria-busy');
                    if (hadFocus && (document.activeElement === button || document.activeElement === document.body)) {
                        toggle.focus();
                    }
                }
            });
        }
    });
    prepare();
    document.addEventListener('todo:added', prepare);
    document.addEventListener('todo:synced', prepare);
})();
