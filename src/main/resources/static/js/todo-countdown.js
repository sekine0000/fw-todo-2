(() => {
    const cards = [...document.querySelectorAll('.countdown-card')];
    if (!cards.length) return;
    // Use elapsed time rather than decrementing a counter: delayed/background ticks catch up.
    const started = performance.now();
    const entries = cards.map(card => ({
        card,
        remaining: Number(card.dataset.remainingMs),
        notified: false
    }));
    const toastRegion = document.getElementById('deadline-toasts');
    function notify(title) {
        const toast = document.createElement('div');
        toast.className = 'deadline-toast';
        const message = document.createElement('span');
        message.textContent = `「${title}」の期限が切れました。`;
        const close = document.createElement('button');
        close.type = 'button';
        close.textContent = '閉じる';
        close.addEventListener('click', () => toast.remove());
        toast.append(message, close);
        toastRegion.append(toast);
        window.setTimeout(() => toast.remove(), 10000);
    }
    function update() {
        const elapsed = performance.now() - started;
        for (const entry of entries) {
            const remaining = Math.max(0, entry.remaining - elapsed);
            const seconds = Math.ceil(remaining / 1000);
            const pad = value => String(value).padStart(2, '0');
            entry.card.querySelector('.countdown-time').textContent =
                `${Math.floor(seconds / 86400)}日 ${pad(Math.floor(seconds / 3600) % 24)}時間 ` +
                `${pad(Math.floor(seconds / 60) % 60)}分 ${pad(seconds % 60)}秒`;
            const urgency = remaining <= 86400000 ? 'urgent' : remaining <= 259200000 ? 'soon' : 'safe';
            for (const level of ['urgent', 'soon', 'safe']) {
                entry.card.classList.toggle(`countdown-${level}`, urgency === level);
            }
            entry.card.querySelector('.countdown-state').textContent = remaining === 0 ? '期限切れ'
                : urgency === 'urgent' ? '24時間以内' : urgency === 'soon' ? '3日以内' : '3日超';
            if (remaining === 0 && !entry.notified) {
                entry.notified = true;
                notify(entry.card.dataset.title);
            }
        }
    }
    update();
    window.setInterval(update, 1000);
    document.addEventListener('visibilitychange', () => {
        if (!document.hidden) update();
    });
    window.addEventListener('pageshow', update);
})();
