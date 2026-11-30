document.querySelectorAll('[data-undo-url]').forEach(button => {
    button.addEventListener('click', async () => {
        const status = document.getElementById('undo-status');
        button.disabled = true;
        const headers = {};
        const token = document.querySelector('meta[name="_csrf"]')?.content;
        const header = document.querySelector('meta[name="_csrf_header"]')?.content;
        if (token && header) headers[header] = token;
        try {
            const response = await fetch(button.dataset.undoUrl, {method: 'POST', headers});
            if (!response.ok) {
                status.textContent = response.status === 409
                    ? '期限切れ、実行済み、またはタスクに後続の変更があるため元に戻せません。画面を再読み込みしてください。'
                    : 'Undoに失敗しました。画面を再読み込みしてお試しください。';
                return;
            }
            button.textContent = '元に戻しました';
            status.textContent = '操作を元に戻しました。';
        } catch (error) {
            status.textContent = '通信に失敗しました。画面を再読み込みして状態を確認してください。';
        }
    });
});
