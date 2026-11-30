(() => {
    'use strict';
    const root = document.documentElement;
    const preference = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;
    let selected = null;
    try {
        const saved = localStorage.getItem('theme');
        if (saved === 'light' || saved === 'dark') selected = saved;
    } catch (error) { /* Keep the choice in memory when storage is unavailable. */ }

    function apply(theme) {
        root.dataset.theme = theme;
        const dark = theme === 'dark';
        document.querySelectorAll('[data-theme-toggle]').forEach(button => {
            const label = dark ? 'ライトモード' : 'ダークモード';
            button.hidden = false;
            button.setAttribute('aria-label', label + 'に切り替え');
            button.setAttribute('aria-pressed', String(dark));
            button.title = label + 'に切り替え';
            button.querySelector('[data-theme-icon]').textContent = dark ? 'light_mode' : 'dark_mode';
            button.querySelector('[data-theme-label]').textContent = label;
        });
        // Canvas charts need their text and grid colors refreshed explicitly.
        if (window.Chart && Chart.instances) {
            const styles = getComputedStyle(root);
            Chart.defaults.color = styles.getPropertyValue('--text-muted').trim();
            Chart.defaults.borderColor = styles.getPropertyValue('--border').trim();
            Object.values(Chart.instances).forEach(chart => {
                chart.options.color = styles.getPropertyValue('--text-muted').trim();
                if (chart.options.plugins && chart.options.plugins.legend) {
                    chart.options.plugins.legend.labels.color = chart.options.color;
                }
                Object.values(chart.options.scales || {}).forEach(scale => {
                    scale.ticks.color = chart.options.color;
                    scale.grid.color = styles.getPropertyValue('--border').trim();
                    scale.title.color = chart.options.color;
                });
                chart.update('none');
            });
        }
    }

    document.querySelectorAll('[data-theme-toggle]').forEach(button => {
        button.addEventListener('click', () => {
            selected = root.dataset.theme === 'dark' ? 'light' : 'dark';
            try { localStorage.setItem('theme', selected); } catch (error) { /* In-memory fallback. */ }
            apply(selected);
        });
    });
    const followSystem = () => { if (!selected) apply(preference && preference.matches ? 'dark' : 'light'); };
    if (preference) {
        if (preference.addEventListener) preference.addEventListener('change', followSystem);
        else preference.addListener(followSystem);
    }
    window.addEventListener('storage', event => {
        if (event.key !== 'theme' && event.key !== null) return;
        selected = event.newValue === 'light' || event.newValue === 'dark' ? event.newValue : null;
        apply(selected || (preference && preference.matches ? 'dark' : 'light'));
    });
    apply(selected || (preference && preference.matches ? 'dark' : 'light'));
})();