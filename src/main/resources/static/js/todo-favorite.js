(() => {
    const rows = document.getElementById('todo-rows');
    if (!rows) return;
    rows.addEventListener('click', async event => {
        const button = event.target.closest('.favorite-toggle');
        if (!button || button.disabled) return;
        button.disabled = true;
        const status = document.getElementById('favorite-status');
        status.textContent = '';
        try {
            const response = await fetch(button.dataset.url, {
                method: 'POST', credentials: 'same-origin',
                headers: { Accept: 'application/json',
                    [document.querySelector('meta[name="_csrf_header"]').content]:
                        document.querySelector('meta[name="_csrf"]').content }
            });
            if (!response.ok || response.redirected) throw new Error();
            const data = await response.json();
            button.setAttribute('aria-pressed', String(data.favorite));
            button.querySelector('.material-icons').textContent = data.favorite ? 'star' : 'star_border';
            button.classList.remove('favorite-pop');
            void button.offsetWidth;
            button.classList.add('favorite-pop');
            status.textContent = data.favorite ? 'お気に入りに追加しました' : 'お気に入りを解除しました';
            if (!data.favorite && new URLSearchParams(location.search).get('favoriteOnly') === 'true') {
                document.dispatchEvent(new Event('todo:refresh'));
            }
        } catch {
            status.textContent = '変更できませんでした。ページを再読み込みしてお試しください。';
        } finally { button.disabled = false; }
    });
    document.addEventListener('todo:added', () => {
        // Refresh counts, filtering, pagination, and server-rendered favorite controls together.
        document.dispatchEvent(new Event('todo:refresh'));
    });
})();
