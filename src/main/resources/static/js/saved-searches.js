(() => {
    const section = document.getElementById('saved-searches');
    if (!section) return;
    const form = document.getElementById('save-search-form');
    const searchForm = document.getElementById('todo-search-form');
    const list = document.getElementById('saved-search-list');
    const status = document.getElementById('saved-search-status');
    const name = document.getElementById('saved-search-name');
    async function request(url, body, method = 'GET') {
        const headers = { Accept: 'application/json' };
        const token = document.querySelector('meta[name="_csrf"]')?.content;
        const header = document.querySelector('meta[name="_csrf_header"]')?.content;
        if (token && header) headers[header] = token;
        if (body) headers['Content-Type'] = 'application/json';
        const response = await fetch(url, { method, headers, credentials: 'same-origin',
            body: body ? JSON.stringify(body) : undefined });
        if (!response.ok || response.redirected) throw new Error();
        return response.json();
    }
    async function load() {
        const searches = await request(section.dataset.url);
        list.replaceChildren();
        for (const search of searches) {
            const item = document.createElement('li');
            const button = document.createElement('button');
            button.type = 'button';
            button.className = 'btn sub';
            button.textContent = `${search.name}（${search.useCount}回）`;
            button.addEventListener('click', async () => {
                button.disabled = true;
                try {
                    const conditions = await request(`${section.dataset.url}/${search.id}/execute`, null, 'POST');
                    const url = new URL(section.dataset.todosUrl, location.origin);
                    for (const key of ['keyword', 'category', 'order', 'showCompleted', 'favoriteOnly']) {
                        url.searchParams.set(key, String(conditions[key]));
                    }
                    if (conditions.trash) url.searchParams.set('trash', '1');
                    location.assign(url.href);
                } catch {
                    status.textContent = '検索を実行できませんでした。もう一度お試しください。';
                    button.disabled = false;
                }
            });
            item.append(button);
            list.append(item);
        }
        if (!searches.length) list.textContent = '保存済み検索はありません。';
    }
    form.addEventListener('submit', async event => {
        event.preventDefault();
        if (!name.value.trim()) {
            status.textContent = '検索名を入力してください。';
            return;
        }
        const button = form.querySelector('button');
        button.disabled = true;
        const data = new FormData(searchForm);
        const conditions = {
            keyword: data.get('keyword') || '', category: data.get('category') || '',
            order: data.get('order') || 'manual', showCompleted: data.get('showCompleted') === 'true',
            favoriteOnly: data.get('favoriteOnly') === 'true', trash: data.get('trash') === '1'
        };
        try {
            await request(section.dataset.url, { name: name.value.trim(), conditions }, 'POST');
            name.value = '';
            status.textContent = '検索条件を保存しました。';
            try { await load(); } catch { status.textContent = '保存しました。一覧の取得に失敗しました。ページを再読み込みしてください。'; }
        } catch { status.textContent = '保存できませんでした。検索名や条件を確認して再度お試しください。'; }
        finally { button.disabled = false; }
    });
    load().catch(() => { status.textContent = '保存済み検索を取得できませんでした。ページを再読み込みしてください。'; });
})();
