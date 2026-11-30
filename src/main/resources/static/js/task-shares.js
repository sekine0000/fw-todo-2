document.querySelectorAll('.share-url').forEach(input => {
    input.value = new URL(input.value, window.location.origin).href;
});
document.querySelectorAll('.copy-share').forEach(button => {
    button.addEventListener('click', async () => {
        const input = button.closest('section').querySelector('.share-url');
        const status = document.getElementById('copy-status');
        try {
            await navigator.clipboard.writeText(input.value);
            status.textContent = '共有リンクをコピーしました。';
        } catch {
            input.focus();
            input.select();
            status.textContent = 'コピーできませんでした。選択されたリンクを手動でコピーしてください。';
        }
    });
});
