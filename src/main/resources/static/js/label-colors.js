(() => {
    const settings = document.getElementById('label-settings');
    if (!settings) return;
    const message = document.getElementById('label-color-message');
    const inputs = [...settings.querySelectorAll('input[type=color]')];
    async function save(method, key, color) {
        const controls = [...settings.querySelectorAll('input, button')];
        controls.forEach(control => control.disabled = true);
        message.textContent = '保存中…';
        try {
            const headers = {};
            headers[document.querySelector('meta[name=_csrf_header]').content] = document.querySelector('meta[name=_csrf]').content;
            const options = { method, headers };
            if (method === 'PUT') {
                headers['Content-Type'] = 'application/json';
                options.body = JSON.stringify({ color });
            }
            const response = await fetch(settings.dataset.url + (key ? '/' + encodeURIComponent(key) : ''), options);
            if (!response.ok || response.redirected) throw new Error('save failed');
            const colors = await response.json();
            inputs.forEach(input => {
                input.value = colors[input.dataset.key];
                input.dataset.saved = input.value;
                document.documentElement.style.setProperty('--label-' + input.dataset.key, input.value);
            });
            message.textContent = '保存しました。';
        } catch (error) {
            inputs.forEach(input => input.value = input.dataset.saved);
            message.textContent = '保存できませんでした。ページを再読み込みするか、通信を確認して再度お試しください。';
        } finally {
            controls.forEach(control => control.disabled = false);
        }
    }
    inputs.forEach(input => {
        input.dataset.saved = input.value;
        input.addEventListener('change', () => save('PUT', input.dataset.key, input.value));
    });
    settings.querySelectorAll('[data-reset]').forEach(button => button.addEventListener('click', () => save('DELETE', button.dataset.reset)));
    document.getElementById('reset-all-colors').addEventListener('click', () => save('DELETE'));
})();
